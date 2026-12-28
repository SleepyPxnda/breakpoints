package de.cloudypanda.redstonedebugger.debug;

import de.cloudypanda.redstonedebugger.mixin.ServerTickRateManagerAccessor;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerTickRateManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;

public final class TickDebugger {
	public static final int DEFAULT_HISTORY_TICKS = 200;
	private static volatile @Nullable TickDebugger current;
	private static volatile int historyTicks = DEFAULT_HISTORY_TICKS;

	private final MinecraftServer server;
	private final ServerTickRateManager tickRate;
	private final ChangeRecorder recorder = new ChangeRecorder();
	private final HistoryRecorder history = new HistoryRecorder();
	private final CauseTracer tracer;
	private final BreakpointStore breakpoints;
	private volatile DebugSnapshot snapshot;
	private Map<ResourceKey<Level>, TickChanges> changes = Map.of();
	private List<TriggeredBreakpoint> triggered = List.of();
	private DebugMode mode = DebugMode.OFF;
	private boolean frozenBeforeStart;
	private boolean insideTick;
	private boolean stepTick;
	private boolean finishingChunk;
	private boolean intervened;
	private boolean pausedInLastSprintTick;
	private int steps;
	private long runningTick;

	private TickDebugger(MinecraftServer server) {
		this.server = server;
		this.tickRate = server.tickRateManager();
		this.tracer = new CauseTracer(server, this.history);
		this.breakpoints = new BreakpointStore(server.getWorldPath(new LevelResource(BreakpointStore.FILE_NAME)));
		this.snapshot = DebugSnapshot.inactive(this.breakpoints.all());
	}

	public static void register() {
		ServerLifecycleEvents.SERVER_STARTING.register(server -> current = server.isDedicatedServer() ? null : new TickDebugger(server));
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
			TickDebugger debugger = current;
			if (debugger != null) {
				debugger.breakpoints.saveBlocks();
			}
			current = null;
		});
		ServerTickEvents.START_SERVER_TICK.register(server -> {
			TickDebugger debugger = current;
			if (debugger != null) {
				debugger.beginTick();
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			TickDebugger debugger = current;
			if (debugger != null) {
				debugger.endTick();
			}
		});
	}

	public static @Nullable TickDebugger current() {
		return current;
	}

	public static @Nullable CauseTracer tracer() {
		TickDebugger debugger = current;
		return debugger != null && debugger.server.isSameThread() && debugger.isEvaluating() ? debugger.tracer : null;
	}

	public static void keepHistoryFor(int ticks) {
		historyTicks = ticks;
	}

	public DebugSnapshot snapshot() {
		return this.snapshot;
	}

	public void toggleActive() {
		this.server.execute(() -> {
			if (this.isEvaluating()) {
				this.stopEvaluating();
			}
			this.mode = this.mode == DebugMode.OFF ? DebugMode.EDIT : DebugMode.OFF;
			this.publish();
		});
	}

	public void toggleEvaluation() {
		this.server.execute(() -> {
			switch (this.mode) {
				case OFF -> {
					return;
				}
				case EDIT -> this.startEvaluating();
				case EVALUATE -> this.stopEvaluating();
			}
			this.publish();
		});
	}

	public void togglePaused() {
		this.server.execute(() -> {
			if (!this.isEvaluating()) {
				return;
			}
			if (this.tickRate.isFrozen()) {
				this.tickRate.setFrozen(false);
			} else {
				this.pause();
			}
			this.publish();
		});
	}

	public void step() {
		this.server.execute(() -> {
			if (this.isEvaluating() && this.tickRate.isFrozen() && !this.tickRate.isSteppingForward()) {
				this.tickRate.stepGameIfPaused(1);
			}
		});
	}

	public void toggleBreakpoint(GlobalPos position) {
		this.server.execute(() -> {
			if (this.mode != DebugMode.OFF) {
				this.breakpoints.toggle(position);
				this.publish();
			}
		});
	}

	public void setBreakpointEnabled(GlobalPos position, boolean enabled) {
		this.server.execute(() -> {
			this.breakpoints.setEnabled(position, enabled);
			this.publish();
		});
	}

	public void removeBreakpoint(GlobalPos position) {
		this.server.execute(() -> {
			this.breakpoints.remove(position);
			this.publish();
		});
	}

	public void removeAllBreakpoints() {
		this.server.execute(() -> {
			this.breakpoints.clear();
			this.publish();
		});
	}

	public void beforeTick() {
		if (this.pausedInLastSprintTick && !this.tickRate.isSprinting()) {
			this.pausedInLastSprintTick = false;
			this.tickRate.setFrozen(true);
		}
		if (this.recorder.hasTriggered()) {
			this.showRecording();
			this.pauseAtBreakpoint();
			this.publish();
		}
	}

	public void beforeBlockChange(LevelChunk chunk, BlockPos pos, BlockState after) {
		if (!this.isEvaluating() || this.finishingChunk || !this.server.isSameThread()) {
			return;
		}
		boolean partOfTick = this.insideTick && this.tickRate.runsNormally();
		boolean duringPause = !partOfTick && this.tickRate.isFrozen();
		if (after.isAir() && chunk.getSection(chunk.getSectionIndex(pos.getY())).hasOnlyAir()) {
			return;
		}
		BlockState before = chunk.getBlockState(pos);
		if (before == after) {
			return;
		}
		GlobalPos position = GlobalPos.of(chunk.getLevel().dimension(), pos.immutable());
		long tick = partOfTick ? this.runningTick : this.gameTime();
		BlockChange change = this.history.record(tick, !partOfTick, position, before, after, this.tracer.causeAt(position.pos()));
		this.tracer.changed(change);
		if (duringPause) {
			this.intervened = true;
			return;
		}
		this.recorder.record(change);
		if (this.breakpoints.stopsAt(position)) {
			this.recorder.trigger(change);
		}
	}

	public void setFinishingChunk(boolean finishingChunk) {
		this.finishingChunk = finishingChunk;
	}

	private boolean isEvaluating() {
		return this.mode == DebugMode.EVALUATE;
	}

	private void startEvaluating() {
		this.mode = DebugMode.EVALUATE;
		this.history.clear();
		this.tracer.clear();
		this.frozenBeforeStart = this.frozenApartFromSprint();
		this.forgetPause();
	}

	private void stopEvaluating() {
		this.mode = DebugMode.EDIT;
		this.recorder.clear();
		this.history.clear();
		this.tracer.clear();
		boolean frozen = this.tickRate.isFrozen() || this.frozenApartFromSprint();
		this.pausedInLastSprintTick = false;
		if (frozen && !this.frozenBeforeStart) {
			this.tickRate.stopSprinting();
			this.tickRate.setFrozen(false);
		}
	}

	private boolean frozenApartFromSprint() {
		return this.tickRate.isSprinting()
			? ((ServerTickRateManagerAccessor) this.tickRate).redstoneDebugger$frozenBeforeSprint()
			: this.tickRate.isFrozen();
	}

	private void pause() {
		if (this.tickRate.isSprinting()) {
			this.tickRate.stopSprinting();
		}
		if (this.tickRate.isSteppingForward()) {
			this.tickRate.stopStepping();
		}
		this.tickRate.setFrozen(true);
		this.pausedInLastSprintTick = this.tickRate.isSprinting();
	}

	private void pauseAtBreakpoint() {
		if (!this.tickRate.isFrozen()) {
			this.steps = 0;
			this.intervened = false;
		}
		this.forgetEndedFreeze();
		this.pause();
	}

	private void showRecording() {
		this.changes = this.recorder.changes();
		this.triggered = this.recorder.triggered();
	}

	private void forgetEndedFreeze() {
		if (!this.frozenApartFromSprint()) {
			this.frozenBeforeStart = false;
		}
	}

	private void forgetPause() {
		this.steps = 0;
		this.intervened = false;
		this.changes = Map.of();
		this.triggered = List.of();
	}

	private void beginTick() {
		this.insideTick = true;
		this.runningTick = this.gameTime() + 1;
		this.tracer.clear();
		this.stepTick = this.isEvaluating() && this.tickRate.isFrozen() && this.tickRate.runsNormally();
		this.recorder.clear();
	}

	private void endTick() {
		boolean hitBreakpoint = this.recorder.hasTriggered();
		if (this.stepTick || hitBreakpoint) {
			this.showRecording();
		}
		if (this.stepTick) {
			this.steps++;
		}
		if (hitBreakpoint) {
			this.pauseAtBreakpoint();
		}
		this.recorder.clear();
		this.tracer.clear();
		this.history.forgetBefore(this.gameTime() - historyTicks);
		this.insideTick = false;
		this.stepTick = false;
		this.publish();
	}

	private void publish() {
		this.breakpoints.readBlocks(this.server);
		if (!this.isEvaluating()) {
			this.snapshot = this.mode == DebugMode.EDIT
				? DebugSnapshot.editing(this.gameTime(), this.breakpoints.all())
				: DebugSnapshot.inactive(this.breakpoints.all());
			return;
		}
		boolean paused = this.tickRate.isFrozen();
		if (!paused) {
			this.pausedInLastSprintTick = false;
			this.forgetPause();
		}
		this.forgetEndedFreeze();
		this.snapshot = new DebugSnapshot(
			DebugMode.EVALUATE,
			paused,
			this.gameTime(),
			this.steps,
			this.intervened,
			this.changes,
			this.triggered,
			this.breakpoints.all(),
			paused ? this.history.history() : History.EMPTY
		);
	}

	private long gameTime() {
		return this.server.overworld().getGameTime();
	}
}

package de.cloudypanda.redstonedebugger.debug;

import de.cloudypanda.redstonedebugger.mixin.ServerTickRateManagerAccessor;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerTickRateManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;

public final class TickDebugger {
	private static volatile @Nullable TickDebugger current;

	private final MinecraftServer server;
	private final ServerTickRateManager tickRate;
	private final ChangeRecorder recorder = new ChangeRecorder();
	private volatile DebugSnapshot snapshot = DebugSnapshot.INACTIVE;
	private Map<ResourceKey<Level>, List<BlockPos>> changes = Map.of();
	private boolean active;
	private boolean frozenBeforeStart;
	private boolean insideTick;
	private boolean stepTick;
	private boolean finishingChunk;
	private boolean intervened;
	private int steps;

	private TickDebugger(MinecraftServer server) {
		this.server = server;
		this.tickRate = server.tickRateManager();
	}

	public static void register() {
		ServerLifecycleEvents.SERVER_STARTING.register(server -> current = server.isDedicatedServer() ? null : new TickDebugger(server));
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> current = null);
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

	public DebugSnapshot snapshot() {
		return this.snapshot;
	}

	public void toggleActive() {
		this.server.execute(() -> {
			if (this.active) {
				this.stop();
			} else {
				this.start();
			}
			this.publish();
		});
	}

	public void togglePaused() {
		this.server.execute(() -> {
			if (!this.active) {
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
			if (this.active && this.tickRate.isFrozen() && !this.tickRate.isSteppingForward()) {
				this.tickRate.stepGameIfPaused(1);
			}
		});
	}

	public void beforeBlockChange(LevelChunk chunk, BlockPos pos, BlockState after) {
		if (!this.active || this.finishingChunk) {
			return;
		}
		boolean partOfTick = this.insideTick && this.tickRate.runsNormally();
		boolean duringPause = !partOfTick && this.tickRate.isFrozen();
		if (!this.stepTick && !duringPause) {
			return;
		}
		BlockState before = chunk.getBlockState(pos);
		if (before == after) {
			return;
		}
		if (duringPause) {
			this.intervened = true;
		} else {
			this.recorder.record(chunk, pos, before);
		}
	}

	public void setFinishingChunk(boolean finishingChunk) {
		this.finishingChunk = finishingChunk;
	}

	private void start() {
		this.active = true;
		this.frozenBeforeStart = this.frozenApartFromSprint();
		this.intervened = false;
		this.steps = 0;
		this.changes = Map.of();
	}

	private void stop() {
		this.active = false;
		if (this.frozenApartFromSprint() && !this.frozenBeforeStart) {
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
	}

	private void beginTick() {
		this.insideTick = true;
		this.stepTick = this.active && this.tickRate.isFrozen() && this.tickRate.runsNormally();
		this.recorder.clear();
	}

	private void endTick() {
		if (this.stepTick) {
			this.changes = this.recorder.finish();
			this.steps++;
		}
		this.insideTick = false;
		this.stepTick = false;
		this.publish();
	}

	private void publish() {
		if (!this.active) {
			this.snapshot = DebugSnapshot.INACTIVE;
			return;
		}
		boolean paused = this.tickRate.isFrozen();
		if (!paused) {
			this.steps = 0;
			this.changes = Map.of();
			this.intervened = false;
		}
		if (!this.frozenApartFromSprint()) {
			this.frozenBeforeStart = false;
		}
		this.snapshot = new DebugSnapshot(true, paused, this.server.overworld().getGameTime(), this.steps, this.intervened, this.changes);
	}
}

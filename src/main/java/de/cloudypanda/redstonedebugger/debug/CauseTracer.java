package de.cloudypanda.redstonedebugger.debug;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

public final class CauseTracer {
	private static final int LONGEST_MOVEMENT = 20;

	private final MinecraftServer server;
	private final HistoryRecorder history;
	private final Deque<Frame> frames = new ArrayDeque<>();
	private Frame outside = outside();

	CauseTracer(MinecraftServer server, HistoryRecorder history) {
		this.server = server;
		this.history = history;
	}

	public void enter(Cause.Kind kind, @Nullable Origin origin) {
		this.frames.push(new Frame(() -> Cause.of(kind, origin, this.now())));
	}

	public void enterBlockEvent(ServerLevel level, BlockPos pos, @Nullable Origin origin) {
		this.frames.push(new Frame(() -> {
			Cause cause = Cause.of(Cause.Kind.BLOCK_EVENT, origin, this.now());
			boolean startedByActor = !cause.hasParent() && cause.actor() != null;
			return startedByActor ? cause : new Cause(cause.kind(), cause.parent(), Actor.block(level, pos), cause.delay());
		}));
	}

	public void enterEntity(Entity entity) {
		this.frames.push(new Frame(() -> Cause.direct(Actor.of(entity))));
	}

	public void enterBlockEntity(ServerLevel level, BlockPos pos) {
		this.frames.push(new Frame(() -> this.blockEntityCause(level, pos)));
	}

	public void enterRandomTicks() {
		this.frames.push(new Frame(() -> Cause.direct(Actor.RANDOM_TICK)));
	}

	public void runningTickOf(ServerLevel level, BlockPos pos) {
		Frame frame = this.frames.peek();
		if (frame != null) {
			frame.ticking = () -> this.recordOutput(level, pos);
		}
	}

	public void exit() {
		this.frames.poll();
	}

	public Origin originOfUpdate(@Nullable BlockPos source) {
		Frame frame = this.frame();
		if (frame.last == null && frame.ticking != null) {
			frame.ticking.run();
		}
		return this.originAt(source);
	}

	public Origin originAt(@Nullable BlockPos source) {
		Frame frame = this.frame();
		Long change = source == null ? null : frame.changeNear(source);
		if (change == null && frame.last != null && (frame != this.outside || isBeside(frame.last.pos(), source))) {
			change = frame.last.id();
		}
		if (change != null) {
			return new Origin(change, null, this.now());
		}
		Cause cause = frame.cause();
		return new Origin(cause.parent(), cause.actor(), this.now() - cause.delay());
	}

	Cause causeAt(BlockPos pos) {
		Frame frame = this.frame();
		Cause cause = frame.cause();
		Long earlier = frame.changes.get(pos);
		boolean repeated = earlier != null && frame != this.outside && cause.kind() == Cause.Kind.DIRECT;
		return repeated ? new Cause(Cause.Kind.DIRECT, earlier, cause.actor(), 0) : cause;
	}

	void changed(BlockChange change) {
		Frame frame = this.frame();
		frame.last = change;
		frame.changes.put(change.pos(), change.id());
	}

	void clear() {
		this.frames.clear();
		this.outside = outside();
	}

	private void recordOutput(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		GlobalPos position = GlobalPos.of(level.dimension(), pos.immutable());
		this.changed(this.history.record(this.now(), false, position, state, state, this.causeAt(position.pos())));
	}

	private Cause blockEntityCause(ServerLevel level, BlockPos pos) {
		if (level.getBlockState(pos).is(Blocks.MOVING_PISTON)) {
			long now = this.now();
			BlockChange start = this.history.lastAt(GlobalPos.of(level.dimension(), pos), now - LONGEST_MOVEMENT);
			Origin origin = start == null ? null : new Origin(start.id(), null, start.tick());
			return Cause.of(Cause.Kind.MOVEMENT_FINISHED, origin, now);
		}
		return Cause.direct(Actor.block(level, pos));
	}

	private Frame frame() {
		Frame innermost = this.frames.peek();
		return innermost == null ? this.outside : innermost;
	}

	private long now() {
		return this.server.overworld().getGameTime();
	}

	private static Frame outside() {
		return new Frame(() -> Cause.direct(Actor.OTHER));
	}

	private static boolean isBeside(BlockPos change, @Nullable BlockPos source) {
		return source != null && change.distManhattan(source) <= 1;
	}

	private static final class Frame {
		private final Supplier<Cause> source;
		private final Map<BlockPos, Long> changes = new HashMap<>(2);
		private @Nullable Cause cause;
		private @Nullable BlockChange last;
		private @Nullable Runnable ticking;

		private Frame(Supplier<Cause> source) {
			this.source = source;
		}

		private @Nullable Long changeNear(BlockPos pos) {
			Long change = this.changes.get(pos);
			if (change == null && this.changes.size() > 1) {
				for (Direction direction : Direction.values()) {
					change = this.changes.get(pos.relative(direction));
					if (change != null) {
						return change;
					}
				}
			}
			return change;
		}

		private Cause cause() {
			Cause resolved = this.cause;
			if (resolved == null) {
				resolved = this.source.get();
				this.cause = resolved;
			}
			return resolved;
		}
	}
}

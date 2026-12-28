package de.cloudypanda.redstonedebugger.debug;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

final class HistoryRecorder {
	private static final int MOST_CHANGES = 50_000;

	private final Deque<BlockChange> changes = new ArrayDeque<>();
	private History finished = History.EMPTY;
	private boolean outdated;
	private long nextId;

	void clear() {
		this.changes.clear();
		this.finished = History.EMPTY;
		this.outdated = false;
	}

	BlockChange record(long tick, boolean betweenTicks, GlobalPos position, BlockState before, BlockState after, Cause cause) {
		BlockChange change = new BlockChange(this.nextId++, tick, betweenTicks, position, before, after, cause);
		this.changes.addLast(change);
		if (this.changes.size() > MOST_CHANGES) {
			this.changes.removeFirst();
		}
		this.outdated = true;
		return change;
	}

	void forgetBefore(long tick) {
		while (!this.changes.isEmpty() && this.changes.getFirst().tick() < tick) {
			this.changes.removeFirst();
			this.outdated = true;
		}
	}

	@Nullable BlockChange lastAt(GlobalPos position, long since) {
		Iterator<BlockChange> newestFirst = this.changes.descendingIterator();
		while (newestFirst.hasNext()) {
			BlockChange change = newestFirst.next();
			if (change.tick() < since) {
				return null;
			}
			if (change.position().equals(position)) {
				return change;
			}
		}
		return null;
	}

	History history() {
		if (this.outdated) {
			this.finished = new History(List.copyOf(this.changes));
			this.outdated = false;
		}
		return this.finished;
	}
}

package de.cloudypanda.redstonedebugger.client.trace;

import de.cloudypanda.redstonedebugger.debug.BlockChange;
import de.cloudypanda.redstonedebugger.debug.Cause;
import de.cloudypanda.redstonedebugger.debug.DebugSnapshot;
import de.cloudypanda.redstonedebugger.debug.History;
import de.cloudypanda.redstonedebugger.debug.TriggeredBreakpoint;
import java.util.List;
import net.minecraft.util.Mth;

public final class Trace {
	private static final Moment RUNNING = new Moment(false, 0, 0, List.of());

	private Moment moment = RUNNING;
	private History history = History.EMPTY;
	private Story story = Story.NONE;
	private long start = Cause.NO_PARENT;
	private long target = Cause.NO_PARENT;
	private int selected;

	public void update(DebugSnapshot snapshot) {
		this.history = snapshot.history();
		Moment current = snapshot.paused() ? new Moment(true, snapshot.tick(), snapshot.steps(), snapshot.triggered()) : RUNNING;
		if (!current.equals(this.moment)) {
			this.moment = current;
			this.start = startOf(snapshot);
			this.follow(this.start);
		}
	}

	public void clear() {
		this.moment = RUNNING;
		this.history = History.EMPTY;
		this.start = Cause.NO_PARENT;
		this.follow(this.start);
	}

	public History history() {
		return this.history;
	}

	public Story story() {
		return this.story;
	}

	public int selected() {
		return this.selected;
	}

	public boolean isPaused() {
		return this.moment.paused();
	}

	public boolean leftStart() {
		return this.start != Cause.NO_PARENT && this.target != this.start;
	}

	public void move(int steps) {
		if (this.story.isEmpty() && !this.history.isEmpty()) {
			this.follow(this.history.changes().getLast().id());
		} else {
			this.selected = Mth.clamp(this.selected + steps, 0, Math.max(0, this.story.steps().size() - 1));
		}
	}

	public void select(long change) {
		int step = this.story.stepOf(change);
		if (step < 0) {
			this.follow(change);
		} else {
			this.selected = step;
		}
	}

	public void returnToStart() {
		this.follow(this.start);
	}

	private void follow(long change) {
		this.target = change;
		this.story = change == Cause.NO_PARENT ? Story.NONE : Story.endingAt(this.history, change);
		this.selected = Math.max(0, this.story.steps().size() - 1);
	}

	private static long startOf(DebugSnapshot snapshot) {
		if (!snapshot.triggered().isEmpty()) {
			TriggeredBreakpoint first = snapshot.triggered().getFirst();
			return first.change();
		}
		if (snapshot.steps() > 0 && !snapshot.history().isEmpty()) {
			BlockChange last = snapshot.history().changes().getLast();
			return last.tick() == snapshot.tick() && !last.betweenTicks() ? last.id() : Cause.NO_PARENT;
		}
		return Cause.NO_PARENT;
	}

	private record Moment(boolean paused, long tick, int steps, List<TriggeredBreakpoint> triggered) {
	}
}

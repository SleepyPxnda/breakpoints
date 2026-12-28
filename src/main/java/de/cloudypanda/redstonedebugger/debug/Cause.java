package de.cloudypanda.redstonedebugger.debug;

import org.jspecify.annotations.Nullable;

public record Cause(Kind kind, long parent, @Nullable Actor actor, int delay) {
	public enum Kind {
		DIRECT,
		NEIGHBOR_UPDATE,
		SCHEDULED_TICK,
		BLOCK_EVENT,
		MOVEMENT_FINISHED
	}

	public static final long NO_PARENT = -1;

	static Cause direct(Actor actor) {
		return new Cause(Kind.DIRECT, NO_PARENT, actor, 0);
	}

	static Cause of(Kind kind, @Nullable Origin origin, long now) {
		return origin == null
			? new Cause(kind, NO_PARENT, null, 0)
			: new Cause(kind, origin.parent(), origin.actor(), (int) (now - origin.tick()));
	}

	public boolean hasParent() {
		return this.parent != NO_PARENT;
	}
}

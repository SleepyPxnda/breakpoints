package de.cloudypanda.redstonedebugger.debug;

import org.jspecify.annotations.Nullable;

public record Origin(long parent, @Nullable Actor actor, long tick) {
}

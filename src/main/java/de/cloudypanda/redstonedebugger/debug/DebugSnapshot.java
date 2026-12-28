package de.cloudypanda.redstonedebugger.debug;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

public record DebugSnapshot(
	DebugMode mode,
	boolean paused,
	long tick,
	int steps,
	boolean intervened,
	Map<ResourceKey<Level>, TickChanges> changes,
	List<TriggeredBreakpoint> triggered,
	List<Breakpoint> breakpoints,
	History history
) {
	static DebugSnapshot inactive(List<Breakpoint> breakpoints) {
		return new DebugSnapshot(DebugMode.OFF, false, 0, 0, false, Map.of(), List.of(), breakpoints, History.EMPTY);
	}

	static DebugSnapshot editing(long tick, List<Breakpoint> breakpoints) {
		return new DebugSnapshot(DebugMode.EDIT, false, tick, 0, false, Map.of(), List.of(), breakpoints, History.EMPTY);
	}

	public boolean active() {
		return this.mode != DebugMode.OFF;
	}

	public TickChanges changesIn(ResourceKey<Level> dimension) {
		return this.changes.getOrDefault(dimension, TickChanges.NONE);
	}

	public Set<BlockPos> triggeredIn(ResourceKey<Level> dimension) {
		return this.triggered.stream()
			.map(TriggeredBreakpoint::position)
			.filter(position -> position.dimension() == dimension)
			.map(GlobalPos::pos)
			.collect(Collectors.toSet());
	}

	public List<Breakpoint> breakpointsIn(ResourceKey<Level> dimension) {
		return this.breakpoints.stream().filter(breakpoint -> breakpoint.position().dimension() == dimension).toList();
	}

	public int disabledBreakpoints() {
		return (int) this.breakpoints.stream().filter(breakpoint -> !breakpoint.enabled()).count();
	}
}

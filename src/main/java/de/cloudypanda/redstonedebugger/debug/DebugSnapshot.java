package de.cloudypanda.redstonedebugger.debug;

import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

public record DebugSnapshot(
	boolean active,
	boolean paused,
	long tick,
	int steps,
	boolean intervened,
	Map<ResourceKey<Level>, List<BlockPos>> changes
) {
	public static final DebugSnapshot INACTIVE = new DebugSnapshot(false, false, 0, 0, false, Map.of());

	public List<BlockPos> changesIn(ResourceKey<Level> dimension) {
		return this.changes.getOrDefault(dimension, List.of());
	}
}

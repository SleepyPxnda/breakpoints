package de.cloudypanda.redstonedebugger.debug;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

final class ChangeRecorder {
	private final Map<ResourceKey<Level>, List<BlockChange>> changes = new HashMap<>();
	private final Map<GlobalPos, TriggeredBreakpoint> triggered = new LinkedHashMap<>();

	void clear() {
		this.changes.clear();
		this.triggered.clear();
	}

	void record(GlobalPos position, BlockState before, BlockState after) {
		this.changes
			.computeIfAbsent(position.dimension(), dimension -> new ArrayList<>())
			.add(new BlockChange(position.pos(), before, after));
	}

	void trigger(GlobalPos position, BlockState before, BlockState after) {
		this.triggered.putIfAbsent(position, new TriggeredBreakpoint(position, before.isAir() ? after : before));
	}

	boolean hasTriggered() {
		return !this.triggered.isEmpty();
	}

	List<TriggeredBreakpoint> triggered() {
		return List.copyOf(this.triggered.values());
	}

	Map<ResourceKey<Level>, TickChanges> changes() {
		Map<ResourceKey<Level>, TickChanges> finished = new HashMap<>();
		this.changes.forEach((dimension, order) -> finished.put(dimension, TickChanges.of(order)));
		return Map.copyOf(finished);
	}
}

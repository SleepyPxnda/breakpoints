package de.cloudypanda.redstonedebugger.debug;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;

public record TickChanges(List<BlockChange> order, List<BlockPos> positions, Map<BlockPos, List<Integer>> numbers) {
	public static final TickChanges NONE = new TickChanges(List.of(), List.of(), Map.of());

	static TickChanges of(List<BlockChange> order) {
		Map<BlockPos, List<Integer>> numbers = new LinkedHashMap<>();
		for (int index = 0; index < order.size(); index++) {
			numbers.computeIfAbsent(order.get(index).pos(), pos -> new ArrayList<>()).add(index + 1);
		}
		return new TickChanges(List.copyOf(order), List.copyOf(numbers.keySet()), Map.copyOf(numbers));
	}
}

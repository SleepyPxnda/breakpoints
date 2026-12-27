package de.cloudypanda.redstonedebugger.debug;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

final class ChangeRecorder {
	private final Map<ResourceKey<Level>, Map<BlockPos, Original>> originals = new HashMap<>();

	void clear() {
		this.originals.clear();
	}

	void record(LevelChunk chunk, BlockPos pos, BlockState before) {
		this.originals
			.computeIfAbsent(chunk.getLevel().dimension(), dimension -> new LinkedHashMap<>())
			.putIfAbsent(pos.immutable(), new Original(chunk, before));
	}

	Map<ResourceKey<Level>, List<BlockPos>> finish() {
		Map<ResourceKey<Level>, List<BlockPos>> changes = new HashMap<>();
		this.originals.forEach((dimension, blocks) -> {
			List<BlockPos> changed = blocks.entrySet().stream()
				.filter(entry -> entry.getValue().differsAt(entry.getKey()))
				.map(Map.Entry::getKey)
				.toList();
			if (!changed.isEmpty()) {
				changes.put(dimension, changed);
			}
		});
		this.originals.clear();
		return Map.copyOf(changes);
	}

	private record Original(LevelChunk chunk, BlockState state) {
		boolean differsAt(BlockPos pos) {
			return this.chunk.getBlockState(pos) != this.state;
		}
	}
}

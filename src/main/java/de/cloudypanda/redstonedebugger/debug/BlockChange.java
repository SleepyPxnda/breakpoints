package de.cloudypanda.redstonedebugger.debug;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public record BlockChange(BlockPos pos, BlockState before, BlockState after) {
}

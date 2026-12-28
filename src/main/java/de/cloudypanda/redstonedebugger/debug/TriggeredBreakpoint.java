package de.cloudypanda.redstonedebugger.debug;

import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.block.state.BlockState;

public record TriggeredBreakpoint(GlobalPos position, BlockState state, long change) {
}

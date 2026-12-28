package de.cloudypanda.redstonedebugger.debug;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.block.state.BlockState;

public record BlockChange(long id, long tick, boolean betweenTicks, GlobalPos position, BlockState before, BlockState after, Cause cause) {
	public BlockPos pos() {
		return this.position.pos();
	}

	public boolean onlyOutput() {
		return this.before == this.after;
	}
}

package de.cloudypanda.redstonedebugger.gametest;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RepeaterBlock;

public final class RedstoneBaselineGameTest {
	private static final BlockPos REPEATER = new BlockPos(1, 1, 1);
	private static final BlockPos SOURCE = REPEATER.north();
	private static final int REPEATER_DELAY = 2;

	@GameTest
	public void repeaterTurnsOnAfterExactlyTwoTicks(GameTestHelper context) {
		context.setBlock(REPEATER.below(), Blocks.STONE);
		context.setBlock(REPEATER, Blocks.REPEATER.defaultBlockState().setValue(RepeaterBlock.FACING, Direction.NORTH));
		context.setBlock(SOURCE, Blocks.REDSTONE_BLOCK);

		context.runAfterDelay(REPEATER_DELAY - 1, () -> context.assertBlockProperty(REPEATER, RepeaterBlock.POWERED, false));
		context.runAfterDelay(REPEATER_DELAY, () -> {
			context.assertBlockProperty(REPEATER, RepeaterBlock.POWERED, true);
			context.succeed();
		});
	}
}

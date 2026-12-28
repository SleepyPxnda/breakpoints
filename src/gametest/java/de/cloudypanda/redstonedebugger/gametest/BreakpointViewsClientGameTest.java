package de.cloudypanda.redstonedebugger.gametest;

import de.cloudypanda.redstonedebugger.client.screen.BreakpointListScreen;
import de.cloudypanda.redstonedebugger.client.screen.DebuggerSettingsScreen;
import de.cloudypanda.redstonedebugger.client.settings.AccentColor;
import de.cloudypanda.redstonedebugger.client.trace.StepKind;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.state.BlockState;

@SuppressWarnings("UnstableApiUsage")
public final class BreakpointViewsClientGameTest implements FabricClientGameTest {
	private static final BlockPos SOURCE = new BlockPos(14, -57, 16);
	private static final BlockPos REPEATER = SOURCE.east();
	private static final BlockPos PISTON = SOURCE.east(3);
	private static final BlockPos LAMP = SOURCE.offset(2, 0, 1);
	private static final BlockPos BARREL = SOURCE.offset(4, 0, -2);
	private static final BlockPos LONG_LINE = SOURCE.offset(0, 0, -4);
	private static final BlockPos STAND = SOURCE.offset(3, 2, 6);
	private static final int LONG_LINE_LENGTH = 14;
	private static final int FEWEST_CUBE_PIXELS = 100;
	private static final int FEWEST_NUMBER_PIXELS = 500;
	private static final int FEWEST_TINTED_PIXELS = 1000;
	private static final double SMALLEST_KEPT_SHARE = 0.7;

	@Override
	public void runTest(ClientGameTestContext context) {
		context.getInput().resizeWindow(1280, 720);
		DebuggerControls controls = new DebuggerControls(context);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			server.runOnServer(running -> build(running.overworld()));
			context.waitTicks(10);
			context.getInput().lookAt(SOURCE.offset(2, 0, 0));
			world.getConnection().waitForChunksRender();

			controls.start();
			Path without = context.takeScreenshot("breakpoints-none");
			controls.toggleBreakpoints(Level.OVERWORLD, PISTON, LAMP, BARREL);
			Path running = context.takeScreenshot("breakpoints-running");
			DebuggerControls.checkEquals(0, accentPixels(without), "Accent pixels in the world without breakpoints");
			DebuggerControls.check(accentPixels(running) > FEWEST_CUBE_PIXELS, "The breakpoints should be drawn as cubes");

			power(server, SOURCE);
			context.waitFor(client -> controls.snapshot().paused());
			context.waitTicks(3);
			Path hit = context.takeScreenshot("breakpoints-hit");
			DebuggerControls.check(tintedPixels(running, hit) > FEWEST_TINTED_PIXELS, "The triggered blocks should be tinted");

			controls.openSettings();
			context.waitForScreen(DebuggerSettingsScreen.class);
			context.takeScreenshot("breakpoints-settings");
			context.clickScreenButton("breakpoints.settings.toggle.numbers");
			context.clickScreenButton("breakpoints.settings.done");
			context.waitTicks(3);
			Path unnumbered = context.takeScreenshot("breakpoints-hit-without-numbers");
			DebuggerControls.check(stepPixels(hit) - stepPixels(unnumbered) > FEWEST_NUMBER_PIXELS, "The changed blocks should be numbered");
			controls.openSettings();
			context.waitForScreen(DebuggerSettingsScreen.class);
			context.getInput().resizeWindow(854, 480);
			context.waitTicks(3);
			context.takeScreenshot("breakpoints-settings-small-window");
			context.clickScreenButton("breakpoints.settings.reset");
			context.waitTicks(2);
			DebuggerControls.checkEquals(3, controls.snapshot().breakpoints().size(), "Breakpoints after resetting the settings");
			context.getInput().resizeWindow(1280, 720);
			context.waitTicks(3);
			context.clickScreenButton("breakpoints.settings.breakpoints.show");
			context.waitForScreen(BreakpointListScreen.class);
			context.waitTicks(3);
			context.clickScreenButton("breakpoints.list.remove_all");
			context.waitTicks(3);
			DebuggerControls.checkEquals(List.of(), controls.breakpoints(), "Breakpoints after removing all");
			context.clickScreenButton("breakpoints.list.done");
			context.waitForScreen(DebuggerSettingsScreen.class);
			context.takeScreenshot("breakpoints-settings-removed");
			context.clickScreenButton("breakpoints.settings.done");
			controls.pauseOrResume();

			BlockPos first = LONG_LINE.east(5);
			controls.toggleBreakpoints(Level.OVERWORLD, first, first.east(2), first.east(4), first.east(6));
			power(server, LONG_LINE);
			context.waitFor(client -> controls.snapshot().paused());
			context.waitTicks(3);
			DebuggerControls.checkEquals(4, controls.snapshot().triggered().size(), "Breakpoints hit in the same tick");
			context.takeScreenshot("breakpoints-many-changes");
			context.getInput().resizeWindow(854, 480);
			context.waitTicks(3);
			context.takeScreenshot("breakpoints-small-window");
			context.getInput().resizeWindow(2560, 1440);
			context.waitTicks(3);
			Path manyHit = context.takeScreenshot("breakpoints-large-window");
			controls.pauseOrResume();
			Path resumed = context.takeScreenshot("breakpoints-large-window-resumed");
			DebuggerControls.check(accentPixels(resumed) > FEWEST_CUBE_PIXELS, "The cubes should stay after resuming");
			DebuggerControls.check(keptAccentShare(resumed, manyHit) > SMALLEST_KEPT_SHARE, "The cubes should stay filled on triggered blocks");
			context.getInput().resizeWindow(1280, 720);
			controls.toggle();
		}
	}

	private static int accentPixels(Path screenshot) {
		return Screenshots.countPixels(screenshot, AccentColor.RED.argb(), 0.3, 0.2, 0.95, 0.85);
	}

	private static double keptAccentShare(Path expected, Path actual) {
		return Screenshots.shareKept(expected, actual, AccentColor.RED.argb(), 0.3, 0.2, 0.95, 0.85);
	}

	private static int stepPixels(Path screenshot) {
		return Stream.of(StepKind.values()).mapToInt(kind -> Screenshots.countSimilar(screenshot, kind.argb(), 0.3, 0.2, 0.95, 0.85)).sum();
	}

	private static int tintedPixels(Path before, Path after) {
		return Screenshots.countTinted(before, after, StepKind.MOVEMENT.argb(), 0.3, 0.2, 0.95, 0.85);
	}

	private static void power(TestServerContext server, BlockPos pos) {
		server.runOnServer(running -> running.overworld().setBlockAndUpdate(pos, Blocks.REDSTONE_BLOCK.defaultBlockState()));
	}

	private static void build(ServerLevel level) {
		for (BlockPos pos : BlockPos.betweenClosed(SOURCE.offset(-1, -1, -6), SOURCE.offset(LONG_LINE_LENGTH + 2, -1, 3))) {
			place(level, pos, Blocks.SMOOTH_STONE.defaultBlockState());
		}
		BlockState repeater = Blocks.REPEATER.defaultBlockState().setValue(RepeaterBlock.FACING, Direction.WEST);
		place(level, BARREL, Blocks.BARREL.defaultBlockState());
		place(level, LAMP, Blocks.REDSTONE_LAMP.defaultBlockState());
		place(level, PISTON, Blocks.STICKY_PISTON.defaultBlockState().setValue(DirectionalBlock.FACING, Direction.EAST));
		place(level, PISTON.east(), Blocks.SANDSTONE.defaultBlockState());
		place(level, REPEATER.east(), Blocks.REDSTONE_WIRE.defaultBlockState());
		place(level, REPEATER, repeater);
		for (int x = 2; x <= LONG_LINE_LENGTH; x++) {
			place(level, LONG_LINE.east(x), Blocks.REDSTONE_WIRE.defaultBlockState());
		}
		for (int x = 5; x <= LONG_LINE_LENGTH; x += 2) {
			place(level, LONG_LINE.offset(x, -1, 0), Blocks.REDSTONE_LAMP.defaultBlockState());
		}
		place(level, LONG_LINE.east(), repeater);
		place(level, STAND.below(), Blocks.SMOOTH_STONE.defaultBlockState());
		level.getServer().getPlayerList().getPlayers().forEach(player -> {
			player.setGameMode(GameType.CREATIVE);
			player.teleportTo(STAND.getX() + 0.5, STAND.getY(), STAND.getZ() + 0.5);
		});
	}

	private static void place(ServerLevel level, BlockPos pos, BlockState state) {
		level.setBlock(pos, state, Block.UPDATE_ALL);
	}
}

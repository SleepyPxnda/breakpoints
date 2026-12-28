package de.cloudypanda.redstonedebugger.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import de.cloudypanda.redstonedebugger.client.screen.BreakpointListScreen;
import de.cloudypanda.redstonedebugger.client.settings.AccentColor;
import de.cloudypanda.redstonedebugger.client.ui.Palette;
import de.cloudypanda.redstonedebugger.debug.Breakpoint;
import de.cloudypanda.redstonedebugger.debug.DebugMode;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import org.joml.Vector2d;

@SuppressWarnings("UnstableApiUsage")
public final class BreakpointListClientGameTest implements FabricClientGameTest {
	private static final BlockPos LAMP = new BlockPos(16, -57, 16);
	private static final BlockPos PISTON = LAMP.east(2);
	private static final BlockPos OBSERVER = LAMP.east(4);
	private static final BlockPos EMPTY = LAMP.offset(2, 1, 0);
	private static final BlockPos IN_NETHER = new BlockPos(-13, 100, 26);
	private static final BlockPos FAR_AWAY = new BlockPos(100_000, 64, -100_000);
	private static final BlockPos STAND = LAMP.offset(2, 1, 6);
	private static final String LAMP_ROW = "Redstone Lamp at 16 −57 16, Overworld";
	private static final String NETHER_ROW = "Block of Gold at −13 100 26, The Nether";
	private static final String REMOVE = "Remove";
	private static final int MANY = 30;
	private static final int FEWEST_CUBE_PIXELS = 100;

	@Override
	public void runTest(ClientGameTestContext context) {
		context.getInput().resizeWindow(1280, 720);
		DebuggerControls controls = new DebuggerControls(context);
		TestWorldSave save;
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			save = world.getWorldSave();
			TestServerContext server = world.getServer();
			server.runOnServer(running -> {
				prepare(running.overworld());
				ServerLevel nether = nether(running.getLevel(Level.NETHER));
				keepLoaded(nether, true);
				nether.getChunk(IN_NETHER);
				nether.setBlockAndUpdate(IN_NETHER, Blocks.GOLD_BLOCK.defaultBlockState());
			});
			context.waitTicks(10);
			context.getInput().lookAt(PISTON);
			world.getConnection().waitForChunksRender();

			opensWhileTheDebuggerIsClosed(context, controls);
			listsEveryDimension(context, controls);
			passesDisabledBreakpoints(context, controls, server);
			stopsAtEnabledBreakpoints(context, controls, server);
			removesOnlyTheChosenOne(context, controls);
			server.runOnServer(running -> keepLoaded(nether(running.getLevel(Level.NETHER)), false));
		}
		keepsDisabledBreakpoints(context, controls, save);
		readsTheFormerFormat(context, controls, save);
	}

	private static void opensWhileTheDebuggerIsClosed(ClientGameTestContext context, DebuggerControls controls) {
		openList(context, controls);
		DebuggerControls.check(!controls.snapshot().active(), "The list should open while the debugger is closed");
		context.takeScreenshot("list-empty");
		closeList(context, controls);
	}

	private static void listsEveryDimension(ClientGameTestContext context, DebuggerControls controls) {
		controls.toggle();
		controls.toggleBreakpoints(Level.OVERWORLD, LAMP, PISTON, OBSERVER, EMPTY);
		controls.toggleBreakpoints(Level.NETHER, IN_NETHER);
		Path enabled = context.takeScreenshot("list-markers-enabled");
		openList(context, controls);
		DebuggerControls.checkEquals(
			List.of(
				LAMP_ROW,
				"Sticky Piston at 18 −57 16, Overworld",
				"Observer at 20 −57 16, Overworld",
				"Air at 18 −56 16, Overworld",
				NETHER_ROW
			),
			rows(context),
			"Rows of the list"
		);
		click(context, LAMP_ROW, 0);
		click(context, NETHER_ROW, 0);
		DebuggerControls.checkEquals(List.of(at(LAMP), GlobalPos.of(Level.NETHER, IN_NETHER)), disabled(controls), "Disabled breakpoints");
		context.getInput().setCursorPos(1, 1);
		context.waitTicks(2);
		context.takeScreenshot("list-some-disabled");
		closeList(context, controls);
		Path disabled = context.takeScreenshot("list-markers-disabled");
		DebuggerControls.checkEquals(0, cubePixels(enabled, Palette.LINE_STRONG), "Gray pixels while all breakpoints are enabled");
		DebuggerControls.check(cubePixels(disabled, Palette.LINE_STRONG) > FEWEST_CUBE_PIXELS, "The disabled breakpoint should be gray");
		DebuggerControls.check(
			cubePixels(disabled, AccentColor.RED.argb()) < cubePixels(enabled, AccentColor.RED.argb()),
			"The disabled breakpoint should lose the accent"
		);
	}

	private static void passesDisabledBreakpoints(ClientGameTestContext context, DebuggerControls controls, TestServerContext server) {
		controls.evaluate();
		context.waitFor(client -> controls.snapshot().mode() == DebugMode.EVALUATE);
		change(context, server, Blocks.STONE);
		DebuggerControls.check(!controls.snapshot().paused(), "A disabled breakpoint should not pause the world");
		controls.pauseOrResume();
		context.waitFor(client -> controls.snapshot().paused());
		DebuggerControls.check(controls.snapshot().triggered().isEmpty(), "A disabled breakpoint should not be hit");
		DebuggerControls.check(
			controls.snapshot().history().changes().stream().anyMatch(change -> change.position().equals(at(LAMP))),
			"Changes at a disabled breakpoint should be recorded"
		);
		controls.pauseOrResume();
	}

	private static void stopsAtEnabledBreakpoints(ClientGameTestContext context, DebuggerControls controls, TestServerContext server) {
		String stoneRow = "Stone at 16 −57 16, Overworld";
		openList(context, controls);
		DebuggerControls.checkEquals(stoneRow, rows(context).getFirst(), "Row after the block changed");
		click(context, stoneRow, 0);
		change(context, server, Blocks.REDSTONE_LAMP);
		DebuggerControls.check(controls.snapshot().paused(), "The breakpoint should pause again, even while the list is open");
		DebuggerControls.checkEquals(1, controls.snapshot().triggered().size(), "Triggered breakpoints");
		click(context, LAMP_ROW, 0);
		DebuggerControls.check(controls.snapshot().paused(), "Disabling should not end the pause");
		context.getInput().setCursorPos(1, 1);
		context.waitTicks(2);
		context.takeScreenshot("list-paused");
		closeList(context, controls);
		controls.pauseOrResume();
	}

	private static void removesOnlyTheChosenOne(ClientGameTestContext context, DebuggerControls controls) {
		openList(context, controls);
		click(context, REMOVE, 1);
		DebuggerControls.checkEquals(
			List.of(at(LAMP), at(OBSERVER), at(EMPTY), GlobalPos.of(Level.NETHER, IN_NETHER)),
			controls.breakpoints(),
			"Breakpoints after removing the piston"
		);
		DebuggerControls.checkEquals(4, rows(context).size(), "Rows after removing the piston");
		controls.hold(InputConstants.KEY_RETURN);
		DebuggerControls.checkEquals(
			List.of(at(LAMP), at(EMPTY), GlobalPos.of(Level.NETHER, IN_NETHER)),
			controls.breakpoints(),
			"Breakpoints after holding Enter on the button"
		);
		doubleClick(context, REMOVE, 1);
		DebuggerControls.checkEquals(
			List.of(at(LAMP), GlobalPos.of(Level.NETHER, IN_NETHER)),
			controls.breakpoints(),
			"Breakpoints after a double click"
		);
		closeList(context, controls);
		controls.toggle();
	}

	private static void keepsDisabledBreakpoints(ClientGameTestContext context, DebuggerControls controls, TestWorldSave save) {
		try (TestSingleplayerContext world = save.open()) {
			world.getConnection().waitForChunksRender();
			DebuggerControls.checkEquals(
				List.of(at(LAMP), GlobalPos.of(Level.NETHER, IN_NETHER)),
				disabled(controls),
				"Disabled breakpoints after reloading the world"
			);
			boolean loaded = world.getServer().computeOnServer(running ->
				nether(running.getLevel(Level.NETHER)).getChunkSource().getChunkNow(IN_NETHER.getX() >> 4, IN_NETHER.getZ() >> 4) != null
			);
			DebuggerControls.check(!loaded, "The list should not load the chunk in the Nether");
			openList(context, controls);
			DebuggerControls.checkEquals(NETHER_ROW, rows(context).getLast(), "Row with the last known block");
			closeList(context, controls);
		}
	}

	private static void readsTheFormerFormat(ClientGameTestContext context, DebuggerControls controls, TestWorldSave save) {
		String overworld = "{\"dimension\":\"minecraft:overworld\",\"pos\":[%d,%d,%d]%s}";
		List<String> stored = Stream.concat(
			Stream.of(
				overworld.formatted(FAR_AWAY.getX(), FAR_AWAY.getY(), FAR_AWAY.getZ(), ""),
				overworld.formatted(FAR_AWAY.getX(), FAR_AWAY.getY() + 1, FAR_AWAY.getZ(), ",\"block\":\"removed_mod:block\"")
			),
			IntStream.range(0, MANY).mapToObj(index -> overworld.formatted(LAMP.getX() + index % 5, LAMP.getY() + index / 5, LAMP.getZ(), ""))
		).toList();
		try {
			Files.writeString(save.getSaveDirectory().resolve("breakpoints.json"), "{\"breakpoints\":[" + String.join(",", stored) + "]}");
		} catch (IOException exception) {
			throw new UncheckedIOException(exception);
		}
		try (TestSingleplayerContext world = save.open()) {
			world.getConnection().waitForChunksRender();
			List<Breakpoint> breakpoints = controls.snapshot().breakpoints();
			DebuggerControls.checkEquals(MANY + 2, breakpoints.size(), "Breakpoints from the former format");
			DebuggerControls.checkEquals(0, controls.snapshot().disabledBreakpoints(), "Disabled breakpoints from the former format");
			DebuggerControls.checkEquals(Optional.empty(), breakpoints.get(1).block(), "Block of a removed mod");
			context.waitFor(client -> controls.snapshot().breakpoints().get(2).block().equals(Optional.of(Blocks.REDSTONE_LAMP)));

			openList(context, controls);
			DebuggerControls.checkEquals("Unknown block at 100000 64 −100000, Overworld", rows(context).getFirst(), "Row without a known block");
			context.takeScreenshot("list-many");
			context.getInput().resizeWindow(854, 480);
			context.waitTicks(3);
			context.getInput().setCursorPos(427, 240);
			context.getInput().scroll(-MANY);
			context.waitTicks(3);
			DebuggerControls.checkEquals("Air at 20 −52 16, Overworld", rows(context).getLast(), "Last row after scrolling down");
			context.takeScreenshot("list-many-small-window");
			context.getInput().pressKey(InputConstants.KEY_HOME);
			context.waitTicks(2);
			DebuggerControls.checkEquals("Unknown block at 100000 64 −100000, Overworld", rows(context).getFirst(), "First row after scrolling up");
			context.getInput().resizeWindow(2560, 1440);
			context.waitTicks(3);
			context.takeScreenshot("list-many-large-window");
			context.getInput().resizeWindow(1280, 720);
			context.waitTicks(3);
			context.clickScreenButton("breakpoints.list.remove_all");
			context.waitTicks(3);
			DebuggerControls.checkEquals(List.of(), controls.breakpoints(), "Breakpoints after removing all");
			context.clickScreenButton("breakpoints.list.done");
			context.waitFor(client -> client.gui.screen() == null);
		}
	}

	private static void openList(ClientGameTestContext context, DebuggerControls controls) {
		controls.breakpointList();
		context.waitForScreen(BreakpointListScreen.class);
		context.waitTicks(2);
	}

	private static void closeList(ClientGameTestContext context, DebuggerControls controls) {
		controls.breakpointList();
		context.waitFor(client -> client.gui.screen() == null);
	}

	private static List<String> rows(ClientGameTestContext context) {
		return context.computeOnClient(client -> widgets(client.gui.screen()).map(widget -> widget.getMessage().getString()).filter(text -> text.contains(" at ")).toList());
	}

	private static void doubleClick(ClientGameTestContext context, String message, int index) {
		click(context, message, index);
		context.runOnClient(client -> {
			double scale = client.getWindow().getGuiScale();
			MouseButtonInfo button = new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 0);
			client.gui.screen().mouseClicked(new MouseButtonEvent(client.mouseHandler.xpos() / scale, client.mouseHandler.ypos() / scale, button), true);
		});
		context.waitTicks(4);
	}

	private static void click(ClientGameTestContext context, String message, int index) {
		moveTo(context, message, index);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(4);
	}

	private static void moveTo(ClientGameTestContext context, String message, int index) {
		Vector2d center = context.computeOnClient(client -> {
			AbstractWidget button = widgets(client.gui.screen()).filter(widget -> widget.getMessage().getString().equals(message)).skip(index).findFirst()
				.orElseThrow(() -> new AssertionError("Missing in the list: " + message));
			double scale = client.getWindow().getGuiScale();
			return new Vector2d(button.getX() + button.getWidth() / 2.0, button.getY() + button.getHeight() / 2.0).mul(scale);
		});
		context.getInput().setCursorPos(center.x, center.y);
	}

	private static Stream<AbstractWidget> widgets(Screen screen) {
		return screen.children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast).filter(widget -> widget.visible);
	}

	private static List<GlobalPos> disabled(DebuggerControls controls) {
		return controls.snapshot().breakpoints().stream().filter(breakpoint -> !breakpoint.enabled()).map(Breakpoint::position).toList();
	}

	private static int cubePixels(Path screenshot, int color) {
		return Screenshots.countPixels(screenshot, color, 0.3, 0.2, 0.95, 0.85);
	}

	private static void change(ClientGameTestContext context, TestServerContext server, Block block) {
		server.runOnServer(running -> running.overworld().setBlockAndUpdate(LAMP, block.defaultBlockState()));
		context.waitTicks(5);
	}

	private static void prepare(ServerLevel level) {
		level.getGameRules().set(GameRules.RANDOM_TICK_SPEED, 0, level.getServer());
		level.setBlockAndUpdate(LAMP, Blocks.REDSTONE_LAMP.defaultBlockState());
		level.setBlockAndUpdate(PISTON, Blocks.STICKY_PISTON.defaultBlockState());
		level.setBlockAndUpdate(OBSERVER, Blocks.OBSERVER.defaultBlockState());
		level.setBlockAndUpdate(STAND.below(), Blocks.SMOOTH_STONE.defaultBlockState());
		level.getServer().getPlayerList().getPlayers().forEach(player -> {
			player.setGameMode(GameType.CREATIVE);
			player.teleportTo(STAND.getX() + 0.5, STAND.getY(), STAND.getZ() + 0.5);
		});
	}

	private static void keepLoaded(ServerLevel level, boolean loaded) {
		level.setChunkForced(IN_NETHER.getX() >> 4, IN_NETHER.getZ() >> 4, loaded);
	}

	private static ServerLevel nether(ServerLevel nether) {
		if (nether == null) {
			throw new AssertionError("The Nether is missing");
		}
		return nether;
	}

	private static GlobalPos at(BlockPos pos) {
		return GlobalPos.of(Level.OVERWORLD, pos);
	}
}

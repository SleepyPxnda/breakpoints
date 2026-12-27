package de.cloudypanda.redstonedebugger.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import de.cloudypanda.redstonedebugger.client.screen.DebuggerSettingsScreen;
import de.cloudypanda.redstonedebugger.client.settings.AccentColor;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

@SuppressWarnings("UnstableApiUsage")
public final class ViewsClientGameTest implements FabricClientGameTest {
	private static final BlockPos OBSERVER = new BlockPos(16, -57, 16);
	private static final BlockPos STAND = OBSERVER.offset(2, 1, 6);
	private static final int STEPS_UNTIL_CHANGE = 8;
	private static final int FEWEST_MARKER_PIXELS = 500;

	@Override
	public void runTest(ClientGameTestContext context) {
		context.getInput().resizeWindow(1280, 720);
		useLanguage(context, "de_de");
		DebuggerControls controls = new DebuggerControls(context);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			this.showCircuit(context, world);

			controls.toggle();
			context.takeScreenshot("debug-mode-running");

			controls.pauseOrResume();
			for (int step = 0; step < STEPS_UNTIL_CHANGE && controls.snapshot().changesIn(Level.OVERWORLD).size() < 3; step++) {
				controls.step();
			}
			DebuggerControls.check(!controls.snapshot().changesIn(Level.OVERWORLD).isEmpty(), "A step should change blocks");
			DebuggerControls.check(
				markerPixels(context.takeScreenshot("debug-mode-paused")) > FEWEST_MARKER_PIXELS,
				"The changed blocks should be outlined"
			);

			world.getServer().runOnServer(server -> server.overworld().setBlockAndUpdate(OBSERVER.offset(-2, 0, 1), Blocks.REDSTONE_BLOCK.defaultBlockState()));
			context.waitTicks(3);
			DebuggerControls.check(controls.snapshot().intervened(), "The change should be reported");
			context.takeScreenshot("debug-mode-intervention");

			controls.holdSettingsKey();
			DebuggerControls.check(settingsOpen(context), "Holding the settings key should open the settings once");
			controls.holdSettingsKey();
			DebuggerControls.check(!settingsOpen(context), "Holding the settings key again should close them once");
			controls.openSettings();
			context.waitForScreen(DebuggerSettingsScreen.class);
			context.takeScreenshot("debug-mode-settings");
			context.clickScreenButton("redstone-debugger.settings.color.teal");
			context.clickScreenButton("redstone-debugger.settings.position.bottom_right");
			context.clickScreenButton("redstone-debugger.settings.toggle.steps");
			context.waitTicks(2);
			context.takeScreenshot("debug-mode-settings-changed");
			context.getInput().pressKey(InputConstants.KEY_TAB);
			context.clickScreenButton("redstone-debugger.settings.reset");
			context.getInput().resizeWindow(854, 480);
			context.waitTicks(3);
			context.takeScreenshot("debug-mode-settings-small-window");
			controls.openSettings();
			DebuggerControls.check(!settingsOpen(context), "The settings key should close the settings");

			context.getInput().resizeWindow(1280, 720);
			context.runOnClient(client -> client.gui.hud.toggle());
			context.waitTicks(3);
			context.takeScreenshot("debug-mode-hidden-interface");
			context.runOnClient(client -> client.gui.hud.toggle());

			context.getInput().resizeWindow(2560, 1440);
			controls.openSettings();
			context.takeScreenshot("debug-mode-large-window");
			context.clickScreenButton("redstone-debugger.settings.done");
			context.getInput().resizeWindow(1280, 720);
			controls.toggle();
		}
		useLanguage(context, "en_us");
	}

	private static boolean settingsOpen(ClientGameTestContext context) {
		return context.computeOnClient(client -> client.gui.screen() instanceof DebuggerSettingsScreen);
	}

	private static int markerPixels(Path screenshot) {
		try {
			BufferedImage image = ImageIO.read(screenshot.toFile());
			int color = AccentColor.MAGENTA.argb();
			int count = 0;
			for (int y = image.getHeight() / 3; y < image.getHeight() * 3 / 4; y++) {
				for (int x = image.getWidth() / 4; x < image.getWidth() * 7 / 8; x++) {
					if (image.getRGB(x, y) == color) {
						count++;
					}
				}
			}
			return count;
		} catch (IOException exception) {
			throw new UncheckedIOException(exception);
		}
	}

	private void showCircuit(ClientGameTestContext context, TestSingleplayerContext world) {
		TestServerContext server = world.getServer();
		server.runOnServer(running -> {
			running.overworld().setBlockAndUpdate(STAND.below(), Blocks.SMOOTH_STONE.defaultBlockState());
			new TestCircuit(OBSERVER).build(running.overworld());
			running.getPlayerList().getPlayers().forEach(player -> {
				player.setGameMode(GameType.CREATIVE);
				player.teleportTo(STAND.getX() + 0.5, STAND.getY(), STAND.getZ() + 0.5);
			});
		});
		context.waitTicks(10);
		context.getInput().lookAt(OBSERVER.offset(1, 0, 0));
		world.getConnection().waitForChunksRender();
	}

	private static void useLanguage(ClientGameTestContext context, String language) {
		var reload = context.computeOnClient(client -> {
			client.getLanguageManager().setSelected(language);
			client.options.languageCode = language;
			return client.reloadResourcePacks();
		});
		context.waitFor(client -> reload.isDone() && client.gui.overlay() == null, 1200);
	}
}

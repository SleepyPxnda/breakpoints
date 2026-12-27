package de.cloudypanda.redstonedebugger.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.cloudypanda.redstonedebugger.RedstoneDebugger;
import de.cloudypanda.redstonedebugger.client.screen.DebuggerSettingsScreen;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.locale.Language;

@SuppressWarnings("UnstableApiUsage")
public final class LanguageClientGameTest implements FabricClientGameTest {
	private static final int TICKS_WITH_SEPARATOR = 1000;
	private static final int SPRINT_TIMEOUT = 2400;

	@Override
	public void runTest(ClientGameTestContext context) {
		context.getInput().resizeWindow(1280, 720);
		Screenshots.useLanguage(context, "de_de");
		DebuggerControls.checkEquals("Fertig", translation(context, "gui.done"), "Minecraft text in German");
		JsonObject english = englishTexts();
		DebuggerControls.check(!english.isEmpty(), "The mod should have English texts");
		english.entrySet().forEach(entry -> DebuggerControls.checkEquals(
			entry.getValue().getAsString(),
			translation(context, entry.getKey()),
			entry.getKey() + " with Minecraft in German"
		));

		DebuggerControls controls = new DebuggerControls(context);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runCommand("tick sprint " + 2 * TICKS_WITH_SEPARATOR);
			context.waitFor(client -> client.level != null && client.level.getGameTime() > TICKS_WITH_SEPARATOR, SPRINT_TIMEOUT);
			world.getServer().runCommand("tick sprint stop");
			controls.toggle();
			controls.pauseOrResume();
			context.waitFor(client -> controls.snapshot().paused());
			context.waitTicks(3);
			context.takeScreenshot("language-panel");
			controls.openSettings();
			context.waitForScreen(DebuggerSettingsScreen.class);
			context.takeScreenshot("language-settings");
			context.setScreen(() -> new KeyBindsScreen(null, Minecraft.getInstance().options));
			context.waitForScreen(KeyBindsScreen.class);
			context.getInput().setCursorPos(640, 360);
			context.getInput().scroll(-200);
			context.waitTicks(3);
			context.takeScreenshot("language-key-binds");
			context.setScreen(() -> null);
			controls.toggle();
		}
		Screenshots.useLanguage(context, "en_us");
	}

	private static String translation(ClientGameTestContext context, String key) {
		return context.computeOnClient(client -> Language.getInstance().getOrDefault(key));
	}

	private static JsonObject englishTexts() {
		Path file = FabricLoader.getInstance()
			.getModContainer(RedstoneDebugger.MOD_ID)
			.flatMap(mod -> mod.findPath("assets/" + RedstoneDebugger.MOD_ID + "/lang/en_us.json"))
			.orElseThrow();
		try {
			return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
		} catch (IOException exception) {
			throw new UncheckedIOException(exception);
		}
	}
}

package de.cloudypanda.redstonedebugger.gametest;

import de.cloudypanda.redstonedebugger.client.FormerKeys;
import de.cloudypanda.redstonedebugger.client.settings.AccentColor;
import de.cloudypanda.redstonedebugger.client.settings.DebuggerSettings;
import de.cloudypanda.redstonedebugger.client.settings.HistoryLength;
import de.cloudypanda.redstonedebugger.client.settings.PanelCorner;
import de.cloudypanda.redstonedebugger.client.settings.Toggle;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

@SuppressWarnings("UnstableApiUsage")
public final class SettingsClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try {
			Path file = Files.createTempDirectory("breakpoints").resolve("settings.json");
			checkDefaults(new DebuggerSettings(file));

			DebuggerSettings changed = new DebuggerSettings(file);
			changed.setColor(AccentColor.TEAL);
			changed.setCorner(PanelCorner.BOTTOM_RIGHT);
			changed.setHistoryLength(HistoryLength.LONG);
			changed.setShown(Toggle.STEPS, false);
			DebuggerSettings reloaded = new DebuggerSettings(file);
			DebuggerControls.checkEquals(AccentColor.TEAL, reloaded.color(), "Stored color");
			DebuggerControls.checkEquals(PanelCorner.BOTTOM_RIGHT, reloaded.corner(), "Stored corner");
			DebuggerControls.checkEquals(HistoryLength.LONG, reloaded.historyLength(), "Stored history length");
			DebuggerControls.check(!reloaded.shows(Toggle.STEPS) && reloaded.shows(Toggle.TICK), "Only the steps should be hidden");

			for (String broken : new String[] {"", "{ broken", "[]", "{\"color\":\"PURPLE\",\"hidden\":[\"UNKNOWN\"]}"}) {
				Files.writeString(file, broken);
				checkDefaults(new DebuggerSettings(file));
			}
			takesOverSettingsFromTheFormerName();
			takesOverKeysFromTheFormerName();
		} catch (IOException exception) {
			throw new UncheckedIOException(exception);
		}
	}

	private static void takesOverSettingsFromTheFormerName() throws IOException {
		Path folder = Files.createTempDirectory("former-settings");
		Path former = folder.resolve("redstone-debugger.json");
		Path file = folder.resolve("breakpoints.json");
		Files.writeString(former, "{\"color\":\"MAGENTA\",\"corner\":\"BOTTOM_LEFT\",\"hidden\":[\"TICK\"]}");
		for (int start = 0; start < 2; start++) {
			DebuggerSettings settings = new DebuggerSettings(file);
			DebuggerControls.checkEquals(AccentColor.RED, settings.color(), "The former default color should become the new one");
			DebuggerControls.checkEquals(PanelCorner.BOTTOM_LEFT, settings.corner(), "Corner from the former file");
			DebuggerControls.check(!settings.shows(Toggle.TICK), "Hidden details from the former file");
		}
		DebuggerControls.check(!Files.exists(former), "The former file should be renamed");

		new DebuggerSettings(file).setColor(AccentColor.MAGENTA);
		DebuggerControls.checkEquals(AccentColor.MAGENTA, new DebuggerSettings(file).color(), "Magenta should stay available");
		Files.writeString(former, "{\"color\":\"TEAL\"}");
		DebuggerControls.checkEquals(AccentColor.MAGENTA, new DebuggerSettings(file).color(), "The current file should win over a former one");

		Files.delete(file);
		DebuggerControls.checkEquals(AccentColor.TEAL, new DebuggerSettings(file).color(), "A chosen color should be kept");
	}

	private static void takesOverKeysFromTheFormerName() throws IOException {
		Path options = Files.createTempDirectory("former-keys").resolve("options.txt");
		FormerKeys.takeOver(options);
		DebuggerControls.check(!Files.exists(options), "Missing options should stay missing");
		Files.writeString(options, "key_key.jump:key.keyboard.space\nkey_key.redstone-debugger.step:key.keyboard.k\n");
		FormerKeys.takeOver(options);
		String current = "key_key.jump:key.keyboard.space\nkey_key.breakpoints.step:key.keyboard.k\n";
		DebuggerControls.checkEquals(current, Files.readString(options), "Options with the current key names");
		String both = current + "key_key.redstone-debugger.step:key.keyboard.l\n";
		Files.writeString(options, both);
		FormerKeys.takeOver(options);
		DebuggerControls.checkEquals(both, Files.readString(options), "Keys that were already taken over");
	}

	private static void checkDefaults(DebuggerSettings settings) {
		DebuggerControls.checkEquals(AccentColor.RED, settings.color(), "Default color");
		DebuggerControls.checkEquals(PanelCorner.TOP_LEFT, settings.corner(), "Default corner");
		DebuggerControls.checkEquals(HistoryLength.MEDIUM, settings.historyLength(), "Default history length");
		for (Toggle toggle : Toggle.values()) {
			DebuggerControls.check(settings.shows(toggle), toggle + " should be shown by default");
		}
	}
}

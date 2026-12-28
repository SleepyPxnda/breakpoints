package de.cloudypanda.redstonedebugger.gametest;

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
			Path file = Files.createTempDirectory("redstone-debugger").resolve("settings.json");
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

			for (String broken : new String[] {"", "{ broken", "[]", "{\"color\":\"RED\",\"hidden\":[\"UNKNOWN\"]}"}) {
				Files.writeString(file, broken);
				checkDefaults(new DebuggerSettings(file));
			}
		} catch (IOException exception) {
			throw new UncheckedIOException(exception);
		}
	}

	private static void checkDefaults(DebuggerSettings settings) {
		DebuggerControls.checkEquals(AccentColor.MAGENTA, settings.color(), "Default color");
		DebuggerControls.checkEquals(PanelCorner.TOP_LEFT, settings.corner(), "Default corner");
		DebuggerControls.checkEquals(HistoryLength.MEDIUM, settings.historyLength(), "Default history length");
		for (Toggle toggle : Toggle.values()) {
			DebuggerControls.check(settings.shows(toggle), toggle + " should be shown by default");
		}
	}
}

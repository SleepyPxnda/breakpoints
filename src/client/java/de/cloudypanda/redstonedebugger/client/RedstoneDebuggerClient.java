package de.cloudypanda.redstonedebugger.client;

import de.cloudypanda.redstonedebugger.RedstoneDebugger;
import de.cloudypanda.redstonedebugger.client.hud.DebuggerPanel;
import de.cloudypanda.redstonedebugger.client.hud.ScreenFrame;
import de.cloudypanda.redstonedebugger.client.screen.BreakpointListScreen;
import de.cloudypanda.redstonedebugger.client.screen.DebuggerSettingsScreen;
import de.cloudypanda.redstonedebugger.client.screen.HistoryScreen;
import de.cloudypanda.redstonedebugger.client.settings.DebuggerSettings;
import de.cloudypanda.redstonedebugger.client.trace.Trace;
import de.cloudypanda.redstonedebugger.debug.TickDebugger;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class RedstoneDebuggerClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		DebuggerSettings settings = new DebuggerSettings(DebuggerSettings.defaultFile());
		FormerKeys.takeOver(FabricLoader.getInstance().getGameDir().resolve("options.txt"));
		DebuggerKeys keys = DebuggerKeys.register();
		Trace trace = new Trace();
		WorldMarkers markers = new WorldMarkers(settings, trace);

		HudElementRegistry.addFirst(RedstoneDebugger.id("numbers"), new BlockNumbers(settings, trace));
		HudElementRegistry.attachElementAfter(VanillaHudElements.SLEEP, RedstoneDebugger.id("frame"), new ScreenFrame(settings));
		HudElementRegistry.attachElementAfter(VanillaHudElements.CHAT, RedstoneDebugger.id("panel"), new DebuggerPanel(settings, keys, trace));
		LevelExtractionEvents.AFTER_BLOCK_OUTLINE_EXTRACTION.register((context, hit) ->
			markers.show(Minecraft.getInstance().levelRenderer, context.level(), context.camera().position())
		);

		KeyPresses breakpoint = new KeyPresses(keys.breakpoint());
		KeyPresses toggle = new KeyPresses(keys.toggle());
		KeyPresses evaluate = new KeyPresses(keys.evaluate());
		KeyPresses step = new KeyPresses(keys.step());
		KeyPresses pause = new KeyPresses(keys.pause());
		KeyPresses openSettings = new KeyPresses(keys.settings());
		KeyPresses previous = new KeyPresses(keys.previous());
		KeyPresses next = new KeyPresses(keys.next());
		KeyPresses openHistory = new KeyPresses(keys.history());
		KeyPresses openList = new KeyPresses(keys.list());
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			boolean breakpointPressed = breakpoint.pressed();
			boolean toggled = toggle.pressed();
			boolean evaluationToggled = evaluate.pressed();
			boolean stepped = step.clicked();
			boolean paused = pause.pressed();
			int moved = (next.clicked() ? 1 : 0) - (previous.clicked() ? 1 : 0);
			boolean historyOpened = openHistory.pressed();
			boolean listOpened = openList.pressed();
			if (openSettings.pressed() && client.level != null) {
				client.gui.setScreen(new DebuggerSettingsScreen(settings, keys));
			}
			TickDebugger debugger = TickDebugger.current();
			if (debugger == null) {
				trace.clear();
				if (toggled || listOpened) {
					explainSingleplayerOnly(client);
				}
				return;
			}
			TickDebugger.keepHistoryFor(settings.historyLength().ticks());
			trace.update(debugger.snapshot());
			if (moved != 0) {
				trace.move(moved);
			}
			if (historyOpened && !trace.history().isEmpty()) {
				client.gui.setScreen(new HistoryScreen(settings, keys, trace));
			}
			if (listOpened && client.level != null) {
				client.gui.setScreen(new BreakpointListScreen(settings, keys, null));
			}
			if (breakpointPressed && client.level != null) {
				BreakpointTarget.find(client, debugger.snapshot().breakpointsIn(client.level.dimension())).ifPresent(debugger::toggleBreakpoint);
			}
			if (toggled) {
				debugger.toggleActive();
			}
			if (evaluationToggled) {
				debugger.toggleEvaluation();
			}
			if (paused) {
				debugger.togglePaused();
			}
			if (stepped) {
				debugger.step();
			}
		});
	}

	private static void explainSingleplayerOnly(Minecraft client) {
		if (client.level != null) {
			client.gui.hud.setOverlayMessage(Component.translatable("breakpoints.singleplayer_only"), false);
		}
	}
}

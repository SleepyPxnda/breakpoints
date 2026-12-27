package de.cloudypanda.redstonedebugger.client;

import de.cloudypanda.redstonedebugger.RedstoneDebugger;
import de.cloudypanda.redstonedebugger.client.hud.DebuggerPanel;
import de.cloudypanda.redstonedebugger.client.hud.ScreenFrame;
import de.cloudypanda.redstonedebugger.client.screen.DebuggerSettingsScreen;
import de.cloudypanda.redstonedebugger.client.settings.DebuggerSettings;
import de.cloudypanda.redstonedebugger.debug.TickDebugger;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class RedstoneDebuggerClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		DebuggerSettings settings = new DebuggerSettings(DebuggerSettings.defaultFile());
		DebuggerKeys keys = DebuggerKeys.register();
		WorldMarkers markers = new WorldMarkers(settings);

		HudElementRegistry.addFirst(RedstoneDebugger.id("numbers"), new BlockNumbers(settings));
		HudElementRegistry.attachElementAfter(VanillaHudElements.SLEEP, RedstoneDebugger.id("frame"), new ScreenFrame(settings));
		HudElementRegistry.attachElementAfter(VanillaHudElements.CHAT, RedstoneDebugger.id("panel"), new DebuggerPanel(settings, keys));
		LevelExtractionEvents.AFTER_BLOCK_OUTLINE_EXTRACTION.register((context, hit) ->
			markers.show(Minecraft.getInstance().levelRenderer, context.level(), context.camera().position())
		);

		KeyPresses breakpoint = new KeyPresses(keys.breakpoint());
		KeyPresses toggle = new KeyPresses(keys.toggle());
		KeyPresses step = new KeyPresses(keys.step());
		KeyPresses pause = new KeyPresses(keys.pause());
		KeyPresses openSettings = new KeyPresses(keys.settings());
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			boolean breakpointPressed = breakpoint.pressed();
			boolean toggled = toggle.pressed();
			boolean stepped = step.clicked();
			boolean paused = pause.pressed();
			if (openSettings.pressed() && client.level != null) {
				client.gui.setScreen(new DebuggerSettingsScreen(settings, keys));
			}
			TickDebugger debugger = TickDebugger.current();
			if (debugger == null) {
				if (toggled) {
					explainSingleplayerOnly(client);
				}
				return;
			}
			if (breakpointPressed && client.level != null) {
				BreakpointTarget.find(client, debugger.snapshot().breakpointsIn(client.level.dimension())).ifPresent(debugger::toggleBreakpoint);
			}
			if (toggled) {
				debugger.toggleActive();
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
			client.gui.hud.setOverlayMessage(Component.translatable("redstone-debugger.singleplayer_only"), false);
		}
	}
}

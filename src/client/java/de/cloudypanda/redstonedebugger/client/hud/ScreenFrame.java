package de.cloudypanda.redstonedebugger.client.hud;

import de.cloudypanda.redstonedebugger.client.settings.DebuggerSettings;
import de.cloudypanda.redstonedebugger.client.settings.Toggle;
import de.cloudypanda.redstonedebugger.client.ui.Canvas;
import de.cloudypanda.redstonedebugger.client.ui.Palette;
import de.cloudypanda.redstonedebugger.client.ui.Region;
import de.cloudypanda.redstonedebugger.debug.DebugMode;
import de.cloudypanda.redstonedebugger.debug.DebugSnapshot;
import de.cloudypanda.redstonedebugger.debug.TickDebugger;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class ScreenFrame implements HudElement {
	private static final int RUNNING_THICKNESS = 1;
	private static final int PAUSED_THICKNESS = 4;

	private final DebuggerSettings settings;

	public ScreenFrame(DebuggerSettings settings) {
		this.settings = settings;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		TickDebugger debugger = TickDebugger.current();
		if (debugger == null || !this.settings.shows(Toggle.FRAME)) {
			return;
		}
		DebugSnapshot snapshot = debugger.snapshot();
		if (snapshot.active()) {
			Canvas canvas = new Canvas(graphics);
			int thickness = snapshot.paused() ? PAUSED_THICKNESS : RUNNING_THICKNESS;
			int color = snapshot.mode() == DebugMode.EDIT ? Palette.LINE_STRONG : this.settings.color().argb();
			canvas.border(new Region(0, 0, canvas.width(), canvas.height()), thickness, color);
			canvas.draw();
		}
	}
}

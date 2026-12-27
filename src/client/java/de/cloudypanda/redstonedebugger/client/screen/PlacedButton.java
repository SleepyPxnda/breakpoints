package de.cloudypanda.redstonedebugger.client.screen;

import de.cloudypanda.redstonedebugger.client.ui.Canvas;
import de.cloudypanda.redstonedebugger.client.ui.Region;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

abstract class PlacedButton extends Button {
	private Region region = new Region(0, 0, 0, 0);

	PlacedButton(Component message, Runnable action) {
		super(0, 0, 0, 0, message, button -> action.run(), DEFAULT_NARRATION);
	}

	void place(Region region) {
		this.region = region;
		int unit = Canvas.unit();
		int guiScale = Minecraft.getInstance().getWindow().getGuiScale();
		int left = Math.floorDiv(region.x() * unit, guiScale);
		int top = Math.floorDiv(region.y() * unit, guiScale);
		int right = Math.ceilDiv(region.right() * unit, guiScale);
		int bottom = Math.ceilDiv(region.bottom() * unit, guiScale);
		this.setRectangle(right - left, bottom - top, left, top);
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		Canvas canvas = new Canvas(graphics);
		this.draw(canvas, this.region);
		canvas.draw();
	}

	abstract void draw(Canvas canvas, Region region);
}

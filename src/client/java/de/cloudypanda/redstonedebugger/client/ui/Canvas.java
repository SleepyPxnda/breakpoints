package de.cloudypanda.redstonedebugger.client.ui;

import com.mojang.blaze3d.platform.Window;
import de.cloudypanda.redstonedebugger.RedstoneDebugger;
import de.cloudypanda.redstonedebugger.client.ui.ShapeState.Quad;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2f;

public final class Canvas {
	public static final int MOD_ICON_SIZE = 24;
	private static final int GUI_SCALE_PER_UNIT = 3;
	private static final int LARGEST_UNIT = 3;
	private static final int ITEM_SIZE = 16;
	private static final int SHORTEST_THUMB = 16;

	private final GuiGraphicsExtractor graphics;
	private final Font font;
	private final int guiScale;
	private final int unit;
	private final int width;
	private final int height;
	private final List<Quad> quads = new ArrayList<>();
	private final List<Icon> icons = new ArrayList<>();
	private final List<Item> items = new ArrayList<>();
	private final List<Label> labels = new ArrayList<>();

	public Canvas(GuiGraphicsExtractor graphics) {
		Window window = Minecraft.getInstance().getWindow();
		this.graphics = graphics;
		this.font = Minecraft.getInstance().font;
		this.guiScale = window.getGuiScale();
		this.unit = unit();
		this.width = window.getWidth() / this.unit;
		this.height = window.getHeight() / this.unit;
	}

	public static int unit() {
		return Mth.clamp(Minecraft.getInstance().getWindow().getGuiScale() / GUI_SCALE_PER_UNIT, 1, LARGEST_UNIT);
	}

	public int width() {
		return this.width;
	}

	public int height() {
		return this.height;
	}

	public int textWidth(TextStyle style, Component text) {
		return style.width(this.font, text, this.unit);
	}

	public int textWidth(FormattedCharSequence text) {
		return Math.ceilDiv(this.font.width(text), this.unit);
	}

	public FormattedCharSequence fit(TextStyle style, Component text, int width) {
		return style.fit(this.font, text, width, this.unit);
	}

	public List<FormattedCharSequence> wrap(TextStyle style, Component text, int width) {
		return style.wrap(this.font, text, width, this.unit);
	}

	public void fill(Region region, int color) {
		this.pixels(region.x() * this.unit, region.y() * this.unit, region.right() * this.unit, region.bottom() * this.unit, color);
	}

	public void border(Region region, int thickness, int color) {
		this.fill(new Region(region.x(), region.y(), region.width(), thickness), color);
		this.fill(new Region(region.x(), region.bottom() - thickness, region.width(), thickness), color);
		this.fill(new Region(region.x(), region.y() + thickness, thickness, region.height() - 2 * thickness), color);
		this.fill(new Region(region.right() - thickness, region.y() + thickness, thickness, region.height() - 2 * thickness), color);
	}

	public void roundedFill(Region region, int radius, int color) {
		int left = region.x() * this.unit;
		int top = region.y() * this.unit;
		int right = region.right() * this.unit;
		int bottom = region.bottom() * this.unit;
		int corner = radius * this.unit;
		for (int row = 0; row < corner; row++) {
			int solidFrom = corner;
			for (int column = corner - 1; column >= 0; column--) {
				float distance = Mth.length(corner - column - 0.5F, corner - row - 0.5F);
				float coverage = Mth.clamp(corner - distance + 0.5F, 0, 1);
				if (coverage >= 1) {
					solidFrom = column;
				} else if (coverage > 0) {
					int blended = ARGB.multiplyAlpha(color, coverage);
					this.pixels(left + column, top + row, left + column + 1, top + row + 1, blended);
					this.pixels(right - column - 1, top + row, right - column, top + row + 1, blended);
					this.pixels(left + column, bottom - row - 1, left + column + 1, bottom - row, blended);
					this.pixels(right - column - 1, bottom - row - 1, right - column, bottom - row, blended);
				}
			}
			this.pixels(left + solidFrom, top + row, right - solidFrom, top + row + 1, color);
			this.pixels(left + solidFrom, bottom - row - 1, right - solidFrom, bottom - row, color);
		}
		this.pixels(left, top + corner, right, bottom - corner, color);
	}

	public void outlinedFill(Region region, int radius, int fill, int outline) {
		this.roundedFill(region, radius, outline);
		this.roundedFill(region.inset(1), radius - 1, fill);
	}

	public void stroke(float fromX, float fromY, float toX, float toY, float thickness, int color) {
		float startX = fromX * this.unit;
		float startY = fromY * this.unit;
		float deltaX = toX * this.unit - startX;
		float deltaY = toY * this.unit - startY;
		float reach = thickness * this.unit / 2;
		float lengthSquared = deltaX * deltaX + deltaY * deltaY;
		int left = Mth.floor(Math.min(startX, startX + deltaX) - reach);
		int right = Mth.ceil(Math.max(startX, startX + deltaX) + reach);
		int top = Mth.floor(Math.min(startY, startY + deltaY) - reach);
		int bottom = Mth.ceil(Math.max(startY, startY + deltaY) + reach);
		for (int y = top; y < bottom; y++) {
			for (int x = left; x < right; x++) {
				float offsetX = x + 0.5F - startX;
				float offsetY = y + 0.5F - startY;
				float along = Mth.clamp((offsetX * deltaX + offsetY * deltaY) / lengthSquared, 0, 1);
				float distance = Mth.length(offsetX - along * deltaX, offsetY - along * deltaY);
				float coverage = Mth.clamp(reach - distance + 0.5F, 0, 1);
				if (coverage > 0) {
					this.pixels(x, y, x + 1, y + 1, ARGB.multiplyAlpha(color, coverage));
				}
			}
		}
	}

	public void playIcon(int x, int y, int color) {
		int rows = 12 * this.unit;
		for (int row = 0; row < rows; row++) {
			float share = 1 - Math.abs(row + 0.5F - rows / 2F) / (rows / 2F);
			int left = (x + 3) * this.unit;
			this.pixels(left, (y + 1) * this.unit + row, left + Math.round(10 * this.unit * share), (y + 1) * this.unit + row + 1, color);
		}
	}

	public void pauseIcon(int x, int y, int color) {
		this.fill(new Region(x + 2, y + 1, 4, 12), color);
		this.fill(new Region(x + 8, y + 1, 4, 12), color);
	}

	public void modIcon(int x, int y) {
		this.icons.add(new Icon(x * this.unit, y * this.unit));
	}

	public void item(ItemStack stack, Region region) {
		this.items.add(new Item(stack, region));
	}

	public void scrollbar(Region track, int first, int visible, int total) {
		if (total > visible) {
			int height = Math.max(SHORTEST_THUMB, track.height() * visible / total);
			int y = track.y() + (track.height() - height) * first / (total - visible);
			this.roundedFill(new Region(track.x(), y, track.width(), height), track.width() / 2, Palette.LINE_STRONG);
		}
	}

	public void text(TextStyle style, Component text, int x, int y, int color) {
		this.text(style, style.format(text, this.unit), x, y, color);
	}

	public void text(TextStyle style, FormattedCharSequence text, int x, int y, int color) {
		this.labels.add(new Label(text, x * this.unit, y * this.unit + style.glyphOffset(this.unit), color));
	}

	public void draw() {
		float pixel = 1F / this.guiScale;
		if (!this.quads.isEmpty()) {
			Matrix3x2f pose = new Matrix3x2f(this.graphics.pose()).scale(pixel);
			ScreenRectangle bounds = this.bounds().transformMaxBounds(pose);
			this.graphics.guiRenderState.addGuiElement(new ShapeState(pose, List.copyOf(this.quads), bounds, null));
		}
		this.graphics.pose().pushMatrix();
		this.graphics.pose().scale(pixel);
		int iconSize = MOD_ICON_SIZE * this.unit;
		Identifier texture = RedstoneDebugger.id("textures/gui/icon_" + this.unit + "x.png");
		this.icons.forEach(icon ->
			this.graphics.blit(RenderPipelines.GUI_TEXTURED, texture, icon.x(), icon.y(), 0, 0, iconSize, iconSize, iconSize, iconSize)
		);
		this.items.forEach(this::drawItem);
		this.labels.forEach(label -> this.graphics.text(this.font, label.text(), label.x(), label.y(), label.color(), false));
		this.graphics.pose().popMatrix();
	}

	private void drawItem(Item item) {
		this.graphics.pose().pushMatrix();
		this.graphics.pose().translate(item.region().x() * this.unit, item.region().y() * this.unit);
		this.graphics.pose().scale(item.region().width() * this.unit / (float) ITEM_SIZE);
		this.graphics.fakeItem(item.stack(), 0, 0);
		this.graphics.pose().popMatrix();
	}

	private ScreenRectangle bounds() {
		int left = this.quads.stream().mapToInt(Quad::left).min().orElse(0);
		int top = this.quads.stream().mapToInt(Quad::top).min().orElse(0);
		int right = this.quads.stream().mapToInt(Quad::right).max().orElse(0);
		int bottom = this.quads.stream().mapToInt(Quad::bottom).max().orElse(0);
		return new ScreenRectangle(left, top, right - left, bottom - top);
	}

	private void pixels(int left, int top, int right, int bottom, int color) {
		if (right > left && bottom > top) {
			this.quads.add(new Quad(left, top, right, bottom, color));
		}
	}

	private record Icon(int x, int y) {
	}

	private record Item(ItemStack stack, Region region) {
	}

	private record Label(FormattedCharSequence text, int x, int y, int color) {
	}
}

package de.cloudypanda.redstonedebugger.client.hud;

import de.cloudypanda.redstonedebugger.client.ui.Canvas;
import de.cloudypanda.redstonedebugger.client.ui.Palette;
import de.cloudypanda.redstonedebugger.client.ui.Region;
import de.cloudypanda.redstonedebugger.client.ui.TextStyle;
import de.cloudypanda.redstonedebugger.debug.TriggeredBreakpoint;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

final class BreakpointBox {
	private static final int MOST_ENTRIES = 3;
	private static final int PADDING_X = 12;
	private static final int PADDING_Y = 8;
	private static final int GAP = 12;
	private static final int LINE = TextStyle.SMALL.lineHeight();

	private final List<TriggeredBreakpoint> shown;
	private final int hidden;
	private final int height;
	private final ResourceKey<Level> dimension;

	BreakpointBox(List<TriggeredBreakpoint> triggered, ResourceKey<Level> dimension, int availableHeight) {
		this.dimension = dimension;
		int entries = Math.min(MOST_ENTRIES, triggered.size());
		while (entries > 1 && this.heightOf(triggered, entries) > availableHeight) {
			entries--;
		}
		this.shown = triggered.subList(0, entries);
		this.hidden = triggered.size() - entries;
		this.height = this.heightOf(triggered, entries);
	}

	int height() {
		return this.height;
	}

	private int heightOf(List<TriggeredBreakpoint> triggered, int entries) {
		if (entries == 0) {
			return 0;
		}
		int elsewhere = (int) triggered.stream().limit(entries).filter(this::isElsewhere).count();
		int lines = 1 + entries + elsewhere + (triggered.size() > entries ? 1 : 0);
		return lines * LINE + 2 * PADDING_Y;
	}

	void draw(Canvas canvas, int left, int top, int width, int accent) {
		canvas.outlinedFill(new Region(left, top, width, this.height), 8, Palette.SURFACE_OVERLAY, accent);
		int x = left + PADDING_X;
		int right = left + width - PADDING_X;
		int y = top + PADDING_Y;
		canvas.text(TextStyle.SMALL_STRONG, DebuggerPanel.translate("breakpoint.title"), x, y, accent);
		for (TriggeredBreakpoint breakpoint : this.shown) {
			y += LINE;
			Component coordinates = coordinates(breakpoint.position().pos());
			int coordinatesX = right - canvas.textWidth(TextStyle.CODE, coordinates);
			canvas.text(TextStyle.SMALL, canvas.fit(TextStyle.SMALL, breakpoint.state().getBlock().getName(), coordinatesX - GAP - x), x, y, Palette.INK);
			canvas.text(TextStyle.CODE, coordinates, coordinatesX, y - 1, Palette.INK_MUTED);
			if (this.isElsewhere(breakpoint)) {
				y += LINE;
				canvas.text(TextStyle.SMALL, dimensionName(breakpoint.position().dimension()), x, y, Palette.INK_MUTED);
			}
		}
		if (this.hidden > 0) {
			String key = this.hidden == 1 ? "breakpoint.one_more" : "breakpoint.more";
			canvas.text(TextStyle.SMALL, DebuggerPanel.translate(key, this.hidden), x, y + LINE, Palette.INK_MUTED);
		}
	}

	private boolean isElsewhere(TriggeredBreakpoint breakpoint) {
		return breakpoint.position().dimension() != this.dimension;
	}

	private static Component coordinates(BlockPos pos) {
		return Component.literal((pos.getX() + " " + pos.getY() + " " + pos.getZ()).replace('-', '−'));
	}

	private static Component dimensionName(ResourceKey<Level> dimension) {
		Identifier id = dimension.identifier();
		return Component.translatableWithFallback("redstone-debugger.dimension." + id.toLanguageKey(), id.toString());
	}
}

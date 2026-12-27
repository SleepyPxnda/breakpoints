package de.cloudypanda.redstonedebugger.client.hud;

import de.cloudypanda.redstonedebugger.client.ui.Canvas;
import de.cloudypanda.redstonedebugger.client.ui.Palette;
import de.cloudypanda.redstonedebugger.client.ui.Region;
import de.cloudypanda.redstonedebugger.client.ui.TextStyle;
import de.cloudypanda.redstonedebugger.debug.BlockChange;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

final class ChangeOrderList {
	private static final int MOST_ROWS = 8;
	private static final int ENOUGH_ROWS = 4;
	private static final int ROWS_BEFORE_TRIGGER = 2;
	private static final int LINE = TextStyle.SMALL.lineHeight();
	private static final int ROW_HEIGHT = TextStyle.CODE.lineHeight();
	private static final int ROW_GAP = 4;
	private static final int GAP = 8;
	private static final int NUMBER_PADDING = 4;
	private static final int NARROWEST_NUMBER = 24;
	private static final int WIDEST_CHANGE = 140;

	private final List<BlockChange> order;
	private final Set<BlockPos> triggered;
	private final int rows;
	private final int first;

	ChangeOrderList(List<BlockChange> order, Set<BlockPos> triggered, int availableHeight) {
		this.order = order;
		this.triggered = triggered;
		int rows = Math.min(MOST_ROWS, order.size());
		while (rows > 0 && heightOf(rows, this.firstOf(rows)) > availableHeight) {
			rows--;
		}
		this.rows = rows;
		this.first = this.firstOf(rows);
	}

	boolean isCramped() {
		return this.rows < Math.min(ENOUGH_ROWS, this.order.size());
	}

	int height() {
		return this.rows == 0 ? 0 : this.heightOf(this.rows, this.first);
	}

	void draw(Canvas canvas, int x, int top, int width, int accent) {
		int y = top;
		canvas.text(TextStyle.SMALL_STRONG, DebuggerPanel.translate("order.title"), x, y, Palette.INK);
		y += LINE + ROW_GAP;
		if (this.first > 0) {
			canvas.text(TextStyle.SMALL, DebuggerPanel.translate("order.before", this.first), x, y, Palette.INK_MUTED);
			y += LINE + ROW_GAP;
		}
		for (int index = this.first; index < this.first + this.rows; index++) {
			this.drawRow(canvas, index, x, y, width, accent);
			y += ROW_HEIGHT + ROW_GAP;
		}
		int after = this.order.size() - this.first - this.rows;
		if (after > 0) {
			canvas.text(TextStyle.SMALL, DebuggerPanel.translate("order.after", after), x, y, Palette.INK_MUTED);
		}
	}

	private void drawRow(Canvas canvas, int index, int x, int y, int width, int accent) {
		BlockChange change = this.order.get(index);
		boolean highlighted = this.triggered.contains(change.pos());
		Component number = Component.literal(String.valueOf(index + 1));
		int numberTextWidth = canvas.textWidth(TextStyle.CODE, number);
		int numberWidth = Math.max(NARROWEST_NUMBER, numberTextWidth + 2 * NUMBER_PADDING);
		canvas.roundedFill(new Region(x, y, numberWidth, ROW_HEIGHT), 4, highlighted ? accent : Palette.SURFACE_OVERLAY);
		canvas.text(TextStyle.CODE, number, x + (numberWidth - numberTextWidth) / 2, y, highlighted ? Palette.ON_ACCENT : Palette.INK);

		FormattedCharSequence description = canvas.fit(TextStyle.CODE, ChangeText.describe(change), WIDEST_CHANGE);
		int descriptionX = x + width - canvas.textWidth(description);
		canvas.text(TextStyle.CODE, description, descriptionX, y, Palette.INK_MUTED);

		TextStyle nameStyle = highlighted ? TextStyle.SMALL_STRONG : TextStyle.SMALL;
		int nameX = x + numberWidth + GAP;
		FormattedCharSequence name = canvas.fit(nameStyle, change.before().getBlock().getName(), descriptionX - GAP - nameX);
		canvas.text(nameStyle, name, nameX, y + (ROW_HEIGHT - LINE) / 2, Palette.INK);
	}

	private int firstOf(int rows) {
		for (int index = 0; index < this.order.size(); index++) {
			if (this.triggered.contains(this.order.get(index).pos())) {
				int before = Math.min(ROWS_BEFORE_TRIGGER, Math.max(0, rows - 1));
				return Mth.clamp(index - before, 0, this.order.size() - rows);
			}
		}
		return 0;
	}

	private int heightOf(int rows, int first) {
		int height = LINE + rows * (ROW_HEIGHT + ROW_GAP);
		if (first > 0) {
			height += LINE + ROW_GAP;
		}
		if (first + rows < this.order.size()) {
			height += LINE + ROW_GAP;
		}
		return height;
	}
}

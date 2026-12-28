package de.cloudypanda.redstonedebugger.client.hud;

import de.cloudypanda.redstonedebugger.client.trace.StepKind;
import de.cloudypanda.redstonedebugger.client.trace.Story;
import de.cloudypanda.redstonedebugger.client.trace.StoryStep;
import de.cloudypanda.redstonedebugger.client.ui.Canvas;
import de.cloudypanda.redstonedebugger.client.ui.Palette;
import de.cloudypanda.redstonedebugger.client.ui.Region;
import de.cloudypanda.redstonedebugger.client.ui.TextStyle;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

final class StoryList {
	private static final int MOST_ROWS = 6;
	private static final int ENOUGH_ROWS = 3;
	private static final int LINE = TextStyle.SMALL.lineHeight();
	private static final int NUMBER_HEIGHT = TextStyle.CODE.lineHeight();
	private static final int ROW_PADDING = 4;
	private static final int ROW_HEIGHT = NUMBER_HEIGHT + LINE + 2 * ROW_PADDING;
	private static final int REACH = 8;
	private static final int GAP = 8;
	private static final int NARROWEST_NUMBER = 24;
	private static final int NUMBER_PADDING = 4;
	private static final int WIDEST_ACTION = 120;

	private final Story story;
	private final int selected;
	private final int rows;
	private final int first;

	StoryList(Story story, int selected, int availableHeight) {
		this.story = story;
		this.selected = selected;
		int rows = Math.min(MOST_ROWS, story.steps().size());
		while (rows > 0 && this.heightOf(rows, this.firstOf(rows)) > availableHeight) {
			rows--;
		}
		this.rows = rows;
		this.first = this.firstOf(rows);
	}

	boolean isCramped() {
		return this.rows < Math.min(ENOUGH_ROWS, this.story.steps().size());
	}

	int height() {
		return this.rows == 0 ? 0 : this.heightOf(this.rows, this.first);
	}

	void draw(Canvas canvas, int x, int top, int width) {
		int y = top;
		canvas.text(TextStyle.SMALL_STRONG, DebuggerPanel.translate("story.title"), x, y, Palette.INK);
		Component position = Component.literal(this.selected + 1 + " / " + this.story.steps().size());
		canvas.text(TextStyle.CODE, position, x + width - canvas.textWidth(TextStyle.CODE, position), y - 1, Palette.INK_MUTED);
		y += LINE + ROW_PADDING;
		if (this.first > 0) {
			canvas.text(TextStyle.SMALL, DebuggerPanel.translate("story.earlier", this.first), x, y, Palette.INK_MUTED);
			y += LINE;
		}
		for (int index = this.first; index < this.first + this.rows; index++) {
			this.drawRow(canvas, index, x, y, width);
			y += ROW_HEIGHT;
		}
		int later = this.story.steps().size() - this.first - this.rows;
		if (later > 0) {
			canvas.text(TextStyle.SMALL, DebuggerPanel.translate("story.later", later), x, y, Palette.INK_MUTED);
		}
	}

	private void drawRow(Canvas canvas, int index, int x, int top, int width) {
		StoryStep step = this.story.steps().get(index);
		boolean highlighted = index == this.selected;
		if (highlighted) {
			canvas.roundedFill(new Region(x - REACH, top, width + 2 * REACH, ROW_HEIGHT), 8, Palette.SURFACE_OVERLAY);
		}
		int y = top + ROW_PADDING;
		Component number = Component.literal(String.valueOf(step.number()));
		int numberTextWidth = canvas.textWidth(TextStyle.CODE, number);
		int numberWidth = Math.max(NARROWEST_NUMBER, numberTextWidth + 2 * NUMBER_PADDING);
		canvas.roundedFill(new Region(x, y, numberWidth, NUMBER_HEIGHT), 4, step.kind().argb());
		canvas.text(TextStyle.CODE, number, x + (numberWidth - numberTextWidth) / 2, y, Palette.ON_ACCENT);

		int right = x + width;
		int textX = x + numberWidth + GAP;
		FormattedCharSequence action = canvas.fit(TextStyle.SMALL, step.action(), WIDEST_ACTION);
		int actionX = right - canvas.textWidth(action);
		canvas.text(TextStyle.SMALL, action, actionX, y + 1, Palette.INK);
		TextStyle nameStyle = highlighted ? TextStyle.SMALL_STRONG : TextStyle.SMALL;
		canvas.text(nameStyle, canvas.fit(nameStyle, step.name(), actionX - GAP - textX), textX, y + 1, Palette.INK);

		y += NUMBER_HEIGHT;
		Component time = Component.literal("+" + this.story.ticksUntil(step.first()));
		int timeX = right - canvas.textWidth(TextStyle.CODE, time);
		canvas.text(TextStyle.CODE, time, timeX, y - 1, step.kind() == StepKind.DELAY ? Palette.DELAY : Palette.INK_MUTED);
		canvas.text(TextStyle.SMALL, canvas.fit(TextStyle.SMALL, step.reason(), timeX - GAP - textX), textX, y, Palette.INK_MUTED);
	}

	private int firstOf(int rows) {
		return Mth.clamp(this.selected - rows / 2, 0, this.story.steps().size() - rows);
	}

	private int heightOf(int rows, int first) {
		int height = LINE + ROW_PADDING + rows * ROW_HEIGHT;
		if (first > 0) {
			height += LINE;
		}
		if (first + rows < this.story.steps().size()) {
			height += LINE;
		}
		return height;
	}
}

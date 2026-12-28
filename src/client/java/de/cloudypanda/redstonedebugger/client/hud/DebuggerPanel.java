package de.cloudypanda.redstonedebugger.client.hud;

import de.cloudypanda.redstonedebugger.RedstoneDebugger;
import de.cloudypanda.redstonedebugger.client.DebuggerKeys;
import de.cloudypanda.redstonedebugger.client.settings.DebuggerSettings;
import de.cloudypanda.redstonedebugger.client.settings.PanelCorner;
import de.cloudypanda.redstonedebugger.client.settings.Toggle;
import de.cloudypanda.redstonedebugger.client.trace.Story;
import de.cloudypanda.redstonedebugger.client.trace.Trace;
import de.cloudypanda.redstonedebugger.client.ui.Canvas;
import de.cloudypanda.redstonedebugger.client.ui.Palette;
import de.cloudypanda.redstonedebugger.client.ui.Region;
import de.cloudypanda.redstonedebugger.client.ui.TextStyle;
import de.cloudypanda.redstonedebugger.debug.DebugMode;
import de.cloudypanda.redstonedebugger.debug.DebugSnapshot;
import de.cloudypanda.redstonedebugger.debug.TickDebugger;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.Level;

public final class DebuggerPanel implements HudElement {
	public static final int MARGIN = 20;
	public static final int WIDTH = 300;
	private static final int PADDING = 16;
	private static final int GAP = 12;
	private static final int CONTENT_WIDTH = WIDTH - 2 * PADDING;
	private static final int BANNER_HEIGHT = 40;
	private static final int ROW_GAP = 6;
	private static final int ICON_GAP = 8;
	private static final int KEY_PADDING = 6;
	private static final int KEY_HEIGHT = 22;
	private static final int KEY_LINE_GAP = 8;
	private static final int WARNING_PADDING_X = 12;
	private static final int WARNING_PADDING_Y = 8;

	private final DebuggerSettings settings;
	private final DebuggerKeys keys;
	private final Trace trace;

	public DebuggerPanel(DebuggerSettings settings, DebuggerKeys keys, Trace trace) {
		this.settings = settings;
		this.keys = keys;
		this.trace = trace;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		TickDebugger debugger = TickDebugger.current();
		if (debugger == null) {
			return;
		}
		DebugSnapshot snapshot = debugger.snapshot();
		if (snapshot.active()) {
			Canvas canvas = new Canvas(graphics);
			this.draw(canvas, snapshot);
			canvas.draw();
		}
	}

	private void draw(Canvas canvas, DebugSnapshot snapshot) {
		int accent = this.settings.color().argb();
		List<Row> rows = this.rows(snapshot);
		List<FormattedCharSequence> warning = snapshot.intervened()
			? canvas.wrap(TextStyle.SMALL, translate("intervention.text"), CONTENT_WIDTH - 2 * WARNING_PADDING_X)
			: List.of();
		List<PlacedHint> hints = this.placeHints(canvas, this.hints(snapshot));

		ResourceKey<Level> dimension = currentDimension();
		int rowsHeight = rows.isEmpty() ? 0 : rows.size() * (TextStyle.SMALL.lineHeight() + ROW_GAP) - ROW_GAP;
		int warningHeight = warning.isEmpty() ? 0 : (warning.size() + 1) * TextStyle.SMALL.lineHeight() + 2 * WARNING_PADDING_Y;
		int hintsHeight = heightOf(hints);
		int height = 2 * PADDING + TextStyle.WORDMARK.lineHeight() + GAP + BANNER_HEIGHT
			+ withGap(rowsHeight) + withGap(warningHeight) + withGap(hintsHeight);
		int availableHeight = canvas.height() - 2 * MARGIN;
		BreakpointBox breakpoints = new BreakpointBox(snapshot.triggered(), dimension, availableHeight - height - GAP);
		height += withGap(breakpoints.height());
		int storySpace = availableHeight - height - 2 * GAP - 1;
		StoryList story = this.storyList(storySpace);
		if (story.isCramped()) {
			story = this.storyList(storySpace + withGap(hintsHeight));
			height -= withGap(hintsHeight);
			hints = List.of();
		}
		int storyHeight = story.height() == 0 ? 0 : 1 + GAP + story.height();
		height += withGap(storyHeight);

		PanelCorner corner = this.settings.corner();
		int left = corner.left() ? MARGIN : canvas.width() - MARGIN - WIDTH;
		int top = corner.top() ? MARGIN : canvas.height() - MARGIN - height;
		int x = left + PADDING;
		int y = top + PADDING;
		canvas.outlinedFill(new Region(left, top, WIDTH, height), 12, Palette.SURFACE_RAISED, Palette.LINE);

		canvas.modIcon(x, y + (TextStyle.WORDMARK.lineHeight() - Canvas.MOD_ICON_SIZE) / 2);
		canvas.text(TextStyle.WORDMARK, Component.literal(RedstoneDebugger.MOD_ID), x + Canvas.MOD_ICON_SIZE + ICON_GAP, y, accent);
		y += TextStyle.WORDMARK.lineHeight() + GAP;

		drawBanner(canvas, snapshot, x, y, accent);
		y += BANNER_HEIGHT;

		if (breakpoints.height() > 0) {
			breakpoints.draw(canvas, x, y + GAP, CONTENT_WIDTH, accent);
			y += withGap(breakpoints.height());
		}
		if (!rows.isEmpty()) {
			drawRows(canvas, rows, x, y + GAP);
			y += withGap(rowsHeight);
		}
		if (!warning.isEmpty()) {
			drawWarning(canvas, warning, new Region(x, y + GAP, CONTENT_WIDTH, warningHeight));
			y += withGap(warningHeight);
		}
		if (storyHeight > 0) {
			canvas.fill(new Region(x, y + GAP, CONTENT_WIDTH, 1), Palette.LINE);
			story.draw(canvas, x, y + GAP + 1 + GAP, CONTENT_WIDTH);
			y += withGap(storyHeight);
		}
		if (!hints.isEmpty()) {
			canvas.fill(new Region(x, y + GAP, CONTENT_WIDTH, 1), Palette.LINE);
			drawHints(canvas, hints, x, y + GAP + 1 + GAP);
		}
	}

	private StoryList storyList(int availableHeight) {
		Story shown = this.settings.shows(Toggle.STORY) ? this.trace.story() : Story.NONE;
		return new StoryList(shown, this.trace.selected(), availableHeight);
	}

	private static void drawBanner(Canvas canvas, DebugSnapshot snapshot, int x, int y, int accent) {
		int textY = y + (BANNER_HEIGHT - TextStyle.HEADING.lineHeight()) / 2;
		int iconY = y + (BANNER_HEIGHT - 14) / 2;
		if (snapshot.mode() == DebugMode.EDIT) {
			canvas.roundedFill(new Region(x + 2, iconY + 2, 10, 10), 2, accent);
			canvas.text(TextStyle.HEADING, translate("edit"), x + 22, textY, accent);
			return;
		}
		Component mode = translate("evaluate");
		int modeX = x + CONTENT_WIDTH - canvas.textWidth(TextStyle.SMALL, mode);
		int modeY = y + (BANNER_HEIGHT - TextStyle.SMALL.lineHeight()) / 2;
		if (snapshot.paused()) {
			canvas.roundedFill(new Region(x, y, CONTENT_WIDTH, BANNER_HEIGHT), 8, accent);
			canvas.pauseIcon(x + 12, iconY, Palette.ON_ACCENT);
			canvas.text(TextStyle.HEADING, translate("paused"), x + 34, textY, Palette.ON_ACCENT);
			canvas.text(TextStyle.SMALL, mode, modeX - 12, modeY, Palette.ON_ACCENT);
		} else {
			canvas.playIcon(x, iconY, accent);
			canvas.text(TextStyle.HEADING, translate("running"), x + 22, textY, accent);
			canvas.text(TextStyle.SMALL, mode, modeX, modeY, Palette.INK_MUTED);
		}
	}

	private static void drawRows(Canvas canvas, List<Row> rows, int x, int y) {
		int rowY = y;
		for (Row row : rows) {
			canvas.text(TextStyle.SMALL, row.label(), x, rowY, Palette.INK_MUTED);
			int valueX = x + CONTENT_WIDTH - canvas.textWidth(TextStyle.CODE, row.value());
			canvas.text(TextStyle.CODE, row.value(), valueX, rowY - 1, Palette.INK);
			rowY += TextStyle.SMALL.lineHeight() + ROW_GAP;
		}
	}

	private static void drawWarning(Canvas canvas, List<FormattedCharSequence> lines, Region region) {
		canvas.outlinedFill(region, 8, Palette.WARNING_SUBTLE, Palette.WARNING);
		int x = region.x() + WARNING_PADDING_X;
		int y = region.y() + WARNING_PADDING_Y;
		canvas.text(TextStyle.SMALL_STRONG, translate("intervention.title"), x, y, Palette.WARNING);
		for (FormattedCharSequence line : lines) {
			y += TextStyle.SMALL.lineHeight();
			canvas.text(TextStyle.SMALL, line, x, y, Palette.INK);
		}
	}

	private static void drawHints(Canvas canvas, List<PlacedHint> hints, int x, int y) {
		for (PlacedHint hint : hints) {
			int hintX = x + hint.x();
			int hintY = y + hint.y();
			canvas.outlinedFill(new Region(hintX, hintY, hint.keyWidth(), KEY_HEIGHT), 4, Palette.SURFACE_OVERLAY, Palette.LINE);
			canvas.text(TextStyle.CODE, hint.hint().key(), hintX + KEY_PADDING, hintY + 1, Palette.INK);
			canvas.text(TextStyle.SMALL, hint.hint().label(), hintX + hint.keyWidth() + KEY_PADDING, hintY + 2, Palette.INK_MUTED);
		}
	}

	private List<Row> rows(DebugSnapshot snapshot) {
		List<Row> rows = new ArrayList<>();
		this.addRow(rows, Toggle.TICK, snapshot.tick());
		if (snapshot.paused()) {
			if (snapshot.steps() > 0) {
				this.addRow(rows, Toggle.STEPS, snapshot.steps());
			}
			this.addRow(rows, Toggle.CHANGED_BLOCKS, snapshot.changesIn(currentDimension()).positions().size());
		}
		if (!snapshot.breakpoints().isEmpty()) {
			Component count = number(snapshot.breakpoints().size());
			int disabled = snapshot.disabledBreakpoints();
			rows.add(new Row(translate("breakpoints"), disabled == 0 ? count : translate("breakpoints.some_off", count, number(disabled))));
		}
		return rows;
	}

	private void addRow(List<Row> rows, Toggle toggle, long value) {
		if (this.settings.shows(toggle)) {
			rows.add(new Row(toggle.label(), number(value)));
		}
	}

	private static Component number(long value) {
		return Component.literal(NumberFormat.getIntegerInstance(Locale.ENGLISH).format(value));
	}

	private static ResourceKey<Level> currentDimension() {
		var level = Minecraft.getInstance().level;
		return level == null ? Level.OVERWORLD : level.dimension();
	}

	private List<Hint> hints(DebugSnapshot snapshot) {
		if (!this.settings.shows(Toggle.KEYS)) {
			return List.of();
		}
		List<Hint> hints = new ArrayList<>();
		if (snapshot.paused()) {
			addHint(hints, this.keys.step(), "hint.step");
			addHint(hints, this.keys.pause(), "hint.resume");
			if (!this.trace.history().isEmpty()) {
				if (!this.keys.previous().isUnbound() && !this.keys.next().isUnbound()) {
					Component both = Component.empty().append(keyName(this.keys.previous())).append(" ").append(keyName(this.keys.next()));
					hints.add(new Hint(both, translate("hint.steps")));
				}
				addHint(hints, this.keys.history(), "hint.history");
			}
		} else if (snapshot.mode() == DebugMode.EVALUATE) {
			addHint(hints, this.keys.pause(), "hint.pause");
		}
		addHint(hints, this.keys.breakpoint(), "hint.breakpoint");
		addHint(hints, this.keys.evaluate(), snapshot.mode() == DebugMode.EDIT ? "hint.start" : "hint.stop");
		addHint(hints, this.keys.toggle(), "hint.close");
		return hints;
	}

	private static void addHint(List<Hint> hints, KeyMapping key, String label) {
		if (!key.isUnbound()) {
			hints.add(new Hint(keyName(key), translate(label)));
		}
	}

	private static Component keyName(KeyMapping key) {
		return switch (key.saveString()) {
			case "key.keyboard.left" -> Component.literal("←");
			case "key.keyboard.right" -> Component.literal("→");
			default -> key.getTranslatedKeyMessage();
		};
	}

	private List<PlacedHint> placeHints(Canvas canvas, List<Hint> hints) {
		List<PlacedHint> placed = new ArrayList<>();
		int x = 0;
		int y = 0;
		for (Hint hint : hints) {
			int keyWidth = canvas.textWidth(TextStyle.CODE, hint.key()) + 2 * KEY_PADDING + 2;
			int width = keyWidth + KEY_PADDING + canvas.textWidth(TextStyle.SMALL, hint.label());
			if (x > 0 && x + width > CONTENT_WIDTH) {
				x = 0;
				y += KEY_HEIGHT + KEY_LINE_GAP;
			}
			placed.add(new PlacedHint(hint, x, y, keyWidth));
			x += width + GAP;
		}
		return placed;
	}

	private static int heightOf(List<PlacedHint> hints) {
		return hints.isEmpty() ? 0 : 1 + GAP + hints.getLast().y() + KEY_HEIGHT;
	}

	private static int withGap(int height) {
		return height == 0 ? 0 : height + GAP;
	}

	static MutableComponent translate(String key, Object... arguments) {
		return Component.translatable("breakpoints.panel." + key, arguments);
	}

	private record Row(Component label, Component value) {
	}

	private record Hint(Component key, Component label) {
	}

	private record PlacedHint(Hint hint, int x, int y, int keyWidth) {
	}
}

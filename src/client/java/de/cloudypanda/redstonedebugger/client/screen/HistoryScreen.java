package de.cloudypanda.redstonedebugger.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import de.cloudypanda.redstonedebugger.client.ClosingKey;
import de.cloudypanda.redstonedebugger.client.DebuggerKeys;
import de.cloudypanda.redstonedebugger.client.hud.DebuggerPanel;
import de.cloudypanda.redstonedebugger.client.settings.DebuggerSettings;
import de.cloudypanda.redstonedebugger.client.trace.ChangeText;
import de.cloudypanda.redstonedebugger.client.trace.StepKind;
import de.cloudypanda.redstonedebugger.client.trace.StoryText;
import de.cloudypanda.redstonedebugger.client.trace.Trace;
import de.cloudypanda.redstonedebugger.client.ui.Canvas;
import de.cloudypanda.redstonedebugger.client.ui.Palette;
import de.cloudypanda.redstonedebugger.client.ui.Region;
import de.cloudypanda.redstonedebugger.client.ui.TextStyle;
import de.cloudypanda.redstonedebugger.debug.BlockChange;
import de.cloudypanda.redstonedebugger.debug.Cause;
import de.cloudypanda.redstonedebugger.debug.History;
import java.text.NumberFormat;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;

public final class HistoryScreen extends Screen {
	private static final int WIDEST = 960;
	private static final int NARROWEST_BESIDE_PANEL = 560;
	private static final int EDGE = 16;
	private static final int PADDING = 16;
	private static final int GAP = 12;
	private static final int BUTTON_HEIGHT = 36;
	private static final int TIMELINE_HEIGHT = 48;
	private static final int WIDEST_BAR = 12;
	private static final int ROW_HEIGHT = 24;
	private static final int ROW_PADDING = 8;
	private static final int LEGEND_GAP = 6;
	private static final int SWATCH = 12;
	private static final int SWATCH_GAP = 6;
	private static final int SCROLLED_ROWS = 3;
	private static final int SCROLLBAR_WIDTH = 4;
	private static final float SELECTED_TINT = 0.18F;
	private static final double[] COLUMNS = {0, 0.11, 0.34, 0.56, 0.84};

	private final DebuggerSettings settings;
	private final Trace trace;
	private final ClosingKey closingKey;
	private final OptionButton onlyStory;
	private final ActionButton back;
	private final ActionButton done;
	private History history = History.EMPTY;
	private List<BlockChange> rows = List.of();
	private Set<Long> storyChanges = Set.of();
	private final TreeMap<Long, Integer> changesPerTick = new TreeMap<>();
	private Region dialog = new Region(0, 0, 0, 0);
	private boolean storyOnly = true;
	private long current = Cause.NO_PARENT;
	private int firstRow;

	public HistoryScreen(DebuggerSettings settings, DebuggerKeys keys, Trace trace) {
		super(translate("title"));
		this.settings = settings;
		this.trace = trace;
		this.closingKey = new ClosingKey(keys.history());
		if (trace.story().isEmpty()) {
			this.storyOnly = false;
		} else {
			this.current = trace.story().steps().get(trace.selected()).first().id();
		}
		this.onlyStory = new OptionButton(
			settings,
			OptionButton.Kind.CHECKBOX,
			translate("only_story"),
			OptionalInt.empty(),
			() -> this.storyOnly,
			() -> {
				this.storyOnly = !this.storyOnly;
				this.refresh();
			}
		);
		this.back = new ActionButton(settings, ActionButton.Kind.GHOST, translate("back"), this::returnToStart);
		this.done = new ActionButton(settings, ActionButton.Kind.PRIMARY, translate("done"), this::onClose);
	}

	@Override
	protected void init() {
		this.addRenderableWidget(this.onlyStory);
		this.addRenderableWidget(this.back);
		this.addRenderableWidget(this.done);
		this.arrange();
		this.refresh();
	}

	@Override
	protected void repositionElements() {
		this.arrange();
		this.showCurrent();
	}

	@Override
	public void tick() {
		if (!this.trace.isPaused()) {
			this.onClose();
		} else if (this.history != this.trace.history()) {
			this.refresh();
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		this.minecraft.gui.hud.extractDeferredSubtitles();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		Canvas canvas = new Canvas(graphics);
		canvas.outlinedFill(this.dialog, 12, Palette.SURFACE_OVERLAY, Palette.LINE);
		int left = this.dialog.x() + PADDING;
		int right = this.dialog.right() - PADDING;
		canvas.text(TextStyle.TITLE, this.title, left, this.dialog.y() + PADDING, Palette.INK);
		Component summary = translate("summary", number(this.changesPerTick.size()), number(this.history.changes().size()));
		canvas.text(TextStyle.SMALL, summary, right - canvas.textWidth(TextStyle.SMALL, summary), this.dialog.y() + PADDING + 8, Palette.INK_MUTED);
		this.drawTimeline(canvas);
		this.drawLegend(canvas);
		this.drawHeader(canvas);
		this.drawRows(canvas);
		canvas.fill(new Region(left, this.buttonsY() - GAP, right - left, 1), Palette.LINE);
		canvas.draw();
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}
		double scale = this.minecraft.getWindow().getGuiScale() / (double) Canvas.unit();
		double x = event.x() * scale;
		double y = event.y() * scale;
		Region timeline = this.timeline();
		if (contains(timeline, x, y) && !this.changesPerTick.isEmpty()) {
			long tick = this.changesPerTick.firstKey() + (long) ((x - timeline.x()) * this.tickSpan() / timeline.width());
			this.selectNearest(tick);
			return true;
		}
		Region list = this.list();
		int row = this.firstRow + (int) ((y - list.y()) / ROW_HEIGHT);
		if (contains(list, x, y) && row < this.rows.size()) {
			this.select(this.rows.get(row));
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		this.scrollTo(this.firstRow - (int) Math.round(scrollY * SCROLLED_ROWS));
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (this.closingKey.pressed(event)) {
			return true;
		}
		switch (event.key()) {
			case InputConstants.KEY_UP, InputConstants.KEY_LEFT -> this.moveBy(-1);
			case InputConstants.KEY_DOWN, InputConstants.KEY_RIGHT -> this.moveBy(1);
			case InputConstants.KEY_PAGEUP -> this.moveBy(-this.visibleRows());
			case InputConstants.KEY_PAGEDOWN -> this.moveBy(this.visibleRows());
			case InputConstants.KEY_HOME -> this.moveBy(-this.rows.size());
			case InputConstants.KEY_END -> this.moveBy(this.rows.size());
			default -> {
				return super.keyPressed(event);
			}
		}
		return true;
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		if (this.closingKey.released(event)) {
			this.onClose();
			return true;
		}
		return super.keyReleased(event);
	}

	private void drawTimeline(Canvas canvas) {
		Region region = this.timeline();
		canvas.roundedFill(region, 8, Palette.SURFACE_RAISED);
		if (this.changesPerTick.isEmpty()) {
			return;
		}
		Map<Long, EnumSet<StepKind>> storyTicks = new TreeMap<>();
		this.trace.story().changes().forEach(change ->
			storyTicks.computeIfAbsent(change.tick(), tick -> EnumSet.noneOf(StepKind.class)).add(StepKind.of(change))
		);
		int most = this.changesPerTick.values().stream().mapToInt(Integer::intValue).max().orElse(1);
		int bar = Mth.clamp((int) (region.width() / this.tickSpan()) - 1, 1, WIDEST_BAR);
		this.changesPerTick.forEach((tick, count) -> {
			if (!storyTicks.containsKey(tick)) {
				canvas.fill(this.bar(region, tick, count, most, bar), Palette.LINE_STRONG);
			}
		});
		storyTicks.keySet().retainAll(this.changesPerTick.keySet());
		storyTicks.forEach((tick, kinds) -> drawKinds(canvas, this.bar(region, tick, this.changesPerTick.get(tick), most, bar), kinds));
		this.history.find(this.current).ifPresent(change -> {
			Region marked = this.bar(region, change.tick(), 1, 1, bar);
			canvas.fill(new Region(marked.x() - 1, region.bottom() - 2, marked.width() + 2, 2), Palette.INK);
		});
	}

	private static void drawKinds(Canvas canvas, Region bar, Set<StepKind> kinds) {
		int index = 0;
		for (StepKind kind : kinds) {
			int bottom = bar.bottom() - bar.height() * index / kinds.size();
			index++;
			int top = bar.bottom() - bar.height() * index / kinds.size();
			canvas.fill(new Region(bar.x(), top, bar.width(), bottom - top), kind.argb());
		}
	}

	private void drawLegend(Canvas canvas) {
		int x = this.timeline().x();
		int y = this.timeline().bottom() + LEGEND_GAP;
		for (StepKind kind : StepKind.values()) {
			canvas.roundedFill(new Region(x, y + (TextStyle.SMALL.lineHeight() - SWATCH) / 2, SWATCH, SWATCH), 3, kind.argb());
			x += SWATCH + SWATCH_GAP;
			canvas.text(TextStyle.SMALL, kind.label(), x, y, Palette.INK_MUTED);
			x += canvas.textWidth(TextStyle.SMALL, kind.label()) + PADDING;
		}
	}

	private Region bar(Region region, long tick, int count, int most, int width) {
		int space = region.height() - 2 * ROW_PADDING;
		int height = Math.max(3, (int) Math.round(space * Math.sqrt(count / (double) most)));
		int x = region.x() + (int) ((tick - this.changesPerTick.firstKey()) * region.width() / this.tickSpan());
		return new Region(Math.min(x, region.right() - width), region.bottom() - ROW_PADDING - height, width, height);
	}

	private void drawHeader(Canvas canvas) {
		String[] names = {"tick", "block", "change", "cause", "position"};
		int y = this.list().y() - TextStyle.SMALL.lineHeight() - 4;
		for (int column = 0; column < names.length; column++) {
			canvas.text(TextStyle.SMALL, translate("column." + names[column]), this.columnX(column), y, Palette.INK_MUTED);
		}
	}

	private void drawRows(Canvas canvas) {
		Region list = this.list();
		int accent = this.settings.color().argb();
		int last = Math.min(this.rows.size(), this.firstRow + this.visibleRows());
		for (int index = this.firstRow; index < last; index++) {
			BlockChange change = this.rows.get(index);
			int y = list.y() + (index - this.firstRow) * ROW_HEIGHT;
			boolean partOfStory = this.storyChanges.contains(change.id());
			int ink = partOfStory ? StepKind.of(change).argb() : Palette.INK;
			if (change.id() == this.current) {
				int tint = partOfStory ? ink : accent;
				canvas.roundedFill(new Region(list.x(), y, list.width(), ROW_HEIGHT), 4, ARGB.multiplyAlpha(tint, SELECTED_TINT));
			}
			boolean newTick = index == this.firstRow || !isSameMoment(this.rows.get(index - 1), change);
			if (newTick) {
				if (index > this.firstRow) {
					canvas.fill(new Region(list.x(), y, list.width(), 1), Palette.LINE);
				}
				this.cell(canvas, TextStyle.CODE, tickLabel(change), 0, y, Palette.INK_MUTED);
			}
			this.cell(canvas, TextStyle.SMALL, StoryText.name(change), 1, y, ink);
			this.cell(canvas, TextStyle.CODE, ChangeText.describe(change), 2, y, Palette.INK);
			this.cell(canvas, TextStyle.SMALL, StoryText.reason(change, this.history), 3, y, Palette.INK_MUTED);
			this.cell(canvas, TextStyle.CODE, coordinates(change.pos()), 4, y, Palette.INK_MUTED);
		}
		int visible = this.visibleRows();
		if (this.rows.size() > visible) {
			int track = visible * ROW_HEIGHT;
			int height = Math.max(16, track * visible / this.rows.size());
			int y = list.y() + (track - height) * this.firstRow / (this.rows.size() - visible);
			canvas.roundedFill(new Region(list.right() + 4, y, SCROLLBAR_WIDTH, height), 2, Palette.LINE_STRONG);
		}
	}

	private void cell(Canvas canvas, TextStyle style, Component text, int column, int y, int color) {
		int x = this.columnX(column);
		int end = column + 1 < COLUMNS.length ? this.columnX(column + 1) : this.list().right();
		canvas.text(style, canvas.fit(style, text, end - x - ROW_PADDING), x, y + (ROW_HEIGHT - style.lineHeight()) / 2, color);
	}

	private int columnX(int column) {
		return this.list().x() + ROW_PADDING + (int) (this.list().width() * COLUMNS[column]);
	}

	private void refresh() {
		this.history = this.trace.history();
		this.changesPerTick.clear();
		this.history.changes().forEach(change -> this.changesPerTick.merge(change.tick(), 1, Integer::sum));
		this.rows = this.storyOnly ? this.trace.story().changes() : this.history.changes();
		this.storyChanges = new HashSet<>(this.trace.story().changes().stream().map(BlockChange::id).toList());
		this.back.visible = this.trace.leftStart();
		this.showCurrent();
	}

	private void select(BlockChange change) {
		this.current = change.id();
		this.trace.select(change.id());
		this.refresh();
	}

	private void selectNearest(long tick) {
		BlockChange nearest = null;
		for (BlockChange change : this.rows) {
			if (nearest == null || Math.abs(change.tick() - tick) < Math.abs(nearest.tick() - tick)) {
				nearest = change;
			}
		}
		if (nearest != null) {
			this.select(nearest);
		}
	}

	private void moveBy(int amount) {
		if (!this.rows.isEmpty()) {
			this.select(this.rows.get(Mth.clamp(this.currentRow() + amount, 0, this.rows.size() - 1)));
		}
	}

	private void returnToStart() {
		this.trace.returnToStart();
		this.current = this.trace.story().isEmpty() ? Cause.NO_PARENT : this.trace.story().changes().getLast().id();
		this.refresh();
	}

	private int currentRow() {
		if (!this.storyOnly) {
			int index = this.history.indexOf(this.current);
			return index < 0 ? this.rows.size() - 1 : index;
		}
		for (int index = 0; index < this.rows.size(); index++) {
			if (this.rows.get(index).id() == this.current) {
				return index;
			}
		}
		return this.rows.size() - 1;
	}

	private void showCurrent() {
		int row = Math.max(0, this.currentRow());
		int visible = this.visibleRows();
		if (row < this.firstRow || row >= this.firstRow + visible) {
			this.scrollTo(row - visible / 2);
		} else {
			this.scrollTo(this.firstRow);
		}
	}

	private void scrollTo(int row) {
		this.firstRow = Mth.clamp(row, 0, Math.max(0, this.rows.size() - this.visibleRows()));
	}

	private int visibleRows() {
		return Math.max(1, this.list().height() / ROW_HEIGHT);
	}

	private long tickSpan() {
		return this.changesPerTick.lastKey() - this.changesPerTick.firstKey() + 1;
	}

	private void arrange() {
		Window window = this.minecraft.getWindow();
		int windowWidth = window.getWidth() / Canvas.unit();
		int windowHeight = window.getHeight() / Canvas.unit();
		int occupied = DebuggerPanel.MARGIN + DebuggerPanel.WIDTH;
		boolean besidePanel = windowWidth - occupied - 2 * EDGE >= NARROWEST_BESIDE_PANEL;
		int free = besidePanel ? windowWidth - occupied : windowWidth;
		int width = Math.min(WIDEST, free - 2 * EDGE);
		int offset = besidePanel && this.settings.corner().left() ? occupied : 0;
		this.dialog = new Region(offset + (free - width) / 2, DebuggerPanel.MARGIN, width, windowHeight - 2 * DebuggerPanel.MARGIN);
		int left = this.dialog.x() + PADDING;
		int doneWidth = ActionButton.widthFor(this.font, this.done.getMessage());
		int backWidth = ActionButton.widthFor(this.font, this.back.getMessage());
		int doneX = this.dialog.right() - PADDING - doneWidth;
		this.done.place(new Region(doneX, this.buttonsY(), doneWidth, BUTTON_HEIGHT));
		this.back.place(new Region(doneX - GAP - backWidth, this.buttonsY(), backWidth, BUTTON_HEIGHT));
		int optionY = this.buttonsY() + (BUTTON_HEIGHT - OptionButton.HEIGHT) / 2;
		this.onlyStory.place(new Region(left, optionY, doneX - GAP - backWidth - GAP - left, OptionButton.HEIGHT));
	}

	private int buttonsY() {
		return this.dialog.bottom() - PADDING - BUTTON_HEIGHT;
	}

	private Region timeline() {
		int y = this.dialog.y() + PADDING + TextStyle.TITLE.lineHeight() + GAP;
		return new Region(this.dialog.x() + PADDING, y, this.dialog.width() - 2 * PADDING, TIMELINE_HEIGHT);
	}

	private Region list() {
		int y = this.timeline().bottom() + LEGEND_GAP + TextStyle.SMALL.lineHeight() + GAP + TextStyle.SMALL.lineHeight() + 4;
		int width = this.dialog.width() - 2 * PADDING - SCROLLBAR_WIDTH - 4;
		return new Region(this.dialog.x() + PADDING, y, width, this.buttonsY() - GAP - 4 - y);
	}

	private static boolean isSameMoment(BlockChange first, BlockChange second) {
		return first.tick() == second.tick() && first.betweenTicks() == second.betweenTicks();
	}

	private static Component tickLabel(BlockChange change) {
		return change.betweenTicks() ? translate("after_tick", number(change.tick())) : Component.literal(number(change.tick()));
	}

	private static Component coordinates(BlockPos pos) {
		return Component.literal((pos.getX() + " " + pos.getY() + " " + pos.getZ()).replace('-', '−'));
	}

	private static String number(long value) {
		return NumberFormat.getIntegerInstance(Locale.ENGLISH).format(value);
	}

	private static boolean contains(Region region, double x, double y) {
		return x >= region.x() && x < region.right() && y >= region.y() && y < region.bottom();
	}

	private static Component translate(String key, Object... arguments) {
		return Component.translatable("breakpoints.history." + key, arguments);
	}
}

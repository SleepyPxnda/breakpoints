package de.cloudypanda.redstonedebugger.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import de.cloudypanda.redstonedebugger.client.ClosingKey;
import de.cloudypanda.redstonedebugger.client.DebuggerKeys;
import de.cloudypanda.redstonedebugger.client.hud.DebuggerPanel;
import de.cloudypanda.redstonedebugger.client.settings.DebuggerSettings;
import de.cloudypanda.redstonedebugger.client.trace.StoryText;
import de.cloudypanda.redstonedebugger.client.ui.Canvas;
import de.cloudypanda.redstonedebugger.client.ui.Palette;
import de.cloudypanda.redstonedebugger.client.ui.PlaceText;
import de.cloudypanda.redstonedebugger.client.ui.Region;
import de.cloudypanda.redstonedebugger.client.ui.TextStyle;
import de.cloudypanda.redstonedebugger.debug.Breakpoint;
import de.cloudypanda.redstonedebugger.debug.TickDebugger;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

public final class BreakpointListScreen extends Screen {
	private static final int WIDEST = 680;
	private static final int NARROWEST_BESIDE_PANEL = 560;
	private static final int EDGE = 16;
	private static final int PADDING = 16;
	private static final int GAP = 12;
	private static final int BUTTON_HEIGHT = 36;
	private static final int HEADER_HEIGHT = 26;
	private static final int ROW_HEIGHT = 36;
	private static final int ROW_PADDING = 8;
	private static final int FEWEST_ROWS = 6;
	private static final int SCROLLED_ROWS = 3;
	private static final int SCROLLBAR_WIDTH = 4;
	private static final int SCROLLBAR_GAP = 4;
	private static final int CHECKBOX_WIDTH = 28;
	private static final int ICON = 24;
	private static final int ICON_WIDTH = 32;
	private static final int REMOVE_HEIGHT = 24;
	private static final float DISABLED_VEIL = 0.6F;
	private static final double BLOCK_SHARE = 0.4;
	private static final double POSITION_SHARE = 0.36;

	private final DebuggerSettings settings;
	private final DebuggerKeys keys;
	private final @Nullable Screen parent;
	private final ClosingKey closingKey;
	private final ActionButton removeAll;
	private final ActionButton done;
	private List<Breakpoint> rows = List.of();
	private List<Slot> slots = List.of();
	private Region dialog = new Region(0, 0, 0, 0);
	private int mostRows = FEWEST_ROWS;
	private int firstRow;
	private boolean selectionHeld;

	public BreakpointListScreen(DebuggerSettings settings, DebuggerKeys keys, @Nullable Screen parent) {
		super(translate("title"));
		this.settings = settings;
		this.keys = keys;
		this.parent = parent;
		this.closingKey = new ClosingKey(keys.list());
		this.removeAll = new ActionButton(settings, ActionButton.Kind.SECONDARY, translate("remove_all"), () -> change(TickDebugger::removeAllBreakpoints));
		this.done = new ActionButton(settings, ActionButton.Kind.PRIMARY, translate("done"), this::onClose);
	}

	static Component count(List<Breakpoint> breakpoints) {
		long disabled = breakpoints.stream().filter(breakpoint -> !breakpoint.enabled()).count();
		return disabled == 0
			? translate("count", number(breakpoints.size()))
			: translate("count.some_off", number(breakpoints.size()), number(disabled));
	}

	@Override
	protected void init() {
		this.slots = List.of();
		this.rows = currentBreakpoints();
		this.arrange();
	}

	@Override
	protected void repositionElements() {
		this.arrange();
	}

	@Override
	public void tick() {
		List<Breakpoint> current = currentBreakpoints();
		if (this.rows != current) {
			this.rows = current;
			this.arrange();
		}
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(this.parent);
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
		int top = this.dialog.y() + PADDING;
		canvas.text(TextStyle.TITLE, this.title, left, top, Palette.INK);
		Component count = count(this.rows);
		canvas.text(TextStyle.SMALL, count, right - canvas.textWidth(TextStyle.SMALL, count), top + 8, Palette.INK_MUTED);
		if (this.rows.isEmpty()) {
			this.drawEmpty(canvas);
		} else {
			this.drawRows(canvas);
		}
		canvas.fill(new Region(left, this.buttonsY() - GAP - 1, right - left, 1), Palette.LINE);
		canvas.draw();
		this.fadeDisabledIcons(graphics);
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (doubleClick && this.slots.stream().anyMatch(slot -> slot.remove.isMouseOver(event.x(), event.y()))) {
			return true;
		}
		return super.mouseClicked(event, doubleClick);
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
		if (event.isSelection()) {
			boolean repeated = this.selectionHeld;
			this.selectionHeld = true;
			return repeated || super.keyPressed(event);
		}
		switch (event.key()) {
			case InputConstants.KEY_PAGEUP -> this.scrollTo(this.firstRow - this.slots.size());
			case InputConstants.KEY_PAGEDOWN -> this.scrollTo(this.firstRow + this.slots.size());
			case InputConstants.KEY_HOME -> this.scrollTo(0);
			case InputConstants.KEY_END -> this.scrollTo(this.rows.size());
			default -> {
				return super.keyPressed(event);
			}
		}
		return true;
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		if (event.isSelection()) {
			this.selectionHeld = false;
		}
		if (this.closingKey.released(event)) {
			this.onClose();
			return true;
		}
		return super.keyReleased(event);
	}

	private void drawEmpty(Canvas canvas) {
		Region list = this.list();
		int y = list.y() + (list.height() - TextStyle.BODY.lineHeight() - TextStyle.SMALL.lineHeight()) / 2;
		this.drawCentered(canvas, TextStyle.BODY, translate("empty"), y, Palette.INK);
		if (!this.keys.breakpoint().isUnbound()) {
			Component hint = translate("empty.hint", this.keys.breakpoint().getTranslatedKeyMessage());
			this.drawCentered(canvas, TextStyle.SMALL, hint, y + TextStyle.BODY.lineHeight(), Palette.INK_MUTED);
		}
	}

	private void drawCentered(Canvas canvas, TextStyle style, Component text, int y, int color) {
		canvas.text(style, text, this.dialog.x() + (this.dialog.width() - canvas.textWidth(style, text)) / 2, y, color);
	}

	private void drawRows(Canvas canvas) {
		Region list = this.list();
		int headerY = list.y() - HEADER_HEIGHT + (HEADER_HEIGHT - TextStyle.SMALL.lineHeight()) / 2;
		canvas.text(TextStyle.SMALL, translate("column.block"), this.blockX(), headerY, Palette.INK_MUTED);
		canvas.text(TextStyle.SMALL, translate("column.position"), this.positionX(), headerY, Palette.INK_MUTED);
		canvas.text(TextStyle.SMALL, translate("column.dimension"), this.dimensionX(), headerY, Palette.INK_MUTED);
		for (Slot slot : this.slots) {
			Breakpoint breakpoint = slot.breakpoint();
			if (breakpoint == null) {
				break;
			}
			int y = this.rowY(slot.index);
			canvas.fill(new Region(list.x(), y, list.width(), 1), Palette.LINE);
			Item item = item(breakpoint);
			if (item != Items.AIR) {
				canvas.item(new ItemStack(item), this.icon(slot.index));
			}
			int ink = breakpoint.enabled() ? Palette.INK : Palette.INK_MUTED;
			cell(canvas, TextStyle.SMALL, name(breakpoint), this.blockX(), this.positionX(), y, ink);
			cell(canvas, TextStyle.CODE, PlaceText.coordinates(breakpoint.pos()), this.positionX(), this.dimensionX(), y, Palette.INK_MUTED);
			Component dimension = PlaceText.dimension(breakpoint.position().dimension());
			cell(canvas, TextStyle.SMALL, dimension, this.dimensionX(), this.removeX(), y, Palette.INK_MUTED);
		}
		Region track = new Region(list.right() + SCROLLBAR_GAP, list.y(), SCROLLBAR_WIDTH, list.height());
		canvas.scrollbar(track, this.firstRow, this.slots.size(), this.rows.size());
	}

	private void fadeDisabledIcons(GuiGraphicsExtractor graphics) {
		Canvas veil = new Canvas(graphics);
		for (Slot slot : this.slots) {
			Breakpoint breakpoint = slot.breakpoint();
			if (breakpoint != null && !breakpoint.enabled()) {
				veil.fill(this.icon(slot.index), ARGB.multiplyAlpha(Palette.SURFACE_OVERLAY, DISABLED_VEIL));
			}
		}
		veil.draw();
	}

	private static void cell(Canvas canvas, TextStyle style, Component text, int x, int end, int y, int color) {
		canvas.text(style, canvas.fit(style, text, end - x - ROW_PADDING), x, y + (ROW_HEIGHT - style.lineHeight()) / 2, color);
	}

	private void scrollTo(int row) {
		this.firstRow = Mth.clamp(row, 0, Math.max(0, this.rows.size() - this.slots.size()));
		this.slots.forEach(Slot::update);
		if (this.getFocused() instanceof AbstractWidget widget && !(widget.visible && widget.active)) {
			this.setFocused(null);
		}
	}

	private void arrange() {
		Window window = this.minecraft.getWindow();
		int windowWidth = window.getWidth() / Canvas.unit();
		int windowHeight = window.getHeight() / Canvas.unit();
		TickDebugger debugger = TickDebugger.current();
		int occupied = debugger != null && debugger.snapshot().active() ? DebuggerPanel.MARGIN + DebuggerPanel.WIDTH : 0;
		boolean besidePanel = windowWidth - occupied - 2 * EDGE >= NARROWEST_BESIDE_PANEL;
		int free = besidePanel ? windowWidth - occupied : windowWidth;
		int width = Math.min(WIDEST, free - 2 * EDGE);
		int offset = besidePanel && this.settings.corner().left() ? occupied : 0;

		this.mostRows = Math.max(this.mostRows, this.rows.size());
		int surroundings = 2 * PADDING + TextStyle.TITLE.lineHeight() + GAP + HEADER_HEIGHT + 2 * GAP + 1 + BUTTON_HEIGHT;
		int visible = Mth.clamp((windowHeight - 2 * EDGE - surroundings) / ROW_HEIGHT, 1, this.mostRows);
		int height = surroundings + visible * ROW_HEIGHT;
		this.dialog = new Region(offset + (free - width) / 2, (windowHeight - height) / 2, width, height);

		if (this.slots.size() != visible) {
			this.replaceSlots(visible);
		}
		this.slots.forEach(Slot::place);
		int left = this.dialog.x() + PADDING;
		this.removeAll.active = !this.rows.isEmpty();
		this.removeAll.place(new Region(left, this.buttonsY(), ActionButton.widthFor(this.font, this.removeAll.getMessage()), BUTTON_HEIGHT));
		int doneWidth = ActionButton.widthFor(this.font, this.done.getMessage());
		this.done.place(new Region(this.dialog.right() - PADDING - doneWidth, this.buttonsY(), doneWidth, BUTTON_HEIGHT));
		this.scrollTo(this.firstRow);
	}

	private void replaceSlots(int amount) {
		this.clearWidgets();
		this.slots = IntStream.range(0, amount).mapToObj(Slot::new).toList();
		for (Slot slot : this.slots) {
			this.addRenderableWidget(slot.checkbox);
			this.addRenderableWidget(slot.remove);
		}
		this.addRenderableWidget(this.removeAll);
		this.addRenderableWidget(this.done);
	}

	private int buttonsY() {
		return this.dialog.bottom() - PADDING - BUTTON_HEIGHT;
	}

	private Region list() {
		int y = this.dialog.y() + PADDING + TextStyle.TITLE.lineHeight() + GAP + HEADER_HEIGHT;
		int width = this.dialog.width() - 2 * PADDING;
		return new Region(this.dialog.x() + PADDING, y, width, this.slots.size() * ROW_HEIGHT);
	}

	private int rowY(int index) {
		return this.list().y() + index * ROW_HEIGHT;
	}

	private Region icon(int index) {
		return new Region(this.blockX() - ICON_WIDTH, this.rowY(index) + (ROW_HEIGHT - ICON) / 2, ICON, ICON);
	}

	private int blockX() {
		return this.list().x() + ROW_PADDING + CHECKBOX_WIDTH + ICON_WIDTH;
	}

	private int positionX() {
		return this.blockX() + (int) ((this.removeX() - this.blockX()) * BLOCK_SHARE);
	}

	private int dimensionX() {
		return this.positionX() + (int) ((this.removeX() - this.blockX()) * POSITION_SHARE);
	}

	private int removeX() {
		return this.list().right() - this.removeWidth();
	}

	private int removeWidth() {
		return ActionButton.widthFor(this.font, ActionButton.Kind.COMPACT_GHOST, translate("remove"));
	}

	private static Component name(Breakpoint breakpoint) {
		return breakpoint.block().map(StoryText::name).orElseGet(() -> translate("unknown_block"));
	}

	private static Item item(Breakpoint breakpoint) {
		return breakpoint.block().map(block -> block.asItem()).orElse(Items.AIR);
	}

	private static List<Breakpoint> currentBreakpoints() {
		TickDebugger debugger = TickDebugger.current();
		return debugger == null ? List.of() : debugger.snapshot().breakpoints();
	}

	private static void change(Consumer<TickDebugger> change) {
		TickDebugger debugger = TickDebugger.current();
		if (debugger != null) {
			change.accept(debugger);
		}
	}

	private static String number(long value) {
		return NumberFormat.getIntegerInstance(Locale.ENGLISH).format(value);
	}

	private static Component translate(String key, Object... arguments) {
		return Component.translatable("breakpoints.list." + key, arguments);
	}

	private final class Slot {
		private final int index;
		private final OptionButton checkbox;
		private final ActionButton remove;

		Slot(int index) {
			this.index = index;
			this.checkbox = new OptionButton(
				BreakpointListScreen.this.settings,
				OptionButton.Kind.BARE_CHECKBOX,
				Component.empty(),
				OptionalInt.empty(),
				() -> this.breakpoint() instanceof Breakpoint breakpoint && breakpoint.enabled(),
				this::toggle
			);
			this.remove = new ActionButton(BreakpointListScreen.this.settings, ActionButton.Kind.COMPACT_GHOST, translate("remove"), this::remove);
		}

		@Nullable Breakpoint breakpoint() {
			int row = BreakpointListScreen.this.firstRow + this.index;
			return row < BreakpointListScreen.this.rows.size() ? BreakpointListScreen.this.rows.get(row) : null;
		}

		void place() {
			int y = BreakpointListScreen.this.rowY(this.index);
			this.checkbox.place(new Region(BreakpointListScreen.this.list().x() + ROW_PADDING, y, CHECKBOX_WIDTH, ROW_HEIGHT));
			int removeY = y + (ROW_HEIGHT - REMOVE_HEIGHT) / 2;
			this.remove.place(new Region(BreakpointListScreen.this.removeX(), removeY, BreakpointListScreen.this.removeWidth(), REMOVE_HEIGHT));
		}

		void update() {
			Breakpoint breakpoint = this.breakpoint();
			this.checkbox.visible = breakpoint != null;
			this.remove.visible = breakpoint != null;
			if (breakpoint != null) {
				Component dimension = PlaceText.dimension(breakpoint.position().dimension());
				Object[] described = {name(breakpoint), PlaceText.coordinates(breakpoint.pos()), dimension};
				this.checkbox.setMessage(translate("narration", described));
				this.remove.narrateAs(translate("narration.remove", described));
			}
		}

		private void toggle() {
			Breakpoint breakpoint = this.breakpoint();
			if (breakpoint != null) {
				change(debugger -> debugger.setBreakpointEnabled(breakpoint.position(), !breakpoint.enabled()));
			}
		}

		private void remove() {
			Breakpoint breakpoint = this.breakpoint();
			if (breakpoint != null) {
				change(debugger -> debugger.removeBreakpoint(breakpoint.position()));
			}
		}
	}
}

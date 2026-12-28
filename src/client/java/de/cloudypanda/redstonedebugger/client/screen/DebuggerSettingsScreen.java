package de.cloudypanda.redstonedebugger.client.screen;

import com.mojang.blaze3d.platform.Window;
import de.cloudypanda.redstonedebugger.client.ClosingKey;
import de.cloudypanda.redstonedebugger.client.DebuggerKeys;
import de.cloudypanda.redstonedebugger.client.hud.DebuggerPanel;
import de.cloudypanda.redstonedebugger.client.settings.AccentColor;
import de.cloudypanda.redstonedebugger.client.settings.DebuggerSettings;
import de.cloudypanda.redstonedebugger.client.settings.HistoryLength;
import de.cloudypanda.redstonedebugger.client.settings.PanelCorner;
import de.cloudypanda.redstonedebugger.client.settings.Toggle;
import de.cloudypanda.redstonedebugger.client.ui.Canvas;
import de.cloudypanda.redstonedebugger.client.ui.Palette;
import de.cloudypanda.redstonedebugger.client.ui.Region;
import de.cloudypanda.redstonedebugger.client.ui.TextStyle;
import de.cloudypanda.redstonedebugger.debug.TickDebugger;
import java.util.List;
import java.util.OptionalInt;
import java.util.stream.Stream;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

public final class DebuggerSettingsScreen extends Screen {
	private static final int WIDEST = 820;
	private static final int EDGE = 16;
	private static final int COLUMN_GAP = 32;
	private static final int ROOMY_OPTION_GAP = 4;
	private static final int HEADING_HEIGHT = TextStyle.HEADING.lineHeight() + 8;
	private static final int BUTTON_GAP = 12;
	private static final int ROOMY_FROM = 620;
	private static final int SCROLL_STEP = 24;

	private final DebuggerSettings settings;
	private final ClosingKey closingKey;
	private final List<Group> columns;
	private final Group inGame;
	private final Group history;
	private final ActionButton removeBreakpoints;
	private final ActionButton changeKeys;
	private final ActionButton reset;
	private final ActionButton done;
	private Region dialog = new Region(0, 0, 0, 0);
	private int spacing;
	private int scroll;

	public DebuggerSettingsScreen(DebuggerSettings settings, DebuggerKeys keys) {
		super(translate("title"));
		this.settings = settings;
		this.closingKey = new ClosingKey(keys.settings());
		this.columns = List.of(
			new Group(translate("color"), Stream.of(AccentColor.values()).map(this::colorOption).toList()),
			new Group(translate("position"), Stream.of(PanelCorner.values()).map(this::cornerOption).toList()),
			new Group(translate("infos"), this.toggles(Toggle.TICK, Toggle.STEPS, Toggle.CHANGED_BLOCKS, Toggle.STORY, Toggle.KEYS))
		);
		this.inGame = new Group(translate("in_game"), this.toggles(Toggle.FRAME, Toggle.MARKERS, Toggle.NUMBERS));
		this.history = new Group(translate("history"), Stream.of(HistoryLength.values()).map(this::historyOption).toList());
		this.removeBreakpoints = new ActionButton(
			settings,
			ActionButton.Kind.SECONDARY,
			translate("breakpoints.remove"),
			DebuggerSettingsScreen::removeAllBreakpoints
		);
		this.changeKeys = new ActionButton(settings, ActionButton.Kind.SECONDARY, translate("change_keys"), this::openKeys);
		this.reset = new ActionButton(settings, ActionButton.Kind.GHOST, translate("reset"), this::resetSettings);
		this.done = new ActionButton(settings, ActionButton.Kind.PRIMARY, translate("done"), this::onClose);
	}

	@Override
	protected void init() {
		this.columns.forEach(group -> group.options().forEach(this::addRenderableWidget));
		this.inGame.options().forEach(this::addRenderableWidget);
		this.history.options().forEach(this::addRenderableWidget);
		this.addRenderableWidget(this.removeBreakpoints);
		this.addRenderableWidget(this.changeKeys);
		this.addRenderableWidget(this.reset);
		this.addRenderableWidget(this.done);
		this.arrange();
	}

	@Override
	protected void repositionElements() {
		this.arrange();
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		this.minecraft.gui.hud.extractDeferredSubtitles();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		int breakpoints = breakpointCount();
		this.removeBreakpoints.active = breakpoints > 0;
		Canvas canvas = new Canvas(graphics);
		canvas.outlinedFill(this.dialog, 12, Palette.SURFACE_OVERLAY, Palette.LINE);
		int left = this.dialog.x() + this.spacing;
		int width = this.dialog.width() - 2 * this.spacing;
		canvas.text(TextStyle.TITLE, this.title, left, this.dialog.y() + this.spacing, Palette.INK);
		for (int column = 0; column < this.columns.size(); column++) {
			canvas.text(TextStyle.HEADING, this.columns.get(column).title(), this.columnX(column), this.columnsY(), Palette.INK);
		}
		canvas.fill(new Region(left, this.inGameY() - this.spacing, width, 1), Palette.LINE);
		canvas.text(TextStyle.HEADING, this.inGame.title(), left, this.inGameY(), Palette.INK);
		canvas.text(TextStyle.HEADING, this.history.title(), this.columnX(1), this.inGameY(), Palette.INK);
		canvas.text(TextStyle.HEADING, translate("breakpoints"), this.columnX(2), this.inGameY(), Palette.INK);
		canvas.text(
			TextStyle.BODY,
			translate("breakpoints.count", breakpoints),
			this.columnX(2),
			this.inGameY() + HEADING_HEIGHT,
			Palette.INK_MUTED
		);
		canvas.fill(new Region(left, this.buttonsY() - this.spacing, width, 1), Palette.LINE);
		canvas.draw();
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		return this.closingKey.pressed(event) || super.keyPressed(event);
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		if (this.closingKey.released(event)) {
			this.onClose();
			return true;
		}
		return super.keyReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		this.scroll -= (int) Math.round(scrollY * SCROLL_STEP);
		this.arrange();
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	private void arrange() {
		Window window = this.minecraft.getWindow();
		int windowWidth = window.getWidth() / Canvas.unit();
		int windowHeight = window.getHeight() / Canvas.unit();
		this.spacing = windowHeight >= ROOMY_FROM ? 24 : 12;
		int width = Math.min(WIDEST, windowWidth - 2 * EDGE);
		int height = this.contentHeight();
		int overflow = Math.max(0, height + 2 * EDGE - windowHeight);
		this.scroll = Mth.clamp(this.scroll, 0, overflow);
		int y = overflow > 0 ? EDGE - this.scroll : (windowHeight - height) / 2;
		this.dialog = new Region(this.dialogX(windowWidth, width), y, width, height);

		for (int column = 0; column < this.columns.size(); column++) {
			placeOptions(this.columns.get(column), this.columnX(column), this.columnsY(), this.columnWidth());
		}
		int left = this.dialog.x() + this.spacing;
		placeOptions(this.inGame, left, this.inGameY(), this.columnWidth());
		placeOptions(this.history, this.columnX(1), this.inGameY(), this.columnWidth());
		int removeY = this.inGameY() + HEADING_HEIGHT + TextStyle.BODY.lineHeight() + BUTTON_GAP;
		this.placeButton(this.removeBreakpoints, this.columnX(2), removeY);
		int buttonX = this.placeButton(this.changeKeys, left, this.buttonsY()) + BUTTON_GAP;
		this.placeButton(this.reset, buttonX, this.buttonsY());
		int doneX = this.dialog.right() - this.spacing - ActionButton.widthFor(this.font, this.done.getMessage());
		this.placeButton(this.done, doneX, this.buttonsY());
	}

	private int dialogX(int windowWidth, int width) {
		int occupied = DebuggerPanel.MARGIN + DebuggerPanel.WIDTH;
		int free = windowWidth - occupied;
		if (free < width + 2 * EDGE) {
			return (windowWidth - width) / 2;
		}
		int offset = this.settings.corner().left() ? occupied : 0;
		return offset + (free - width) / 2;
	}

	private int contentHeight() {
		int tallest = this.columns.stream().mapToInt(group -> group.height(this.optionGap())).max().orElse(0);
		return 6 * this.spacing + 2 + TextStyle.TITLE.lineHeight() + tallest + this.inGame.height(this.optionGap()) + this.buttonHeight() + this.spacing;
	}

	private int columnsY() {
		return this.dialog.y() + 2 * this.spacing + TextStyle.TITLE.lineHeight();
	}

	private int inGameY() {
		int tallest = this.columns.stream().mapToInt(group -> group.height(this.optionGap())).max().orElse(0);
		return this.columnsY() + tallest + 2 * this.spacing + 1;
	}

	private int buttonsY() {
		return this.inGameY() + this.inGame.height(this.optionGap()) + 2 * this.spacing + 1;
	}

	private int buttonHeight() {
		return this.spacing == 24 ? 44 : 36;
	}

	private int columnWidth() {
		return (this.dialog.width() - 2 * this.spacing - (this.columns.size() - 1) * COLUMN_GAP) / this.columns.size();
	}

	private int columnX(int column) {
		return this.dialog.x() + this.spacing + column * (this.columnWidth() + COLUMN_GAP);
	}

	private int optionGap() {
		return this.spacing == 24 ? ROOMY_OPTION_GAP : 0;
	}

	private void placeOptions(Group group, int x, int y, int width) {
		int optionY = y + HEADING_HEIGHT;
		for (OptionButton option : group.options()) {
			option.place(new Region(x, optionY, width, OptionButton.HEIGHT));
			optionY += OptionButton.HEIGHT + this.optionGap();
		}
	}

	private int placeButton(ActionButton button, int x, int y) {
		Region region = new Region(x, y, ActionButton.widthFor(this.font, button.getMessage()), this.buttonHeight());
		button.place(region);
		return region.right();
	}

	private OptionButton colorOption(AccentColor color) {
		return new OptionButton(
			this.settings,
			OptionButton.Kind.RADIO,
			color.label(),
			OptionalInt.of(color.argb()),
			() -> this.settings.color() == color,
			() -> this.settings.setColor(color)
		);
	}

	private OptionButton cornerOption(PanelCorner corner) {
		return new OptionButton(
			this.settings,
			OptionButton.Kind.RADIO,
			corner.label(),
			OptionalInt.empty(),
			() -> this.settings.corner() == corner,
			() -> {
				this.settings.setCorner(corner);
				this.arrange();
			}
		);
	}

	private OptionButton historyOption(HistoryLength length) {
		return new OptionButton(
			this.settings,
			OptionButton.Kind.RADIO,
			length.label(),
			OptionalInt.empty(),
			() -> this.settings.historyLength() == length,
			() -> this.settings.setHistoryLength(length)
		);
	}

	private List<OptionButton> toggles(Toggle... toggles) {
		return Stream.of(toggles)
			.map(toggle -> new OptionButton(
				this.settings,
				OptionButton.Kind.CHECKBOX,
				toggle.label(),
				OptionalInt.empty(),
				() -> this.settings.shows(toggle),
				() -> this.settings.setShown(toggle, !this.settings.shows(toggle))
			))
			.toList();
	}

	private void openKeys() {
		this.minecraft.gui.setScreen(new KeyBindsScreen(this, this.minecraft.options));
	}

	private void resetSettings() {
		this.settings.reset();
		this.arrange();
	}

	private static int breakpointCount() {
		TickDebugger debugger = TickDebugger.current();
		return debugger == null ? 0 : debugger.snapshot().breakpoints().size();
	}

	private static void removeAllBreakpoints() {
		TickDebugger debugger = TickDebugger.current();
		if (debugger != null) {
			debugger.removeAllBreakpoints();
		}
	}

	private static Component translate(String key, Object... arguments) {
		return Component.translatable("breakpoints.settings." + key, arguments);
	}

	private record Group(Component title, List<OptionButton> options) {
		int height(int gap) {
			return HEADING_HEIGHT + this.options.size() * (OptionButton.HEIGHT + gap) - gap;
		}
	}
}

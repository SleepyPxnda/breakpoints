package de.cloudypanda.redstonedebugger.client.screen;

import de.cloudypanda.redstonedebugger.client.settings.DebuggerSettings;
import de.cloudypanda.redstonedebugger.client.ui.Canvas;
import de.cloudypanda.redstonedebugger.client.ui.Palette;
import de.cloudypanda.redstonedebugger.client.ui.Region;
import de.cloudypanda.redstonedebugger.client.ui.TextStyle;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

final class ActionButton extends PlacedButton {
	enum Kind {
		PRIMARY(TextStyle.BUTTON, 16),
		SECONDARY(TextStyle.BUTTON, 16),
		GHOST(TextStyle.BUTTON, 16),
		COMPACT_GHOST(TextStyle.SMALL, 8);

		private final TextStyle style;
		private final int padding;

		Kind(TextStyle style, int padding) {
			this.style = style;
			this.padding = padding;
		}
	}

	private static final int RADIUS = 8;
	private static final int FOCUS_REACH = 4;

	private final DebuggerSettings settings;
	private final Kind kind;
	private Component narration;

	ActionButton(DebuggerSettings settings, Kind kind, Component message, Runnable action) {
		super(message, action);
		this.settings = settings;
		this.kind = kind;
		this.narration = message;
	}

	static int widthFor(Font font, Component message) {
		return widthFor(font, Kind.PRIMARY, message);
	}

	static int widthFor(Font font, Kind kind, Component message) {
		return kind.style.width(font, message, Canvas.unit()) + 2 * kind.padding;
	}

	void narrateAs(Component narration) {
		this.narration = narration;
	}

	@Override
	protected MutableComponent createNarrationMessage() {
		return wrapDefaultNarrationMessage(this.narration);
	}

	@Override
	void draw(Canvas canvas, Region region) {
		int accent = this.settings.color().argb();
		if (this.isFocused()) {
			canvas.roundedFill(region.inset(-FOCUS_REACH), RADIUS + FOCUS_REACH, accent);
			canvas.roundedFill(region.inset(-FOCUS_REACH / 2), RADIUS + FOCUS_REACH / 2, Palette.SURFACE_OVERLAY);
		}
		if (this.kind == Kind.PRIMARY) {
			canvas.roundedFill(region, RADIUS, accent);
		} else if (this.kind == Kind.SECONDARY || this.isHovered()) {
			canvas.roundedFill(region, RADIUS, Palette.SURFACE_RAISED);
		}
		int textY = region.y() + (region.height() - this.kind.style.lineHeight()) / 2;
		canvas.text(this.kind.style, this.getMessage(), region.x() + this.kind.padding, textY, this.textColor());
	}

	private int textColor() {
		return switch (this.kind) {
			case PRIMARY -> Palette.ON_ACCENT;
			case SECONDARY -> this.active ? Palette.INK : Palette.INK_MUTED;
			case GHOST, COMPACT_GHOST -> this.isHovered() ? Palette.INK : Palette.INK_MUTED;
		};
	}
}

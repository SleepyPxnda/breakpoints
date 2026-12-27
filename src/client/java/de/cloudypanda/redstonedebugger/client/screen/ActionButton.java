package de.cloudypanda.redstonedebugger.client.screen;

import de.cloudypanda.redstonedebugger.client.settings.DebuggerSettings;
import de.cloudypanda.redstonedebugger.client.ui.Canvas;
import de.cloudypanda.redstonedebugger.client.ui.Palette;
import de.cloudypanda.redstonedebugger.client.ui.Region;
import de.cloudypanda.redstonedebugger.client.ui.TextStyle;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

final class ActionButton extends PlacedButton {
	enum Kind {
		PRIMARY,
		SECONDARY,
		GHOST
	}

	private static final int PADDING = 16;
	private static final int RADIUS = 8;
	private static final int FOCUS_REACH = 4;

	private final DebuggerSettings settings;
	private final Kind kind;

	ActionButton(DebuggerSettings settings, Kind kind, Component message, Runnable action) {
		super(message, action);
		this.settings = settings;
		this.kind = kind;
	}

	static int widthFor(Font font, Component message) {
		return TextStyle.BUTTON.width(font, message, Canvas.unit()) + 2 * PADDING;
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
		int textY = region.y() + (region.height() - TextStyle.BUTTON.lineHeight()) / 2;
		canvas.text(TextStyle.BUTTON, this.getMessage(), region.x() + PADDING, textY, this.textColor());
	}

	private int textColor() {
		return switch (this.kind) {
			case PRIMARY -> Palette.ON_ACCENT;
			case SECONDARY -> this.active ? Palette.INK : Palette.INK_MUTED;
			case GHOST -> this.isHovered() ? Palette.INK : Palette.INK_MUTED;
		};
	}
}

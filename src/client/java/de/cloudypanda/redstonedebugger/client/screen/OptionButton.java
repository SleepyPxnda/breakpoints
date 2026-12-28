package de.cloudypanda.redstonedebugger.client.screen;

import de.cloudypanda.redstonedebugger.client.settings.DebuggerSettings;
import de.cloudypanda.redstonedebugger.client.ui.Canvas;
import de.cloudypanda.redstonedebugger.client.ui.Palette;
import de.cloudypanda.redstonedebugger.client.ui.Region;
import de.cloudypanda.redstonedebugger.client.ui.TextStyle;
import java.util.OptionalInt;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

final class OptionButton extends PlacedButton {
	enum Kind {
		RADIO(8, true),
		CHECKBOX(4, true),
		BARE_CHECKBOX(4, false);

		private final int radius;
		private final boolean labelled;

		Kind(int radius, boolean labelled) {
			this.radius = radius;
			this.labelled = labelled;
		}
	}

	static final int HEIGHT = 28;
	private static final int BOX = 16;
	private static final int GAP = 8;
	private static final int FOCUS_REACH = 4;

	private final DebuggerSettings settings;
	private final Kind kind;
	private final BooleanSupplier selected;
	private final OptionalInt swatch;

	OptionButton(DebuggerSettings settings, Kind kind, Component message, OptionalInt swatch, BooleanSupplier selected, Runnable action) {
		super(message, action);
		this.settings = settings;
		this.kind = kind;
		this.swatch = swatch;
		this.selected = selected;
	}

	@Override
	void draw(Canvas canvas, Region region) {
		Region box = new Region(region.x(), region.y() + (region.height() - BOX) / 2, BOX, BOX);
		this.drawBox(canvas, box);
		if (!this.kind.labelled) {
			return;
		}
		int x = box.right() + GAP;
		if (this.swatch.isPresent()) {
			canvas.roundedFill(new Region(x, box.y(), BOX, BOX), 4, this.swatch.getAsInt());
			x += BOX + GAP;
		}
		int textY = region.y() + (region.height() - TextStyle.BODY.lineHeight()) / 2;
		canvas.text(TextStyle.BODY, this.getMessage(), x, textY, Palette.INK);
	}

	private void drawBox(Canvas canvas, Region box) {
		int accent = this.settings.color().argb();
		int radius = this.kind.radius;
		if (this.isFocused()) {
			canvas.roundedFill(box.inset(-FOCUS_REACH), radius + FOCUS_REACH, accent);
			canvas.roundedFill(box.inset(-FOCUS_REACH / 2), radius + FOCUS_REACH / 2, Palette.SURFACE_OVERLAY);
		}
		if (!this.selected.getAsBoolean()) {
			canvas.outlinedFill(box, radius, Palette.SURFACE_RAISED, this.isHovered() ? Palette.INK_MUTED : Palette.LINE_STRONG);
		} else if (this.kind == Kind.RADIO) {
			canvas.roundedFill(box, radius, accent);
			canvas.roundedFill(box.inset(2), radius - 2, Palette.SURFACE_OVERLAY);
			canvas.roundedFill(box.inset(4), radius - 4, accent);
		} else {
			canvas.roundedFill(box, radius, accent);
			canvas.stroke(box.x() + 4, box.y() + 8.5F, box.x() + 7, box.y() + 11.5F, 2, Palette.ON_ACCENT);
			canvas.stroke(box.x() + 7, box.y() + 11.5F, box.x() + 12, box.y() + 5, 2, Palette.ON_ACCENT);
		}
	}

	@Override
	public void updateWidgetNarration(NarrationElementOutput output) {
		String state = this.selected.getAsBoolean() ? "selected" : "not_selected";
		output.add(NarratedElementType.TITLE, Component.translatable("breakpoints.narration." + state, this.getMessage()));
	}
}

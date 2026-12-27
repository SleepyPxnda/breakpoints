package de.cloudypanda.redstonedebugger.client.ui;

import de.cloudypanda.redstonedebugger.RedstoneDebugger;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;

public enum TextStyle {
	SMALL("small", 13, 18),
	SMALL_STRONG("small_strong", 13, 18),
	BODY("body", 15, 22),
	BUTTON("button", 15, 22),
	HEADING("heading", 17, 24),
	TITLE("title", 24, 30),
	CODE("code", 13, 20),
	WORDMARK("wordmark", 16, 20);

	private static final float ASCENT = 1.005F;
	private static final float CONTENT_HEIGHT = 1.3F;
	private static final int GLYPH_BASELINE = 7;

	private final String key;
	private final int size;
	private final int lineHeight;

	TextStyle(String key, int size, int lineHeight) {
		this.key = key;
		this.size = size;
		this.lineHeight = lineHeight;
	}

	public int lineHeight() {
		return this.lineHeight;
	}

	public int width(Font font, Component text, int unit) {
		return Math.ceilDiv(font.width(this.apply(text, unit)), unit);
	}

	public List<FormattedCharSequence> wrap(Font font, Component text, int width, int unit) {
		return font.split(this.apply(text, unit), width * unit);
	}

	FormattedCharSequence fit(Font font, Component text, int width, int unit) {
		Component styled = this.apply(text, unit);
		if (font.width(styled) <= width * unit) {
			return styled.getVisualOrderText();
		}
		Component ellipsis = this.apply(Component.literal("…"), unit);
		FormattedText start = font.substrByWidth(styled, Math.max(0, width * unit - font.width(ellipsis)));
		return Language.getInstance().getVisualOrder(FormattedText.composite(start, ellipsis));
	}

	FormattedCharSequence format(Component text, int unit) {
		return this.apply(text, unit).getVisualOrderText();
	}

	int glyphOffset(int unit) {
		float baseline = (this.lineHeight - this.size * CONTENT_HEIGHT) / 2 + this.size * ASCENT;
		return Math.round(baseline * unit) - GLYPH_BASELINE;
	}

	private Component apply(Component text, int unit) {
		FontDescription font = new FontDescription.Resource(RedstoneDebugger.id(this.key + "_" + unit + "x"));
		return Component.empty().append(text).withStyle(style -> style.withFont(font));
	}
}

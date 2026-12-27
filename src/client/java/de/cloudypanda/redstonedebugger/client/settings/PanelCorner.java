package de.cloudypanda.redstonedebugger.client.settings;

import net.minecraft.network.chat.Component;

public enum PanelCorner {
	TOP_LEFT("top_left", true, true),
	TOP_RIGHT("top_right", true, false),
	BOTTOM_LEFT("bottom_left", false, true),
	BOTTOM_RIGHT("bottom_right", false, false);

	private final String key;
	private final boolean top;
	private final boolean left;

	PanelCorner(String key, boolean top, boolean left) {
		this.key = key;
		this.top = top;
		this.left = left;
	}

	public boolean top() {
		return this.top;
	}

	public boolean left() {
		return this.left;
	}

	public Component label() {
		return Component.translatable("redstone-debugger.settings.position." + this.key);
	}
}

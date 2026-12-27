package de.cloudypanda.redstonedebugger.client.settings;

import net.minecraft.network.chat.Component;

public enum Toggle {
	TICK("tick"),
	STEPS("steps"),
	CHANGED_BLOCKS("changed_blocks"),
	CHANGE_ORDER("change_order"),
	KEYS("keys"),
	FRAME("frame"),
	MARKERS("markers"),
	NUMBERS("numbers");

	private final String key;

	Toggle(String key) {
		this.key = key;
	}

	public Component label() {
		return Component.translatable("redstone-debugger.settings.toggle." + this.key);
	}
}

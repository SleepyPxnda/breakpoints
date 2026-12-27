package de.cloudypanda.redstonedebugger.client.settings;

import net.minecraft.network.chat.Component;

public enum AccentColor {
	MAGENTA("magenta", 0xFFEA80D2),
	TEAL("teal", 0xFF45C2BD),
	AMBER("amber", 0xFFE8A042),
	GREEN("green", 0xFF52C486),
	WHITE("white", 0xFFECEEF2);

	private final String key;
	private final int argb;

	AccentColor(String key, int argb) {
		this.key = key;
		this.argb = argb;
	}

	public int argb() {
		return this.argb;
	}

	public Component label() {
		return Component.translatable("redstone-debugger.settings.color." + this.key);
	}
}

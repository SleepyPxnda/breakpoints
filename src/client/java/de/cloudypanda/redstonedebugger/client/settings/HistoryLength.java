package de.cloudypanda.redstonedebugger.client.settings;

import net.minecraft.network.chat.Component;

public enum HistoryLength {
	SHORT(100),
	MEDIUM(200),
	LONG(1000);

	private final int ticks;

	HistoryLength(int ticks) {
		this.ticks = ticks;
	}

	public int ticks() {
		return this.ticks;
	}

	public Component label() {
		return Component.translatable("redstone-debugger.settings.history.ticks", this.ticks);
	}
}

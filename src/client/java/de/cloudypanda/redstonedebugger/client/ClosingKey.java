package de.cloudypanda.redstonedebugger.client;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.input.KeyEvent;

public final class ClosingKey {
	private final KeyMapping key;
	private boolean openingReleased;
	private boolean closingPressed;

	public ClosingKey(KeyMapping key) {
		this.key = key;
		this.openingReleased = !key.isDown();
	}

	public boolean pressed(KeyEvent event) {
		if (!this.key.matches(event)) {
			return false;
		}
		this.closingPressed = this.openingReleased;
		return true;
	}

	public boolean released(KeyEvent event) {
		if (!this.key.matches(event)) {
			return false;
		}
		this.openingReleased = true;
		return this.closingPressed;
	}
}

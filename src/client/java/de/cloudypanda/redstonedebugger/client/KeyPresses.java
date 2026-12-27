package de.cloudypanda.redstonedebugger.client;

import net.minecraft.client.KeyMapping;

final class KeyPresses {
	private final KeyMapping key;
	private boolean held;

	KeyPresses(KeyMapping key) {
		this.key = key;
	}

	boolean pressed() {
		boolean clicked = this.clicked();
		boolean pressed = clicked && !this.held;
		this.held = this.key.isDown();
		return pressed;
	}

	boolean clicked() {
		boolean clicked = false;
		while (this.key.consumeClick()) {
			clicked = true;
		}
		return clicked;
	}
}

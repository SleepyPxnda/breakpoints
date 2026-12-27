package de.cloudypanda.redstonedebugger.client.ui;

public record Region(int x, int y, int width, int height) {
	public int right() {
		return this.x + this.width;
	}

	public int bottom() {
		return this.y + this.height;
	}

	public Region inset(int amount) {
		return new Region(this.x + amount, this.y + amount, this.width - 2 * amount, this.height - 2 * amount);
	}
}

package de.cloudypanda.redstonedebugger.client.trace;

import de.cloudypanda.redstonedebugger.client.ui.Palette;
import de.cloudypanda.redstonedebugger.debug.BlockChange;
import net.minecraft.network.chat.Component;

public enum StepKind {
	START("start", Palette.START),
	SIGNAL("signal", Palette.SIGNAL),
	DELAY("delay", Palette.DELAY),
	MOVEMENT("movement", Palette.MOVEMENT);

	private final String key;
	private final int argb;

	StepKind(String key, int argb) {
		this.key = key;
		this.argb = argb;
	}

	public static StepKind of(BlockChange change) {
		return switch (change.cause().kind()) {
			case DIRECT -> START;
			case NEIGHBOR_UPDATE -> SIGNAL;
			case SCHEDULED_TICK -> DELAY;
			case BLOCK_EVENT, MOVEMENT_FINISHED -> MOVEMENT;
		};
	}

	public int argb() {
		return this.argb;
	}

	public Component label() {
		return StoryText.translate("kind." + this.key);
	}
}

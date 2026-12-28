package de.cloudypanda.redstonedebugger.client.trace;

import de.cloudypanda.redstonedebugger.debug.BlockChange;
import java.util.List;
import net.minecraft.network.chat.Component;

public record StoryStep(int number, List<BlockChange> changes, Component reason) {
	public BlockChange first() {
		return this.changes.getFirst();
	}

	public BlockChange last() {
		return this.changes.getLast();
	}

	public StepKind kind() {
		return StepKind.of(this.first());
	}

	public Component name() {
		Component name = StoryText.name(this.first());
		return this.changes.size() == 1 ? name : Component.empty().append(name).append(" ×" + this.changes.size());
	}

	public Component action() {
		return StoryText.action(this.first(), this.last());
	}
}

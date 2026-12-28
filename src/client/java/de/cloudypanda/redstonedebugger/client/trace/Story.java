package de.cloudypanda.redstonedebugger.client.trace;

import de.cloudypanda.redstonedebugger.debug.BlockChange;
import de.cloudypanda.redstonedebugger.debug.Cause;
import de.cloudypanda.redstonedebugger.debug.History;
import java.util.ArrayList;
import java.util.List;

public record Story(List<BlockChange> changes, List<StoryStep> steps) {
	public static final Story NONE = new Story(List.of(), List.of());

	public static Story endingAt(History history, long change) {
		List<BlockChange> chain = history.chainTo(change);
		List<StoryStep> steps = new ArrayList<>();
		int from = 0;
		for (int index = 1; index <= chain.size(); index++) {
			if (index == chain.size() || !continues(chain.get(index - 1), chain.get(index))) {
				List<BlockChange> changes = List.copyOf(chain.subList(from, index));
				steps.add(new StoryStep(steps.size() + 1, changes, StoryText.reason(changes.getFirst(), history)));
				from = index;
			}
		}
		return new Story(chain, List.copyOf(steps));
	}

	public boolean isEmpty() {
		return this.steps.isEmpty();
	}

	public long ticksUntil(BlockChange change) {
		return change.tick() - this.changes.getFirst().tick();
	}

	public int stepOf(long change) {
		for (int index = 0; index < this.steps.size(); index++) {
			if (this.steps.get(index).last().id() >= change) {
				return this.steps.get(index).changes().stream().anyMatch(candidate -> candidate.id() == change) ? index : -1;
			}
		}
		return -1;
	}

	private static boolean continues(BlockChange previous, BlockChange next) {
		return next.cause().kind() == Cause.Kind.NEIGHBOR_UPDATE
			&& previous.tick() == next.tick()
			&& previous.betweenTicks() == next.betweenTicks()
			&& previous.before().is(next.before().getBlock())
			&& previous.after().is(next.after().getBlock());
	}
}

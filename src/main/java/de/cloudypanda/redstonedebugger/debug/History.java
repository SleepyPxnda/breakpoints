package de.cloudypanda.redstonedebugger.debug;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public record History(List<BlockChange> changes) {
	public static final History EMPTY = new History(List.of());

	public boolean isEmpty() {
		return this.changes.isEmpty();
	}

	public int indexOf(long id) {
		if (this.changes.isEmpty()) {
			return -1;
		}
		long index = id - this.changes.getFirst().id();
		return index >= 0 && index < this.changes.size() ? (int) index : -1;
	}

	public Optional<BlockChange> find(long id) {
		int index = this.indexOf(id);
		return index < 0 ? Optional.empty() : Optional.of(this.changes.get(index));
	}

	public List<BlockChange> chainTo(long id) {
		List<BlockChange> chain = new ArrayList<>();
		Optional<BlockChange> change = this.find(id);
		while (change.isPresent()) {
			chain.add(change.get());
			change = this.find(change.get().cause().parent());
		}
		return List.copyOf(chain.reversed());
	}
}

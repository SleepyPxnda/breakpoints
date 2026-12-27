package de.cloudypanda.redstonedebugger.client;

import de.cloudypanda.redstonedebugger.debug.TickChanges;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

final class NearestChanges {
	private static final int LIMIT = 512;

	private TickChanges source = TickChanges.NONE;
	private BlockPos center = BlockPos.ZERO;
	private List<BlockPos> nearest = List.of();

	List<BlockPos> of(TickChanges changes, Vec3 camera) {
		BlockPos position = BlockPos.containing(camera);
		if (changes != this.source || !position.equals(this.center)) {
			this.source = changes;
			this.center = position;
			this.nearest = changes.positions().stream()
				.sorted(Comparator.comparingDouble(position::distSqr))
				.limit(LIMIT)
				.toList();
		}
		return this.nearest;
	}
}

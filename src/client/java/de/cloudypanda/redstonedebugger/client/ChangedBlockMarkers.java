package de.cloudypanda.redstonedebugger.client;

import de.cloudypanda.redstonedebugger.client.settings.DebuggerSettings;
import de.cloudypanda.redstonedebugger.client.settings.Toggle;
import de.cloudypanda.redstonedebugger.debug.DebugSnapshot;
import de.cloudypanda.redstonedebugger.debug.TickDebugger;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.CuboidGizmo;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.SimpleGizmoCollector;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

final class ChangedBlockMarkers {
	private static final int LIMIT = 512;
	private static final float STROKE_WIDTH = 3;

	private final DebuggerSettings settings;
	private final SimpleGizmoCollector collector = new SimpleGizmoCollector();
	private List<BlockPos> source = List.of();
	private BlockPos center = BlockPos.ZERO;
	private List<BlockPos> nearest = List.of();

	ChangedBlockMarkers(DebuggerSettings settings) {
		this.settings = settings;
	}

	void show(LevelRenderer renderer, ClientLevel level, Vec3 camera) {
		TickDebugger debugger = TickDebugger.current();
		if (debugger == null || !this.settings.shows(Toggle.MARKERS)) {
			return;
		}
		DebugSnapshot snapshot = debugger.snapshot();
		GizmoStyle style = GizmoStyle.stroke(this.settings.color().argb(), STROKE_WIDTH);
		List<BlockPos> marked = this.nearest(snapshot.changesIn(level.dimension()), BlockPos.containing(camera));
		for (BlockPos pos : marked) {
			this.collector.add(new CuboidGizmo(outline(level, pos), style, false)).setAlwaysOnTop();
		}
		renderer.addMainThreadGizmos(this.collector.drainGizmos());
	}

	private List<BlockPos> nearest(List<BlockPos> changes, BlockPos camera) {
		if (changes.size() <= LIMIT) {
			return changes;
		}
		if (changes != this.source || !camera.equals(this.center)) {
			this.source = changes;
			this.center = camera;
			this.nearest = changes.stream().sorted(Comparator.comparingDouble(camera::distSqr)).limit(LIMIT).toList();
		}
		return this.nearest;
	}

	private static AABB outline(ClientLevel level, BlockPos pos) {
		VoxelShape shape = level.getBlockState(pos).getShape(level, pos);
		return shape.isEmpty() ? new AABB(pos) : shape.bounds().move(pos);
	}
}

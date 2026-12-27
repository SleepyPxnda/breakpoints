package de.cloudypanda.redstonedebugger.client;

import de.cloudypanda.redstonedebugger.client.settings.DebuggerSettings;
import de.cloudypanda.redstonedebugger.client.settings.Toggle;
import de.cloudypanda.redstonedebugger.client.ui.Palette;
import de.cloudypanda.redstonedebugger.debug.DebugSnapshot;
import de.cloudypanda.redstonedebugger.debug.TickDebugger;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.CuboidGizmo;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.SimpleGizmoCollector;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class WorldMarkers {
	private static final float OUTLINE_WIDTH = 3;
	private static final float BREAKPOINT_EDGE_WIDTH = 1.5F;
	private static final float TINT = 0.45F;
	private static final double TINT_REACH = 0.005;

	private final DebuggerSettings settings;
	private final NearestChanges nearest = new NearestChanges();
	private final SimpleGizmoCollector collector = new SimpleGizmoCollector();

	WorldMarkers(DebuggerSettings settings) {
		this.settings = settings;
	}

	void show(LevelRenderer renderer, ClientLevel level, Vec3 camera) {
		TickDebugger debugger = TickDebugger.current();
		if (debugger == null) {
			return;
		}
		DebugSnapshot snapshot = debugger.snapshot();
		if (!snapshot.active()) {
			return;
		}
		int accent = this.settings.color().argb();
		if (this.settings.shows(Toggle.MARKERS)) {
			GizmoStyle outline = GizmoStyle.stroke(accent, OUTLINE_WIDTH);
			for (BlockPos pos : this.nearest.of(snapshot.changesIn(level.dimension()), camera)) {
				this.addOnTop(BlockBounds.outline(level, pos), outline);
			}
		}
		GizmoStyle tint = GizmoStyle.fill(ARGB.multiplyAlpha(accent, TINT));
		snapshot.triggeredIn(level.dimension()).forEach(pos -> this.collector.add(new CuboidGizmo(new AABB(pos).inflate(TINT_REACH), tint, false)));
		GizmoStyle breakpoint = GizmoStyle.strokeAndFill(Palette.ON_ACCENT, BREAKPOINT_EDGE_WIDTH, accent);
		snapshot.breakpointsIn(level.dimension()).forEach(pos -> this.addOnTop(BlockBounds.breakpoint(pos), breakpoint));
		renderer.addMainThreadGizmos(this.collector.drainGizmos());
	}

	private void addOnTop(AABB box, GizmoStyle style) {
		this.collector.add(new CuboidGizmo(box, style, false)).setAlwaysOnTop();
	}
}

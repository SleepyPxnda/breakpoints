package de.cloudypanda.redstonedebugger.client;

import de.cloudypanda.redstonedebugger.client.settings.DebuggerSettings;
import de.cloudypanda.redstonedebugger.client.settings.Toggle;
import de.cloudypanda.redstonedebugger.client.trace.Story;
import de.cloudypanda.redstonedebugger.client.trace.StoryStep;
import de.cloudypanda.redstonedebugger.client.trace.Trace;
import de.cloudypanda.redstonedebugger.client.ui.Palette;
import de.cloudypanda.redstonedebugger.debug.BlockChange;
import de.cloudypanda.redstonedebugger.debug.Breakpoint;
import de.cloudypanda.redstonedebugger.debug.DebugSnapshot;
import de.cloudypanda.redstonedebugger.debug.TickDebugger;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gizmos.ArrowGizmo;
import net.minecraft.gizmos.CuboidGizmo;
import net.minecraft.gizmos.Gizmo;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.LineGizmo;
import net.minecraft.gizmos.SimpleGizmoCollector;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class WorldMarkers {
	private static final float OUTLINE_WIDTH = 3;
	private static final float OTHER_OUTLINE_WIDTH = 1.5F;
	private static final float PATH_WIDTH = 5;
	private static final float PATH_EDGE_WIDTH = 2;
	private static final double PATH_EDGE_DISTANCE = 1.02;
	private static final int STEPS_AROUND_SELECTED = 128;
	private static final float BREAKPOINT_EDGE_WIDTH = 1.5F;
	private static final float TINT = 0.45F;
	private static final double TINT_REACH = 0.005;

	private final DebuggerSettings settings;
	private final Trace trace;
	private final NearestChanges nearest = new NearestChanges();
	private final SimpleGizmoCollector collector = new SimpleGizmoCollector();

	WorldMarkers(DebuggerSettings settings, Trace trace) {
		this.settings = settings;
		this.trace = trace;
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
		Set<GlobalPos> tinted = Set.of();
		if (this.settings.shows(Toggle.MARKERS)) {
			GizmoStyle outline = GizmoStyle.stroke(Palette.INK_MUTED, OTHER_OUTLINE_WIDTH);
			for (BlockPos pos : this.nearest.of(snapshot.changesIn(level.dimension()), camera)) {
				this.addOnTop(new CuboidGizmo(BlockBounds.outline(level, pos), outline, false));
			}
			this.showStory(level, camera);
			tinted = this.selectedPositions();
		}
		GizmoStyle tint = GizmoStyle.fill(ARGB.multiplyAlpha(accent, TINT));
		for (BlockPos pos : snapshot.triggeredIn(level.dimension())) {
			if (!tinted.contains(GlobalPos.of(level.dimension(), pos))) {
				this.collector.add(new CuboidGizmo(new AABB(pos).inflate(TINT_REACH), tint, false));
			}
		}
		GizmoStyle enabled = GizmoStyle.strokeAndFill(Palette.ON_ACCENT, BREAKPOINT_EDGE_WIDTH, accent);
		GizmoStyle disabled = GizmoStyle.strokeAndFill(Palette.ON_ACCENT, BREAKPOINT_EDGE_WIDTH, Palette.LINE_STRONG);
		for (Breakpoint breakpoint : snapshot.breakpointsIn(level.dimension())) {
			this.addOnTop(new CuboidGizmo(BlockBounds.breakpoint(breakpoint.pos()), breakpoint.enabled() ? enabled : disabled, false));
		}
		renderer.addMainThreadGizmos(this.collector.drainGizmos());
	}

	private Set<GlobalPos> selectedPositions() {
		Story story = this.trace.story();
		return story.isEmpty()
			? Set.of()
			: story.steps().get(this.trace.selected()).changes().stream().map(BlockChange::position).collect(Collectors.toUnmodifiableSet());
	}

	private void showStory(ClientLevel level, Vec3 camera) {
		Story story = this.trace.story();
		int selected = this.trace.selected();
		int from = Math.max(0, selected - STEPS_AROUND_SELECTED);
		int to = Math.min(story.steps().size(), selected + STEPS_AROUND_SELECTED + 1);
		BlockChange previous = null;
		for (int index = from; index < to; index++) {
			StoryStep step = story.steps().get(index);
			int color = index <= selected ? step.kind().argb() : Palette.LINE_STRONG;
			for (BlockChange change : step.changes()) {
				if (change.position().dimension() != level.dimension()) {
					continue;
				}
				AABB outline = BlockBounds.outline(level, change.pos());
				this.addOnTop(new CuboidGizmo(outline, GizmoStyle.stroke(color, OUTLINE_WIDTH), false));
				if (index == selected) {
					this.collector.add(new CuboidGizmo(outline.inflate(TINT_REACH), GizmoStyle.fill(ARGB.multiplyAlpha(color, TINT)), false));
				}
				if (previous != null && !previous.position().equals(change.position())) {
					Vec3 start = BlockBounds.outline(level, previous.pos()).getCenter();
					Vec3 end = outline.getCenter();
					this.addOnTop(new LineGizmo(behind(start, camera), behind(end, camera), Palette.ON_ACCENT, PATH_WIDTH + 2 * PATH_EDGE_WIDTH));
					this.addOnTop(change == step.first() ? new ArrowGizmo(start, end, color, PATH_WIDTH) : new LineGizmo(start, end, color, PATH_WIDTH));
				}
				previous = change;
			}
		}
	}

	private static Vec3 behind(Vec3 point, Vec3 camera) {
		return camera.lerp(point, PATH_EDGE_DISTANCE);
	}

	private void addOnTop(Gizmo gizmo) {
		this.collector.add(gizmo).setAlwaysOnTop();
	}
}

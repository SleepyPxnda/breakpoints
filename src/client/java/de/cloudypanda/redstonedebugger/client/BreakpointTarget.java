package de.cloudypanda.redstonedebugger.client;

import de.cloudypanda.redstonedebugger.debug.Breakpoint;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class BreakpointTarget {
	private static final double RANGE = 32;

	private BreakpointTarget() {
	}

	static Optional<GlobalPos> find(Minecraft client, List<Breakpoint> breakpoints) {
		ClientLevel level = client.level;
		Entity viewer = client.getCameraEntity();
		if (level == null || viewer == null) {
			return Optional.empty();
		}
		Vec3 eye = viewer.getEyePosition();
		Vec3 end = eye.add(viewer.getViewVector(1).scale(RANGE));
		BlockPos target = null;
		double closest = Double.MAX_VALUE;
		if (viewer.pick(RANGE, 1, false) instanceof BlockHitResult hit && hit.getType() != HitResult.Type.MISS) {
			target = hit.getBlockPos();
			closest = eye.distanceToSqr(hit.getLocation());
		}
		for (Breakpoint breakpoint : breakpoints) {
			Optional<Vec3> hit = BlockBounds.breakpointTarget(breakpoint.pos()).clip(eye, end);
			if (hit.isPresent() && eye.distanceToSqr(hit.get()) < closest) {
				target = breakpoint.pos();
				closest = eye.distanceToSqr(hit.get());
			}
		}
		return Optional.ofNullable(target).map(pos -> GlobalPos.of(level.dimension(), pos));
	}
}

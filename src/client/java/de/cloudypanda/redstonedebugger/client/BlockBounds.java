package de.cloudypanda.redstonedebugger.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

final class BlockBounds {
	private static final double BREAKPOINT_SIZE = 0.25;
	private static final double BREAKPOINT_TARGET_SIZE = 0.4;

	private BlockBounds() {
	}

	static AABB outline(ClientLevel level, BlockPos pos) {
		VoxelShape shape = level.getBlockState(pos).getShape(level, pos);
		return shape.isEmpty() ? new AABB(pos) : shape.bounds().move(pos);
	}

	static AABB breakpoint(BlockPos pos) {
		return centered(pos, BREAKPOINT_SIZE);
	}

	static AABB breakpointTarget(BlockPos pos) {
		return centered(pos, BREAKPOINT_TARGET_SIZE);
	}

	private static AABB centered(BlockPos pos, double size) {
		return AABB.ofSize(Vec3.atCenterOf(pos), size, size, size);
	}
}

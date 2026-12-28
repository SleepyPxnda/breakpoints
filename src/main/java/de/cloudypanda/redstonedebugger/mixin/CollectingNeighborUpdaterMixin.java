package de.cloudypanda.redstonedebugger.mixin;

import de.cloudypanda.redstonedebugger.debug.CauseTracer;
import de.cloudypanda.redstonedebugger.debug.OriginHolder;
import de.cloudypanda.redstonedebugger.debug.TickDebugger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.redstone.CollectingNeighborUpdater;
import net.minecraft.world.level.redstone.Orientation;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CollectingNeighborUpdater.class)
abstract class CollectingNeighborUpdaterMixin {
	@Unique
	private @Nullable BlockPos redstoneDebugger$source;

	@Inject(method = "shapeUpdate", at = @At("HEAD"))
	private void redstoneDebugger$rememberChangedNeighbor(
		Direction direction,
		BlockState neighborState,
		BlockPos pos,
		BlockPos neighborPos,
		int updateFlags,
		int updateLimit,
		CallbackInfo callback
	) {
		this.redstoneDebugger$source = neighborPos;
	}

	@Inject(method = "updateNeighborsAtExceptFromFacing", at = @At("HEAD"))
	private void redstoneDebugger$rememberSource(
		BlockPos pos,
		Block block,
		@Nullable Direction skipDirection,
		@Nullable Orientation orientation,
		CallbackInfo callback
	) {
		this.redstoneDebugger$source = pos;
	}

	@Inject(
		method = "neighborChanged(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;Lnet/minecraft/world/level/redstone/Orientation;)V",
		at = @At("HEAD")
	)
	private void redstoneDebugger$rememberDirection(BlockPos pos, Block block, @Nullable Orientation orientation, CallbackInfo callback) {
		this.redstoneDebugger$source = redstoneDebugger$sourceOf(pos, orientation);
	}

	@Inject(
		method = "neighborChanged(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/Block;Lnet/minecraft/world/level/redstone/Orientation;Z)V",
		at = @At("HEAD")
	)
	private void redstoneDebugger$rememberDirectionOfState(
		BlockState state,
		BlockPos pos,
		Block block,
		@Nullable Orientation orientation,
		boolean movedByPiston,
		CallbackInfo callback
	) {
		this.redstoneDebugger$source = redstoneDebugger$sourceOf(pos, orientation);
	}

	@Inject(method = "addAndRun", at = @At("HEAD"))
	private void redstoneDebugger$rememberOrigin(BlockPos pos, @Coerce Object update, CallbackInfo callback) {
		BlockPos source = this.redstoneDebugger$source;
		this.redstoneDebugger$source = null;
		CauseTracer tracer = TickDebugger.tracer();
		if (tracer != null) {
			((OriginHolder) update).redstoneDebugger$setOrigin(tracer.originOfUpdate(source));
		}
	}

	@Unique
	private static @Nullable BlockPos redstoneDebugger$sourceOf(BlockPos pos, @Nullable Orientation orientation) {
		return orientation == null ? null : pos.relative(orientation.getFront().getOpposite());
	}
}

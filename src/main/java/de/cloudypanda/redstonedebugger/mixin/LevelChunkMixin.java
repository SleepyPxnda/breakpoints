package de.cloudypanda.redstonedebugger.mixin;

import de.cloudypanda.redstonedebugger.debug.TickDebugger;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
abstract class LevelChunkMixin {
	@Inject(method = "setBlockState", at = @At("HEAD"))
	private void redstoneDebugger$observeBlockChange(BlockPos pos, BlockState state, int flags, CallbackInfoReturnable<BlockState> callback) {
		LevelChunk chunk = (LevelChunk) (Object) this;
		if (chunk.getLevel() instanceof ServerLevel) {
			TickDebugger debugger = TickDebugger.current();
			if (debugger != null) {
				debugger.beforeBlockChange(chunk, pos, state);
			}
		}
	}

	@Inject(method = "postProcessGeneration", at = @At("HEAD"))
	private void redstoneDebugger$beginFinishingChunk(ServerLevel level, CallbackInfo callback) {
		TickDebugger debugger = TickDebugger.current();
		if (debugger != null) {
			debugger.setFinishingChunk(true);
		}
	}

	@Inject(method = "postProcessGeneration", at = @At("RETURN"))
	private void redstoneDebugger$endFinishingChunk(ServerLevel level, CallbackInfo callback) {
		TickDebugger debugger = TickDebugger.current();
		if (debugger != null) {
			debugger.setFinishingChunk(false);
		}
	}
}

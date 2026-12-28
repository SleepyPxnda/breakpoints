package de.cloudypanda.redstonedebugger.mixin;

import de.cloudypanda.redstonedebugger.debug.CauseTracer;
import de.cloudypanda.redstonedebugger.debug.OriginHolder;
import de.cloudypanda.redstonedebugger.debug.TickDebugger;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockEventData;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlockEventData.class)
abstract class BlockEventDataMixin {
	@Inject(method = "<init>", at = @At("TAIL"))
	private void redstoneDebugger$rememberOrigin(BlockPos pos, Block block, int paramA, int paramB, CallbackInfo callback) {
		CauseTracer tracer = TickDebugger.tracer();
		if (tracer != null) {
			((OriginHolder) this).redstoneDebugger$setOrigin(tracer.originAt(pos));
		}
	}
}

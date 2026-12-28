package de.cloudypanda.redstonedebugger.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import de.cloudypanda.redstonedebugger.debug.CauseTracer;
import de.cloudypanda.redstonedebugger.debug.TickDebugger;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TickingBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Level.class)
abstract class LevelMixin {
	@Inject(
		method = "tickBlockEntities",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/TickingBlockEntity;tick()V")
	)
	private void redstoneDebugger$beginBlockEntity(CallbackInfo callback, @Local TickingBlockEntity ticker) {
		CauseTracer tracer = TickDebugger.tracer();
		if (tracer != null && (Object) this instanceof ServerLevel level) {
			tracer.enterBlockEntity(level, ticker.getPos());
		}
	}

	@Inject(
		method = "tickBlockEntities",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/entity/TickingBlockEntity;tick()V", shift = At.Shift.AFTER)
	)
	private void redstoneDebugger$endBlockEntity(CallbackInfo callback) {
		CauseTracer tracer = TickDebugger.tracer();
		if (tracer != null && (Object) this instanceof ServerLevel) {
			tracer.exit();
		}
	}
}

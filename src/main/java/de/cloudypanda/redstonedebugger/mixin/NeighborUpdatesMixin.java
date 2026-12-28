package de.cloudypanda.redstonedebugger.mixin;

import de.cloudypanda.redstonedebugger.debug.Cause;
import de.cloudypanda.redstonedebugger.debug.CauseTracer;
import de.cloudypanda.redstonedebugger.debug.OriginHolder;
import de.cloudypanda.redstonedebugger.debug.TickDebugger;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = {
	"net.minecraft.world.level.redstone.CollectingNeighborUpdater$FullNeighborUpdate",
	"net.minecraft.world.level.redstone.CollectingNeighborUpdater$MultiNeighborUpdate",
	"net.minecraft.world.level.redstone.CollectingNeighborUpdater$ShapeUpdate",
	"net.minecraft.world.level.redstone.CollectingNeighborUpdater$SimpleNeighborUpdate"
})
abstract class NeighborUpdatesMixin {
	@Inject(method = "runNext", at = @At("HEAD"))
	private void redstoneDebugger$beginUpdate(Level level, CallbackInfoReturnable<Boolean> callback) {
		CauseTracer tracer = TickDebugger.tracer();
		if (tracer != null) {
			tracer.enter(Cause.Kind.NEIGHBOR_UPDATE, ((OriginHolder) this).redstoneDebugger$origin());
		}
	}

	@Inject(method = "runNext", at = @At("RETURN"))
	private void redstoneDebugger$endUpdate(Level level, CallbackInfoReturnable<Boolean> callback) {
		CauseTracer tracer = TickDebugger.tracer();
		if (tracer != null) {
			tracer.exit();
		}
	}
}

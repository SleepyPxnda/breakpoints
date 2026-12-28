package de.cloudypanda.redstonedebugger.mixin;

import de.cloudypanda.redstonedebugger.debug.CauseTracer;
import de.cloudypanda.redstonedebugger.debug.TickDebugger;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
	@Inject(method = "doTick", at = @At("HEAD"))
	private void redstoneDebugger$beginPlayer(CallbackInfo callback) {
		CauseTracer tracer = TickDebugger.tracer();
		if (tracer != null) {
			tracer.enterEntity((ServerPlayer) (Object) this);
		}
	}

	@Inject(method = "doTick", at = @At("RETURN"))
	private void redstoneDebugger$endPlayer(CallbackInfo callback) {
		CauseTracer tracer = TickDebugger.tracer();
		if (tracer != null) {
			tracer.exit();
		}
	}
}

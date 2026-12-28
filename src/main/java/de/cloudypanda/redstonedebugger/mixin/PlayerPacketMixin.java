package de.cloudypanda.redstonedebugger.mixin;

import de.cloudypanda.redstonedebugger.debug.CauseTracer;
import de.cloudypanda.redstonedebugger.debug.TickDebugger;
import net.minecraft.network.PacketListener;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.network.PacketProcessor$ListenerAndPacket")
abstract class PlayerPacketMixin {
	@Shadow
	@Final
	private PacketListener listener;

	@Inject(method = "handle", at = @At("HEAD"))
	private void redstoneDebugger$beginPacket(CallbackInfo callback) {
		CauseTracer tracer = TickDebugger.tracer();
		if (tracer != null && this.listener instanceof ServerGamePacketListenerImpl connection) {
			tracer.enterEntity(connection.player);
		}
	}

	@Inject(method = "handle", at = @At("RETURN"))
	private void redstoneDebugger$endPacket(CallbackInfo callback) {
		CauseTracer tracer = TickDebugger.tracer();
		if (tracer != null && this.listener instanceof ServerGamePacketListenerImpl) {
			tracer.exit();
		}
	}
}

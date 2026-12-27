package de.cloudypanda.redstonedebugger.mixin;

import de.cloudypanda.redstonedebugger.debug.TickDebugger;
import java.util.function.BooleanSupplier;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftServer.class)
abstract class MinecraftServerMixin {
	@Inject(method = "tickServer", at = @At("HEAD"))
	private void redstoneDebugger$beforeTick(BooleanSupplier haveTime, CallbackInfo callback) {
		TickDebugger debugger = TickDebugger.current();
		if (debugger != null) {
			debugger.beforeTick();
		}
	}
}

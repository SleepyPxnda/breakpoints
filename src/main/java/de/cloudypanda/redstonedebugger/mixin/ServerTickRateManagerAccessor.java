package de.cloudypanda.redstonedebugger.mixin;

import net.minecraft.server.ServerTickRateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ServerTickRateManager.class)
public interface ServerTickRateManagerAccessor {
	@Accessor("previousIsFrozen")
	boolean redstoneDebugger$frozenBeforeSprint();
}

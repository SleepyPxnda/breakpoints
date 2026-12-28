package de.cloudypanda.redstonedebugger.mixin;

import de.cloudypanda.redstonedebugger.debug.Origin;
import de.cloudypanda.redstonedebugger.debug.OriginHolder;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(targets = {
	"net.minecraft.world.ticks.ScheduledTick",
	"net.minecraft.world.level.BlockEventData",
	"net.minecraft.world.level.redstone.CollectingNeighborUpdater$FullNeighborUpdate",
	"net.minecraft.world.level.redstone.CollectingNeighborUpdater$MultiNeighborUpdate",
	"net.minecraft.world.level.redstone.CollectingNeighborUpdater$ShapeUpdate",
	"net.minecraft.world.level.redstone.CollectingNeighborUpdater$SimpleNeighborUpdate"
})
abstract class OriginHolderMixin implements OriginHolder {
	@Unique
	private @Nullable Origin redstoneDebugger$origin;

	@Override
	public @Nullable Origin redstoneDebugger$origin() {
		return this.redstoneDebugger$origin;
	}

	@Override
	public void redstoneDebugger$setOrigin(Origin origin) {
		this.redstoneDebugger$origin = origin;
	}
}

package de.cloudypanda.redstonedebugger.mixin;

import de.cloudypanda.redstonedebugger.debug.CauseTracer;
import de.cloudypanda.redstonedebugger.debug.OriginHolder;
import de.cloudypanda.redstonedebugger.debug.TickDebugger;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockEventData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
	@Inject(method = "tickBlock", at = @At("HEAD"))
	private void redstoneDebugger$runScheduledTick(BlockPos pos, Block type, CallbackInfo callback) {
		CauseTracer tracer = TickDebugger.tracer();
		if (tracer != null) {
			tracer.runningTickOf((ServerLevel) (Object) this, pos);
		}
	}

	@Inject(method = "doBlockEvent", at = @At("HEAD"))
	private void redstoneDebugger$beginBlockEvent(BlockEventData eventData, CallbackInfoReturnable<Boolean> callback) {
		CauseTracer tracer = TickDebugger.tracer();
		if (tracer != null) {
			tracer.enterBlockEvent((ServerLevel) (Object) this, eventData.pos(), ((OriginHolder) (Object) eventData).redstoneDebugger$origin());
		}
	}

	@Inject(method = "doBlockEvent", at = @At("RETURN"))
	private void redstoneDebugger$endBlockEvent(BlockEventData eventData, CallbackInfoReturnable<Boolean> callback) {
		redstoneDebugger$exit();
	}

	@Inject(method = "tickNonPassenger", at = @At("HEAD"))
	private void redstoneDebugger$beginEntity(Entity entity, CallbackInfo callback) {
		redstoneDebugger$enter(entity);
	}

	@Inject(method = "tickNonPassenger", at = @At("RETURN"))
	private void redstoneDebugger$endEntity(Entity entity, CallbackInfo callback) {
		redstoneDebugger$exit();
	}

	@Inject(method = "tickPassenger", at = @At("HEAD"))
	private void redstoneDebugger$beginPassenger(Entity vehicle, Entity entity, CallbackInfo callback) {
		redstoneDebugger$enter(entity);
	}

	@Inject(method = "tickPassenger", at = @At("RETURN"))
	private void redstoneDebugger$endPassenger(Entity vehicle, Entity entity, CallbackInfo callback) {
		redstoneDebugger$exit();
	}

	@Inject(method = "tickChunk", at = @At("HEAD"))
	private void redstoneDebugger$beginRandomTicks(LevelChunk chunk, int tickSpeed, CallbackInfo callback) {
		CauseTracer tracer = TickDebugger.tracer();
		if (tracer != null) {
			tracer.enterRandomTicks();
		}
	}

	@Inject(method = "tickChunk", at = @At("RETURN"))
	private void redstoneDebugger$endRandomTicks(LevelChunk chunk, int tickSpeed, CallbackInfo callback) {
		redstoneDebugger$exit();
	}

	@Unique
	private static void redstoneDebugger$enter(Entity entity) {
		CauseTracer tracer = TickDebugger.tracer();
		if (tracer != null) {
			tracer.enterEntity(entity);
		}
	}

	@Unique
	private static void redstoneDebugger$exit() {
		CauseTracer tracer = TickDebugger.tracer();
		if (tracer != null) {
			tracer.exit();
		}
	}
}

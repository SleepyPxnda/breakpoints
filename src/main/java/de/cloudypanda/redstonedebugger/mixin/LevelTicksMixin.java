package de.cloudypanda.redstonedebugger.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import de.cloudypanda.redstonedebugger.debug.Cause;
import de.cloudypanda.redstonedebugger.debug.CauseTracer;
import de.cloudypanda.redstonedebugger.debug.OriginHolder;
import de.cloudypanda.redstonedebugger.debug.TickDebugger;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.ticks.LevelTicks;
import net.minecraft.world.ticks.ScheduledTick;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelTicks.class)
abstract class LevelTicksMixin<T> {
	@Inject(method = "schedule", at = @At("HEAD"))
	private void redstoneDebugger$rememberOrigin(ScheduledTick<T> tick, CallbackInfo callback) {
		CauseTracer tracer = TickDebugger.tracer();
		if (tracer != null) {
			((OriginHolder) (Object) tick).redstoneDebugger$setOrigin(tracer.originAt(tick.pos()));
		}
	}

	@Inject(
		method = "runCollectedTicks",
		at = @At(value = "INVOKE", target = "Ljava/util/function/BiConsumer;accept(Ljava/lang/Object;Ljava/lang/Object;)V")
	)
	private void redstoneDebugger$beginTick(BiConsumer<BlockPos, T> output, CallbackInfo callback, @Local ScheduledTick<T> tick) {
		CauseTracer tracer = TickDebugger.tracer();
		if (tracer != null) {
			tracer.enter(Cause.Kind.SCHEDULED_TICK, ((OriginHolder) (Object) tick).redstoneDebugger$origin());
		}
	}

	@Inject(
		method = "runCollectedTicks",
		at = @At(value = "INVOKE", target = "Ljava/util/function/BiConsumer;accept(Ljava/lang/Object;Ljava/lang/Object;)V", shift = At.Shift.AFTER)
	)
	private void redstoneDebugger$endTick(BiConsumer<BlockPos, T> output, CallbackInfo callback) {
		CauseTracer tracer = TickDebugger.tracer();
		if (tracer != null) {
			tracer.exit();
		}
	}
}

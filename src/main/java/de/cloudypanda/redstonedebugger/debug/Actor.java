package de.cloudypanda.redstonedebugger.debug;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

public record Actor(Kind kind, @Nullable BlockPos pos, @Nullable Component name) {
	public enum Kind {
		PLAYER,
		ENTITY,
		BLOCK,
		RANDOM_TICK,
		OTHER
	}

	static final Actor OTHER = new Actor(Kind.OTHER, null, null);
	static final Actor RANDOM_TICK = new Actor(Kind.RANDOM_TICK, null, null);

	static Actor of(Entity entity) {
		return new Actor(entity instanceof Player ? Kind.PLAYER : Kind.ENTITY, entity.blockPosition(), entity.getName());
	}

	static Actor block(Level level, BlockPos pos) {
		return new Actor(Kind.BLOCK, pos.immutable(), level.getBlockState(pos).getBlock().getName());
	}
}

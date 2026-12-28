package de.cloudypanda.redstonedebugger.client.ui;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

public final class PlaceText {
	private PlaceText() {
	}

	public static Component coordinates(BlockPos pos) {
		return Component.literal((pos.getX() + " " + pos.getY() + " " + pos.getZ()).replace('-', '−'));
	}

	public static Component dimension(ResourceKey<Level> dimension) {
		Identifier id = dimension.identifier();
		return Component.translatableWithFallback("breakpoints.dimension." + id.toLanguageKey(), id.toString());
	}
}

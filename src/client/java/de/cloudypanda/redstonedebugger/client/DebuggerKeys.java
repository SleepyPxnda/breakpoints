package de.cloudypanda.redstonedebugger.client;

import com.mojang.blaze3d.platform.InputConstants;
import de.cloudypanda.redstonedebugger.RedstoneDebugger;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;

public record DebuggerKeys(
	KeyMapping breakpoint,
	KeyMapping toggle,
	KeyMapping evaluate,
	KeyMapping step,
	KeyMapping pause,
	KeyMapping settings,
	KeyMapping previous,
	KeyMapping next,
	KeyMapping history,
	KeyMapping list
) {
	public static DebuggerKeys register() {
		KeyMapping.Category category = KeyMapping.Category.register(RedstoneDebugger.id("main"));
		return new DebuggerKeys(
			register("breakpoint", InputConstants.KEY_F6, category),
			register("toggle", InputConstants.KEY_F7, category),
			register("evaluate", InputConstants.KEY_B, category),
			register("step", InputConstants.KEY_F8, category),
			register("pause", InputConstants.KEY_F9, category),
			register("settings", InputConstants.KEY_F10, category),
			register("previous", InputConstants.KEY_LEFT, category),
			register("next", InputConstants.KEY_RIGHT, category),
			register("history", InputConstants.KEY_H, category),
			register("list", InputConstants.KEY_K, category)
		);
	}

	private static KeyMapping register(String name, int key, KeyMapping.Category category) {
		return KeyMappingHelper.registerKeyMapping(new KeyMapping("key.breakpoints." + name, key, category));
	}
}

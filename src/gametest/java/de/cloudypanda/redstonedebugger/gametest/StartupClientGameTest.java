package de.cloudypanda.redstonedebugger.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

@SuppressWarnings("UnstableApiUsage")
public final class StartupClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		ModContainer mod = FabricLoader.getInstance().getModContainer("breakpoints").orElseThrow();
		DebuggerControls.checkEquals("Breakpoints", mod.getMetadata().getName(), "Name of the mod");
		String icon = mod.getMetadata().getIconPath(64).orElseThrow(() -> new AssertionError("The mod should have an icon"));
		DebuggerControls.check(mod.findPath(icon).isPresent(), "The icon should be part of the mod");
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			singleplayer.getConnection().waitForChunksRender();
			context.takeScreenshot("singleplayer-world");
		}
	}
}

package de.cloudypanda.redstonedebugger.gametest;

import de.cloudypanda.redstonedebugger.debug.BlockChange;
import de.cloudypanda.redstonedebugger.debug.DebugMode;
import de.cloudypanda.redstonedebugger.debug.DebugSnapshot;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;

@SuppressWarnings("UnstableApiUsage")
public final class EditModeClientGameTest implements FabricClientGameTest {
	private static final BlockPos MARKED = new BlockPos(16, -57, 16);
	private static final BlockPos STAND = MARKED.offset(1, 1, 5);

	@Override
	public void runTest(ClientGameTestContext context) {
		context.getInput().resizeWindow(1280, 720);
		DebuggerControls controls = new DebuggerControls(context);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			server.runOnServer(running -> prepare(running.overworld()));
			context.waitTicks(10);
			context.getInput().lookAt(MARKED);
			world.getConnection().waitForChunksRender();

			controls.evaluate();
			expectMode(controls, DebugMode.OFF, "Evaluating should not start while Breakpoints is closed");
			controls.toggle();
			expectMode(controls, DebugMode.EDIT, "Breakpoints should open in edit mode");
			buildsWithoutPausing(context, controls, server);
			evaluatesFromTheStart(context, controls, server);
			returnsToEditing(controls, server);
			closesWhileEvaluating(context, controls, server);
			keepsAnEarlierFreeze(controls, server);
		}
	}

	private static void buildsWithoutPausing(ClientGameTestContext context, DebuggerControls controls, TestServerContext server) {
		controls.breakpoint();
		DebuggerControls.checkEquals(List.of(GlobalPos.of(Level.OVERWORLD, MARKED)), controls.snapshot().breakpoints(), "Breakpoints set in edit mode");
		change(context, server, Blocks.GOLD_BLOCK);
		controls.pauseOrResume();
		controls.step();
		DebugSnapshot editing = controls.snapshot();
		DebuggerControls.check(!editing.paused() && !frozen(server), "Nothing should pause the world in edit mode");
		DebuggerControls.check(editing.triggered().isEmpty(), "Breakpoints should not trigger in edit mode");
		context.takeScreenshot("edit-mode");
	}

	private static void evaluatesFromTheStart(ClientGameTestContext context, DebuggerControls controls, TestServerContext server) {
		controls.evaluate();
		expectMode(controls, DebugMode.EVALUATE, "Evaluating should start from edit mode");
		DebuggerControls.check(!frozen(server), "Starting should not pause the world");
		context.takeScreenshot("evaluate-mode-running");
		change(context, server, Blocks.IRON_BLOCK);
		DebugSnapshot hit = controls.snapshot();
		DebuggerControls.check(hit.paused() && frozen(server), "The breakpoint should pause the world while evaluating");
		DebuggerControls.checkEquals(1, hit.triggered().size(), "Triggered breakpoints");
		List<BlockChange> changes = hit.history().changes().stream().filter(change -> change.pos().equals(MARKED)).toList();
		DebuggerControls.checkEquals(1, changes.size(), "Recorded changes since the start");
		DebuggerControls.check(changes.getFirst().before().is(Blocks.GOLD_BLOCK), "Changes from edit mode should not be recorded");
		context.takeScreenshot("evaluate-mode-paused");
	}

	private static void returnsToEditing(DebuggerControls controls, TestServerContext server) {
		controls.evaluate();
		expectMode(controls, DebugMode.EDIT, "Stopping should return to edit mode");
		DebugSnapshot editing = controls.snapshot();
		DebuggerControls.check(!editing.paused() && !frozen(server), "Stopping in the pause should resume the world");
		DebuggerControls.check(editing.history().isEmpty(), "Stopping should discard the recording");
		DebuggerControls.checkEquals(1, editing.breakpoints().size(), "Breakpoints after stopping");
	}

	private static void closesWhileEvaluating(ClientGameTestContext context, DebuggerControls controls, TestServerContext server) {
		controls.evaluate();
		change(context, server, Blocks.GOLD_BLOCK);
		DebugSnapshot hit = controls.snapshot();
		DebuggerControls.check(hit.paused(), "The breakpoint should pause the second evaluation");
		DebuggerControls.checkEquals(
			1L,
			hit.history().changes().stream().filter(change -> change.pos().equals(MARKED)).count(),
			"Recorded changes in the second evaluation"
		);
		controls.toggle();
		expectMode(controls, DebugMode.OFF, "Closing should end the evaluation, too");
		DebuggerControls.check(!frozen(server), "Closing in the pause should resume the world");
	}

	private static void keepsAnEarlierFreeze(DebuggerControls controls, TestServerContext server) {
		controls.toggle();
		server.runCommand("tick freeze");
		controls.evaluate();
		DebuggerControls.check(controls.snapshot().paused(), "An earlier freeze should be shown as paused");
		controls.evaluate();
		expectMode(controls, DebugMode.EDIT, "Stopping should return to edit mode");
		DebuggerControls.check(frozen(server), "An earlier freeze should outlast the evaluation");
		controls.toggle();
		DebuggerControls.check(frozen(server), "An earlier freeze should outlast edit mode");
		server.runCommand("tick unfreeze");
	}

	private static void change(ClientGameTestContext context, TestServerContext server, Block block) {
		server.runOnServer(running -> running.overworld().setBlockAndUpdate(MARKED, block.defaultBlockState()));
		context.waitTicks(5);
	}

	private static void prepare(ServerLevel level) {
		level.getGameRules().set(GameRules.RANDOM_TICK_SPEED, 0, level.getServer());
		level.setBlockAndUpdate(MARKED, Blocks.STONE.defaultBlockState());
		level.setBlockAndUpdate(STAND.below(), Blocks.SMOOTH_STONE.defaultBlockState());
		level.getServer().getPlayerList().getPlayers().forEach(player -> {
			player.setGameMode(GameType.CREATIVE);
			player.teleportTo(STAND.getX() + 0.5, STAND.getY(), STAND.getZ() + 0.5);
		});
	}

	private static void expectMode(DebuggerControls controls, DebugMode mode, String message) {
		DebuggerControls.checkEquals(mode, controls.snapshot().mode(), message);
	}

	private static boolean frozen(TestServerContext server) {
		return server.computeOnServer(running -> running.tickRateManager().isFrozen());
	}
}

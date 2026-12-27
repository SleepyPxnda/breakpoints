package de.cloudypanda.redstonedebugger.gametest;

import de.cloudypanda.redstonedebugger.debug.DebugSnapshot;
import de.cloudypanda.redstonedebugger.debug.TickDebugger;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.gamerules.GameRules;

@SuppressWarnings("UnstableApiUsage")
public final class DebugModeClientGameTest implements FabricClientGameTest {
	private static final BlockPos REPEATER = new BlockPos(16, -50, 16);
	private static final BlockPos WIRE = REPEATER.south();
	private static final BlockPos LAMP = WIRE.south();
	private static final BlockPos FLICKERING = REPEATER.east(4);
	private static final int LONG_SPRINT = 1_000_000;

	private boolean flickers;

	@Override
	public void runTest(ClientGameTestContext context) {
		ServerTickEvents.END_LEVEL_TICK.register(this::flicker);
		DebuggerControls controls = new DebuggerControls(context);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			TestServerContext server = world.getServer();
			server.runOnServer(running -> running.overworld().getGameRules().set(GameRules.RANDOM_TICK_SPEED, 0, running));

			ignoresKeysWhileOff(controls, server);
			this.stepRunsExactlyOneTick(controls, server);
			stoppingResumes(controls, server);
			keepsAnEarlierFreeze(controls, server);
			resumingEndsAnEarlierFreeze(controls, server);
			stoppingInASprintResumes(controls, server);
			keepsAFreezeFromBeforeASprint(context, controls, server);
			followsTheTickCommand(context, controls, server);
		}
		DebuggerControls.check(TickDebugger.current() == null, "Leaving the world should end the debugger");
	}

	private static void ignoresKeysWhileOff(DebuggerControls controls, TestServerContext server) {
		controls.pauseOrResume();
		controls.step();
		DebuggerControls.check(!frozen(server), "Pausing should do nothing while the debugger is off");
		controls.toggle();
		DebuggerControls.check(controls.snapshot().active(), "The debugger should be active");
		DebuggerControls.check(!frozen(server), "Starting should not pause the world");
		long before = gameTime(server);
		controls.step();
		DebuggerControls.check(gameTime(server) > before && !frozen(server), "Stepping should do nothing while the world runs");
	}

	private void stepRunsExactlyOneTick(DebuggerControls controls, TestServerContext server) {
		controls.pauseOrResume();
		DebuggerControls.check(!controls.snapshot().intervened(), "Nothing was changed in the pause yet");
		server.runOnServer(running -> buildRepeater(running.overworld()));
		long start = gameTime(server);

		this.flickers = true;
		controls.step();
		DebugSnapshot first = controls.snapshot();
		DebuggerControls.checkEquals(start + 1, gameTime(server), "Game time after one step");
		DebuggerControls.checkEquals(start + 1, first.tick(), "Shown tick");
		DebuggerControls.checkEquals(Set.of(FLICKERING), Set.copyOf(first.changesIn(Level.OVERWORLD).positions()), "Changes in the first step");
		DebuggerControls.check(first.intervened(), "Placing blocks in the pause should be reported");
		this.flickers = false;

		controls.step();
		DebugSnapshot second = controls.snapshot();
		DebuggerControls.checkEquals(start + 2, gameTime(server), "Game time after two steps");
		DebuggerControls.checkEquals(2, second.steps(), "Counted steps");
		DebuggerControls.checkEquals(Set.of(REPEATER, WIRE, LAMP), Set.copyOf(second.changesIn(Level.OVERWORLD).positions()), "Changes in the second step");

		controls.pauseOrResume();
		DebugSnapshot resumed = controls.snapshot();
		DebuggerControls.check(resumed.changes().isEmpty() && !resumed.intervened(), "Resuming should clear markers and the warning");
	}

	private static void stoppingResumes(DebuggerControls controls, TestServerContext server) {
		controls.pauseOrResume();
		DebuggerControls.check(frozen(server), "The world should be paused");
		controls.toggle();
		DebuggerControls.check(!frozen(server), "Stopping in the pause should resume the world");
		DebuggerControls.check(!controls.snapshot().active(), "The debugger should be off");
	}

	private static void keepsAnEarlierFreeze(DebuggerControls controls, TestServerContext server) {
		server.runCommand("tick freeze");
		controls.toggle();
		DebuggerControls.check(controls.snapshot().paused(), "An earlier freeze should be shown as paused");
		controls.toggle();
		DebuggerControls.check(frozen(server), "An earlier freeze should outlast the debugger");
		server.runCommand("tick unfreeze");
	}

	private static void resumingEndsAnEarlierFreeze(DebuggerControls controls, TestServerContext server) {
		server.runCommand("tick freeze");
		controls.toggle();
		controls.pauseOrResume();
		controls.pauseOrResume();
		DebuggerControls.check(frozen(server), "The world should be paused again");
		controls.toggle();
		DebuggerControls.check(!frozen(server), "Stopping should resume a world the debugger paused itself");
	}

	private static void stoppingInASprintResumes(DebuggerControls controls, TestServerContext server) {
		controls.toggle();
		controls.pauseOrResume();
		server.runCommand("tick sprint " + LONG_SPRINT);
		DebuggerControls.check(sprinting(server), "The sprint should run");
		controls.toggle();
		DebuggerControls.check(!sprinting(server) && !frozen(server), "Stopping in a sprint should not freeze the world again");
	}

	private static void keepsAFreezeFromBeforeASprint(ClientGameTestContext context, DebuggerControls controls, TestServerContext server) {
		server.runCommand("tick freeze");
		server.runCommand("tick sprint " + LONG_SPRINT);
		controls.toggle();
		DebuggerControls.check(sprinting(server), "Starting should not end the sprint");
		server.runCommand("tick sprint stop");
		context.waitTicks(2);
		DebuggerControls.check(controls.snapshot().paused(), "The world should be frozen after the sprint");
		controls.toggle();
		DebuggerControls.check(frozen(server), "A freeze from before the sprint should outlast the debugger");
		server.runCommand("tick unfreeze");
	}

	private static void followsTheTickCommand(ClientGameTestContext context, DebuggerControls controls, TestServerContext server) {
		controls.toggle();
		server.runCommand("tick freeze");
		context.waitTicks(2);
		DebuggerControls.check(controls.snapshot().paused(), "The panel should follow /tick freeze");
		server.runCommand("tick step 3");
		context.waitTicks(6);
		DebuggerControls.checkEquals(3, controls.snapshot().steps(), "Steps run by /tick step");
		server.runCommand("tick unfreeze");
		context.waitTicks(2);
		DebuggerControls.check(!controls.snapshot().paused(), "The panel should follow /tick unfreeze");
	}

	private static void buildRepeater(ServerLevel level) {
		level.setBlockAndUpdate(REPEATER.below(), Blocks.STONE.defaultBlockState());
		level.setBlockAndUpdate(WIRE.below(), Blocks.STONE.defaultBlockState());
		level.setBlockAndUpdate(LAMP, Blocks.REDSTONE_LAMP.defaultBlockState());
		level.setBlockAndUpdate(WIRE, Blocks.REDSTONE_WIRE.defaultBlockState());
		level.setBlockAndUpdate(REPEATER, Blocks.REPEATER.defaultBlockState().setValue(RepeaterBlock.FACING, Direction.NORTH));
		level.setBlockAndUpdate(REPEATER.north(), Blocks.REDSTONE_BLOCK.defaultBlockState());
	}

	private void flicker(ServerLevel level) {
		if (this.flickers && level.dimension() == Level.OVERWORLD && level.tickRateManager().runsNormally()) {
			level.setBlockAndUpdate(FLICKERING, Blocks.STONE.defaultBlockState());
			level.setBlockAndUpdate(FLICKERING, Blocks.AIR.defaultBlockState());
		}
	}

	private static boolean frozen(TestServerContext server) {
		return server.computeOnServer(running -> running.tickRateManager().isFrozen());
	}

	private static boolean sprinting(TestServerContext server) {
		return server.computeOnServer(running -> running.tickRateManager().isSprinting());
	}

	private static long gameTime(TestServerContext server) {
		return server.computeOnServer(running -> running.overworld().getGameTime());
	}
}

package de.cloudypanda.redstonedebugger.gametest;

import de.cloudypanda.redstonedebugger.debug.BlockChange;
import de.cloudypanda.redstonedebugger.debug.DebugSnapshot;
import it.unimi.dsi.fastutil.shorts.ShortList;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.gamerules.GameRules;

@SuppressWarnings("UnstableApiUsage")
public final class BreakpointClientGameTest implements FabricClientGameTest {
	private static final BlockPos SWITCH = new BlockPos(16, -57, 16);
	private static final BlockPos REPEATER = SWITCH.east();
	private static final BlockPos WIRE = REPEATER.east();
	private static final BlockPos LAMP = WIRE.east();
	private static final BlockPos FLICKERING = SWITCH.north(4);
	private static final BlockPos PISTON = SWITCH.north(6);
	private static final BlockPos PUSHED = PISTON.east();
	private static final BlockPos FENCE = SWITCH.north(8);
	private static final BlockPos STAND = REPEATER.south(3);
	private static final int REPEATER_DELAY = 2;

	private boolean flickers;

	@Override
	public void runTest(ClientGameTestContext context) {
		ServerTickEvents.END_LEVEL_TICK.register(this::flicker);
		DebuggerControls controls = new DebuggerControls(context);
		TestWorldSave save;
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			save = world.getWorldSave();
			TestServerContext server = world.getServer();
			server.runOnServer(running -> prepare(running.overworld()));
			context.waitTicks(10);
			world.getConnection().waitForChunksRender();

			setsBreakpointsWithTheKey(context, controls);
			pausesAfterTheTickOfTheChange(context, controls, server);
			this.noticesAShortPulse(context, controls);
			staysWhenAPistonMovesTheBlock(context, controls, server);
			endsStepsAtABreakpoint(context, controls, server);
			pausesInTheLastTickOfASprint(context, controls, server);
			resumesAfterABreakpointInTheLastSprintTick(context, controls, server);
			forgetsAFreezeThatEnded(context, controls, server);
			ignoresFinishingAChunk(context, controls, server);
			reportsOtherDimensions(context, controls, server);
			pausesBeforeTheTickAfterALever(context, controls, server);
		}
		keepsBreakpointsInTheWorld(controls, save);
		startsWithoutBreakpointsWhenTheFileIsBroken(controls, save);
	}

	private static void setsBreakpointsWithTheKey(ClientGameTestContext context, DebuggerControls controls) {
		context.getInput().lookAt(LAMP);
		controls.breakpoint();
		DebuggerControls.checkEquals(List.of(), controls.snapshot().breakpoints(), "Breakpoints while the debugger is off");
		controls.toggle();
		controls.breakpoint();
		DebuggerControls.checkEquals(List.of(at(LAMP)), controls.snapshot().breakpoints(), "Breakpoints after pressing the key");
		controls.breakpoint();
		DebuggerControls.checkEquals(List.of(), controls.snapshot().breakpoints(), "Breakpoints after pressing the key again");
		controls.pauseOrResume();
		controls.breakpoint();
		DebugSnapshot paused = controls.snapshot();
		DebuggerControls.checkEquals(List.of(at(LAMP)), paused.breakpoints(), "Breakpoints set in the pause");
		DebuggerControls.check(!paused.intervened(), "Setting a breakpoint is no intervention");
		controls.pauseOrResume();
	}

	private static void pausesAfterTheTickOfTheChange(ClientGameTestContext context, DebuggerControls controls, TestServerContext server) {
		long start = server.computeOnServer(running -> {
			running.overworld().setBlockAndUpdate(SWITCH, Blocks.REDSTONE_BLOCK.defaultBlockState());
			return running.overworld().getGameTime();
		});
		waitForBreakpoint(context, controls);
		DebugSnapshot hit = controls.snapshot();
		DebuggerControls.checkEquals(start + REPEATER_DELAY, hit.tick(), "Tick of the pause");
		DebuggerControls.checkEquals(List.of(at(LAMP)), positionsOfTriggered(hit), "Triggered breakpoints");
		DebuggerControls.checkEquals(0, hit.steps(), "Steps after the breakpoint");
		List<BlockChange> order = hit.changesIn(Level.OVERWORLD).order();
		DebuggerControls.checkEquals(List.of(REPEATER, WIRE, LAMP), order.stream().map(BlockChange::pos).toList(), "Order of the changes");
		DebuggerControls.check(!order.getFirst().before().getValue(RepeaterBlock.POWERED), "The repeater should have been off before");
		DebuggerControls.check(order.getFirst().after().getValue(RepeaterBlock.POWERED), "The repeater should be on afterwards");

		controls.step();
		DebugSnapshot stepped = controls.snapshot();
		DebuggerControls.checkEquals(1, stepped.steps(), "Steps after stepping on");
		DebuggerControls.check(stepped.triggered().isEmpty() && stepped.changes().isEmpty(), "The next step should clear the breakpoint");
		controls.pauseOrResume();
		controls.toggleBreakpoints(Level.OVERWORLD, LAMP);
	}

	private void noticesAShortPulse(ClientGameTestContext context, DebuggerControls controls) {
		controls.toggleBreakpoints(Level.OVERWORLD, FLICKERING);
		this.flickers = true;
		waitForBreakpoint(context, controls);
		DebugSnapshot hit = controls.snapshot();
		DebuggerControls.checkEquals(List.of(at(FLICKERING)), positionsOfTriggered(hit), "Breakpoint hit by a short pulse");
		DebuggerControls.checkEquals(List.of(1, 2), hit.changesIn(Level.OVERWORLD).numbers().get(FLICKERING), "Numbers of the pulse");
		controls.pauseOrResume();
		controls.toggleBreakpoints(Level.OVERWORLD, FLICKERING);
	}

	private static void staysWhenAPistonMovesTheBlock(ClientGameTestContext context, DebuggerControls controls, TestServerContext server) {
		controls.toggleBreakpoints(Level.OVERWORLD, PUSHED);
		server.runOnServer(running -> running.overworld().setBlockAndUpdate(PISTON.west(), Blocks.REDSTONE_BLOCK.defaultBlockState()));
		waitForBreakpoint(context, controls);
		DebugSnapshot hit = controls.snapshot();
		DebuggerControls.checkEquals(List.of(at(PUSHED)), positionsOfTriggered(hit), "Breakpoint hit by a piston");
		DebuggerControls.check(hit.triggered().getFirst().state().is(Blocks.SANDSTONE), "The moved block should be named");
		DebuggerControls.checkEquals(List.of(at(PUSHED)), hit.breakpoints(), "Breakpoints after the block moved away");
		controls.pauseOrResume();
		waitForBreakpoint(context, controls);

		server.runOnServer(running -> running.overworld().setBlockAndUpdate(PUSHED, Blocks.AIR.defaultBlockState()));
		context.waitTicks(3);
		context.getInput().lookAt(PUSHED);
		controls.breakpoint();
		DebuggerControls.checkEquals(List.of(), controls.snapshot().breakpoints(), "Breakpoints after removing one without a block");
		controls.pauseOrResume();
	}

	private static void endsStepsAtABreakpoint(ClientGameTestContext context, DebuggerControls controls, TestServerContext server) {
		clearSwitch(context, server);
		controls.toggleBreakpoints(Level.OVERWORLD, REPEATER);
		controls.pauseOrResume();
		server.runOnServer(running -> running.overworld().setBlockAndUpdate(SWITCH, Blocks.REDSTONE_BLOCK.defaultBlockState()));
		context.waitTicks(2);
		DebuggerControls.check(controls.snapshot().triggered().isEmpty(), "Changes in the pause should not trigger breakpoints");
		server.runCommand("tick step 20");
		context.waitTicks(25);
		DebugSnapshot hit = controls.snapshot();
		DebuggerControls.checkEquals(REPEATER_DELAY, hit.steps(), "Steps until the breakpoint");
		DebuggerControls.checkEquals(List.of(at(REPEATER)), positionsOfTriggered(hit), "Breakpoint hit while stepping");
		controls.pauseOrResume();
		controls.toggleBreakpoints(Level.OVERWORLD, REPEATER);
	}

	private static void pausesInTheLastTickOfASprint(ClientGameTestContext context, DebuggerControls controls, TestServerContext server) {
		clearSwitch(context, server);
		controls.toggleBreakpoints(Level.OVERWORLD, LAMP);
		server.runOnServer(running -> {
			running.overworld().setBlockAndUpdate(SWITCH, Blocks.REDSTONE_BLOCK.defaultBlockState());
			running.tickRateManager().requestGameToSprint(REPEATER_DELAY);
		});
		context.waitTicks(10);
		DebugSnapshot hit = controls.snapshot();
		DebuggerControls.check(hit.paused(), "A breakpoint in the last tick of a sprint should pause the world");
		DebuggerControls.checkEquals(List.of(at(LAMP)), positionsOfTriggered(hit), "Breakpoint hit in the last tick of a sprint");
		controls.pauseOrResume();
		context.waitTicks(5);
		DebuggerControls.check(!controls.snapshot().paused(), "The world should keep running after resuming");
		controls.toggleBreakpoints(Level.OVERWORLD, LAMP);
	}

	private static void resumesAfterABreakpointInTheLastSprintTick(ClientGameTestContext context, DebuggerControls controls, TestServerContext server) {
		controls.toggleBreakpoints(Level.OVERWORLD, SWITCH);
		server.runOnServer(running -> {
			running.overworld().setBlockAndUpdate(SWITCH, Blocks.AIR.defaultBlockState());
			running.tickRateManager().requestGameToSprint(1);
		});
		context.waitTicks(5);
		DebuggerControls.checkEquals(List.of(at(SWITCH)), positionsOfTriggered(controls.snapshot()), "Breakpoint hit before the last sprint tick");
		controls.toggle();
		context.waitTicks(5);
		DebuggerControls.check(!frozen(server), "Stopping should resume a world paused before the last sprint tick");

		controls.toggle();
		server.runOnServer(running -> {
			running.overworld().setBlockAndUpdate(SWITCH, Blocks.REDSTONE_BLOCK.defaultBlockState());
			running.tickRateManager().requestGameToSprint(1);
		});
		context.waitTicks(5);
		controls.step();
		context.waitTicks(5);
		DebugSnapshot stepped = controls.snapshot();
		DebuggerControls.check(stepped.paused(), "The world should stay paused after a step");
		DebuggerControls.checkEquals(1, stepped.steps(), "Steps after a breakpoint before the last sprint tick");
		controls.pauseOrResume();
		controls.toggleBreakpoints(Level.OVERWORLD, SWITCH);
	}

	private static void forgetsAFreezeThatEnded(ClientGameTestContext context, DebuggerControls controls, TestServerContext server) {
		controls.toggleBreakpoints(Level.OVERWORLD, SWITCH);
		controls.toggle();
		server.runCommand("tick freeze");
		controls.toggle();
		server.runOnServer(running -> {
			running.tickRateManager().setFrozen(false);
			running.overworld().setBlockAndUpdate(SWITCH, Blocks.AIR.defaultBlockState());
		});
		waitForBreakpoint(context, controls);
		DebuggerControls.checkEquals(List.of(at(SWITCH)), positionsOfTriggered(controls.snapshot()), "Breakpoint hit right after a freeze");
		controls.toggle();
		DebuggerControls.check(!frozen(server), "Stopping should resume a world that was unfrozen before the breakpoint");
		controls.toggle();
		controls.toggleBreakpoints(Level.OVERWORLD, SWITCH);
	}

	private static void ignoresFinishingAChunk(ClientGameTestContext context, DebuggerControls controls, TestServerContext server) {
		controls.toggleBreakpoints(Level.OVERWORLD, FENCE);
		boolean connected = server.computeOnServer(running -> {
			ServerLevel level = running.overworld();
			LevelChunk chunk = level.getChunkAt(FENCE);
			chunk.addPackedPostProcess(ShortList.of(ProtoChunk.packOffsetCoordinates(FENCE)), chunk.getSectionIndex(FENCE.getY()));
			chunk.postProcessGeneration(level);
			return level.getBlockState(FENCE).getValue(FenceBlock.EAST);
		});
		context.waitTicks(5);
		DebuggerControls.check(connected, "Finishing the chunk should connect the fence");
		DebuggerControls.check(!controls.snapshot().paused(), "Finishing a chunk should not trigger breakpoints");
		controls.toggleBreakpoints(Level.OVERWORLD, FENCE);
	}

	private static void clearSwitch(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(running -> running.overworld().setBlockAndUpdate(SWITCH, Blocks.AIR.defaultBlockState()));
		context.waitTicks(10);
	}

	private static void reportsOtherDimensions(ClientGameTestContext context, DebuggerControls controls, TestServerContext server) {
		controls.toggleBreakpoints(Level.NETHER, SWITCH.atY(100));
		server.runOnServer(running -> {
			ServerLevel nether = running.getLevel(Level.NETHER);
			if (nether == null) {
				throw new AssertionError("The Nether is missing");
			}
			nether.getChunk(SWITCH);
			nether.setBlockAndUpdate(SWITCH.atY(100), Blocks.GOLD_BLOCK.defaultBlockState());
		});
		waitForBreakpoint(context, controls);
		DebugSnapshot hit = controls.snapshot();
		DebuggerControls.checkEquals(
			List.of(GlobalPos.of(Level.NETHER, SWITCH.atY(100))),
			positionsOfTriggered(hit),
			"Breakpoint hit in the Nether"
		);
		DebuggerControls.checkEquals(Set.of(), hit.triggeredIn(Level.OVERWORLD), "Breakpoints hit in the Overworld");
		context.takeScreenshot("breakpoint-other-dimension");
		controls.pauseOrResume();
		controls.toggleBreakpoints(Level.NETHER, SWITCH.atY(100));
	}

	private static void pausesBeforeTheTickAfterALever(ClientGameTestContext context, DebuggerControls controls, TestServerContext server) {
		BlockState lever = Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.WALL).setValue(LeverBlock.FACING, Direction.SOUTH);
		server.runOnServer(running -> {
			running.overworld().setBlockAndUpdate(SWITCH.north(), Blocks.STONE.defaultBlockState());
			running.overworld().setBlockAndUpdate(SWITCH, lever);
		});
		context.waitTicks(10);
		controls.toggleBreakpoints(Level.OVERWORLD, SWITCH);
		context.getInput().lookAt(SWITCH);
		context.getInput().pressKey(options -> options.keyUse);
		waitForBreakpoint(context, controls);
		DebugSnapshot hit = controls.snapshot();
		DebuggerControls.checkEquals(List.of(at(SWITCH)), positionsOfTriggered(hit), "Breakpoint hit by the lever");
		DebuggerControls.check(!hit.intervened(), "Pulling the lever happened before the pause");
		for (int step = 1; step <= REPEATER_DELAY; step++) {
			DebuggerControls.check(!repeaterPowered(server), "The repeater should still be off before step " + step);
			controls.step();
		}
		DebuggerControls.check(repeaterPowered(server), "The repeater should turn on exactly " + REPEATER_DELAY + " steps after the lever");
	}

	private static void keepsBreakpointsInTheWorld(DebuggerControls controls, TestWorldSave save) {
		Path file = save.getSaveDirectory().resolve("breakpoints.json");
		Path former = save.getSaveDirectory().resolve("redstone-debugger.json");
		try {
			Files.move(file, former);
		} catch (IOException exception) {
			throw new UncheckedIOException(exception);
		}
		expectStoredBreakpoint(controls, save);
		DebuggerControls.check(Files.exists(file) && !Files.exists(former), "The file with the former name should be renamed");
		expectStoredBreakpoint(controls, save);
	}

	private static void expectStoredBreakpoint(DebuggerControls controls, TestWorldSave save) {
		try (TestSingleplayerContext world = save.open()) {
			world.getConnection().waitForChunksRender();
			DebuggerControls.checkEquals(List.of(at(SWITCH)), controls.snapshot().breakpoints(), "Breakpoints after reloading the world");
			DebuggerControls.check(!controls.snapshot().active(), "The debugger should be off after reloading the world");
		}
	}

	private static void startsWithoutBreakpointsWhenTheFileIsBroken(DebuggerControls controls, TestWorldSave save) {
		Path file = save.getSaveDirectory().resolve("breakpoints.json");
		DebuggerControls.check(Files.exists(file), "The breakpoints should be stored in " + file);
		for (String broken : new String[] {"", "{ broken", "{\"breakpoints\":[{\"dimension\":\"minecraft:overworld\"}]}"}) {
			try {
				Files.writeString(file, broken);
			} catch (IOException exception) {
				throw new UncheckedIOException(exception);
			}
			try (TestSingleplayerContext world = save.open()) {
				world.getConnection().waitForChunksRender();
				DebuggerControls.checkEquals(List.of(), controls.snapshot().breakpoints(), "Breakpoints from a broken file");
			}
		}
	}

	private static void prepare(ServerLevel level) {
		level.getGameRules().set(GameRules.RANDOM_TICK_SPEED, 0, level.getServer());
		for (BlockPos pos : List.of(SWITCH, REPEATER, WIRE, STAND)) {
			level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
		}
		level.setBlockAndUpdate(LAMP, Blocks.REDSTONE_LAMP.defaultBlockState());
		level.setBlockAndUpdate(WIRE, Blocks.REDSTONE_WIRE.defaultBlockState());
		level.setBlockAndUpdate(REPEATER, Blocks.REPEATER.defaultBlockState().setValue(RepeaterBlock.FACING, Direction.WEST));
		level.setBlockAndUpdate(PISTON, Blocks.PISTON.defaultBlockState().setValue(DirectionalBlock.FACING, Direction.EAST));
		level.setBlockAndUpdate(PUSHED, Blocks.SANDSTONE.defaultBlockState());
		level.setBlock(FENCE, Blocks.OAK_FENCE.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		level.setBlock(FENCE.east(), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		level.getServer().getPlayerList().getPlayers().forEach(player -> {
			player.setGameMode(GameType.CREATIVE);
			player.teleportTo(STAND.getX() + 0.5, STAND.getY(), STAND.getZ() + 0.5);
		});
	}

	private void flicker(ServerLevel level) {
		if (this.flickers && level.dimension() == Level.OVERWORLD && level.tickRateManager().runsNormally()) {
			this.flickers = false;
			level.setBlockAndUpdate(FLICKERING, Blocks.STONE.defaultBlockState());
			level.setBlockAndUpdate(FLICKERING, Blocks.AIR.defaultBlockState());
		}
	}

	private static void waitForBreakpoint(ClientGameTestContext context, DebuggerControls controls) {
		context.waitFor(client -> !controls.snapshot().triggered().isEmpty());
	}

	private static List<GlobalPos> positionsOfTriggered(DebugSnapshot snapshot) {
		return snapshot.triggered().stream().map(triggered -> triggered.position()).toList();
	}

	private static boolean frozen(TestServerContext server) {
		return server.computeOnServer(running -> running.tickRateManager().isFrozen());
	}

	private static boolean repeaterPowered(TestServerContext server) {
		return server.computeOnServer(running -> running.overworld().getBlockState(REPEATER).getValue(RepeaterBlock.POWERED));
	}

	private static GlobalPos at(BlockPos pos) {
		return GlobalPos.of(Level.OVERWORLD, pos);
	}
}

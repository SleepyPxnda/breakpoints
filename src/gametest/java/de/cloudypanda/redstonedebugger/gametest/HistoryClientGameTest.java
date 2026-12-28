package de.cloudypanda.redstonedebugger.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import de.cloudypanda.redstonedebugger.client.screen.HistoryScreen;
import de.cloudypanda.redstonedebugger.client.settings.HistoryLength;
import de.cloudypanda.redstonedebugger.client.trace.StepKind;
import de.cloudypanda.redstonedebugger.client.trace.Story;
import de.cloudypanda.redstonedebugger.client.trace.StoryStep;
import de.cloudypanda.redstonedebugger.debug.Actor;
import de.cloudypanda.redstonedebugger.debug.BlockChange;
import de.cloudypanda.redstonedebugger.debug.Cause;
import de.cloudypanda.redstonedebugger.debug.DebugSnapshot;
import de.cloudypanda.redstonedebugger.debug.History;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.RedstoneWireBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.gamerules.GameRules;

@SuppressWarnings("UnstableApiUsage")
public final class HistoryClientGameTest implements FabricClientGameTest {
	private static final BlockPos LEVER = new BlockPos(12, -57, 16);
	private static final BlockPos FIRST_WIRE = LEVER.east();
	private static final BlockPos REPEATER = LEVER.east(4);
	private static final BlockPos LAST_WIRE = LEVER.east(5);
	private static final BlockPos PISTON = LEVER.east(6);
	private static final BlockPos PUSHED = LEVER.east(7);
	private static final BlockPos DESTINATION = LEVER.east(8);
	private static final BlockPos OBSERVER = LEVER.east(9);
	private static final BlockPos LAMP = LEVER.east(10);
	private static final BlockPos STAND = LEVER.offset(4, 3, 7);
	private static final BlockPos COMPOSTER = LEVER.north(4);
	private static final BlockPos COMPARATOR = COMPOSTER.east();
	private static final BlockPos COMPARED_WIRE = COMPOSTER.east(2);
	private static final BlockPos PLATE = LEVER.offset(9, 0, -4);
	private static final int TICKS_ON_PLATE = 50;
	private static final int PLATE_CHECK_TICKS = 20;
	private static final int TICKS_UNTIL_LAMP = 4;
	private static final int FEWEST_PATH_PIXELS = 500;
	private static final int FEWEST_KIND_PIXELS = 100;

	@Override
	public void runTest(ClientGameTestContext context) {
		context.getInput().resizeWindow(1280, 720);
		DebuggerControls controls = new DebuggerControls(context);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			server.runOnServer(running -> build(running.overworld()));
			context.waitTicks(20);
			world.getConnection().waitForChunksRender();
			controls.toggle();
			controls.toggleBreakpoints(Level.OVERWORLD, LAMP);

			pullLever(context, server);
			context.waitFor(client -> !controls.snapshot().triggered().isEmpty());
			explainsTheWholeWay(controls.snapshot());
			showsTheStory(context, controls);
			showsTheHistory(context, controls);
			linksTheEndOfAMovement(controls);
			tracesFromAnInterventionInThePause(context, controls, server);
			keepsComparatorsInTheWay(context, controls, server);
			measuresTheWholeTimeOnAPressurePlate(context, controls, server);
			forgetsOldChanges(context, controls, server);
			controls.toggle();
		}
	}

	private static void explainsTheWholeWay(DebugSnapshot hit) {
		History history = hit.history();
		List<BlockChange> chain = history.chainTo(hit.triggered().getFirst().change());
		DebuggerControls.checkEquals(
			List.of(LEVER, FIRST_WIRE, FIRST_WIRE.east(), FIRST_WIRE.east(2), REPEATER, LAST_WIRE, DESTINATION, OBSERVER, LAMP),
			chain.stream().map(BlockChange::pos).toList(),
			"Blocks on the way from the lever to the lamp"
		);
		DebuggerControls.checkEquals(
			List.of(
				Cause.Kind.DIRECT,
				Cause.Kind.NEIGHBOR_UPDATE,
				Cause.Kind.NEIGHBOR_UPDATE,
				Cause.Kind.NEIGHBOR_UPDATE,
				Cause.Kind.SCHEDULED_TICK,
				Cause.Kind.NEIGHBOR_UPDATE,
				Cause.Kind.BLOCK_EVENT,
				Cause.Kind.SCHEDULED_TICK,
				Cause.Kind.NEIGHBOR_UPDATE
			),
			chain.stream().map(change -> change.cause().kind()).toList(),
			"Causes on the way from the lever to the lamp"
		);
		Actor player = chain.getFirst().cause().actor();
		DebuggerControls.check(player != null && player.kind() == Actor.Kind.PLAYER, "The player should have pulled the lever");
		DebuggerControls.check(chain.getFirst().betweenTicks(), "The lever was pulled between two ticks");
		DebuggerControls.checkEquals(2, chain.get(4).cause().delay(), "Delay of the repeater");
		DebuggerControls.checkEquals(2, chain.get(7).cause().delay(), "Delay of the observer");
		Actor piston = chain.get(6).cause().actor();
		DebuggerControls.check(piston != null && PISTON.equals(piston.pos()), "The piston should have moved the block");
		DebuggerControls.checkEquals(hit.tick(), chain.getLast().tick(), "Tick of the lamp");
		DebuggerControls.checkEquals(hit.tick() - TICKS_UNTIL_LAMP, chain.getFirst().tick(), "Tick of the lever");
		Story story = Story.endingAt(history, chain.getLast().id());
		DebuggerControls.checkEquals(
			List.of(1, 3, 1, 1, 1, 1, 1),
			story.steps().stream().map(StoryStep::changes).map(List::size).toList(),
			"Changes per step of the story"
		);
		DebuggerControls.checkEquals(
			List.of(
				StepKind.START,
				StepKind.SIGNAL,
				StepKind.DELAY,
				StepKind.SIGNAL,
				StepKind.MOVEMENT,
				StepKind.DELAY,
				StepKind.SIGNAL
			),
			story.steps().stream().map(StoryStep::kind).toList(),
			"Kinds of the steps"
		);
	}

	private static void showsTheStory(ClientGameTestContext context, DebuggerControls controls) {
		context.waitTicks(5);
		context.getInput().lookAt(LEVER.offset(3, 0, 0));
		context.waitTicks(3);
		Path hit = context.takeScreenshot("history-story");
		DebuggerControls.check(pathPixels(hit) > FEWEST_PATH_PIXELS, "The way to the breakpoint should be drawn");
		for (StepKind kind : StepKind.values()) {
			DebuggerControls.check(pixels(hit, kind) > FEWEST_KIND_PIXELS, kind + " should have its own color in the world");
		}
		controls.previousStep();
		controls.previousStep();
		controls.previousStep();
		Path earlier = context.takeScreenshot("history-story-earlier");
		DebuggerControls.check(pathPixels(earlier) < pathPixels(hit), "Later steps should fade when going back");
		controls.nextStep();
		context.getInput().resizeWindow(854, 480);
		context.waitTicks(3);
		context.takeScreenshot("history-story-small-window");
		context.getInput().resizeWindow(1280, 720);
		context.waitTicks(3);
	}

	private static void showsTheHistory(ClientGameTestContext context, DebuggerControls controls) {
		controls.history();
		context.waitForScreen(HistoryScreen.class);
		context.takeScreenshot("history-screen-chain");
		context.clickScreenButton("breakpoints.history.only_story");
		context.waitTicks(3);
		context.takeScreenshot("history-screen-all");
		context.getInput().pressKey(InputConstants.KEY_END);
		context.getInput().pressKey(InputConstants.KEY_UP);
		context.waitTicks(3);
		context.takeScreenshot("history-screen-other-change");
		context.getInput().resizeWindow(854, 480);
		context.waitTicks(3);
		context.takeScreenshot("history-screen-small-window");
		context.getInput().resizeWindow(1280, 720);
		context.waitTicks(3);
		controls.history();
		DebuggerControls.check(
			!context.computeOnClient(client -> client.gui.screen() instanceof HistoryScreen),
			"The history key should close the history"
		);
	}

	private static void linksTheEndOfAMovement(DebuggerControls controls) {
		History history = controls.snapshot().history();
		BlockChange arrival = history.changes().stream()
			.filter(change -> change.pos().equals(DESTINATION) && change.before().is(Blocks.MOVING_PISTON))
			.findFirst()
			.orElseThrow(() -> new AssertionError("The pushed block should have arrived"));
		DebuggerControls.checkEquals(Cause.Kind.MOVEMENT_FINISHED, arrival.cause().kind(), "Cause of the arrival");
		BlockChange start = history.find(arrival.cause().parent()).orElseThrow(() -> new AssertionError("The movement should have a start"));
		DebuggerControls.check(start.pos().equals(DESTINATION) && start.after().is(Blocks.MOVING_PISTON), "The arrival should follow the start");
	}

	private static void tracesFromAnInterventionInThePause(ClientGameTestContext context, DebuggerControls controls, TestServerContext server) {
		server.runOnServer(running -> running.overworld().setBlockAndUpdate(LEVER, Blocks.REDSTONE_BLOCK.defaultBlockState()));
		context.waitTicks(3);
		DebuggerControls.check(controls.snapshot().intervened(), "Replacing the lever should be an intervention");
		BlockChange replaced = controls.snapshot().history().changes().stream()
			.filter(change -> change.after().is(Blocks.REDSTONE_BLOCK))
			.findFirst()
			.orElseThrow(() -> new AssertionError("Changes in the pause should be part of the history"));
		Actor actor = replaced.cause().actor();
		DebuggerControls.check(actor != null && actor.kind() == Actor.Kind.OTHER, "The game should have replaced the lever");
	}

	private static void keepsComparatorsInTheWay(ClientGameTestContext context, DebuggerControls controls, TestServerContext server) {
		controls.pauseOrResume();
		controls.toggleBreakpoints(Level.OVERWORLD, LAMP, COMPARED_WIRE);
		server.runOnServer(running -> running.overworld().setBlockAndUpdate(COMPOSTER, composter(5)));
		context.waitFor(client -> !controls.snapshot().triggered().isEmpty());
		DebugSnapshot hit = controls.snapshot();
		List<BlockChange> chain = hit.history().chainTo(hit.triggered().getFirst().change());
		DebuggerControls.checkEquals(
			List.of(COMPOSTER, COMPARATOR, COMPARED_WIRE),
			chain.stream().map(BlockChange::pos).toList(),
			"Blocks on the way through the comparator"
		);
		DebuggerControls.check(chain.get(1).onlyOutput(), "The comparator should only change its output");
		DebuggerControls.checkEquals(2, chain.get(1).cause().delay(), "Delay of the comparator");
		DebuggerControls.checkEquals(5, chain.getLast().after().getValue(RedstoneWireBlock.POWER), "Signal behind the comparator");
		controls.toggleBreakpoints(Level.OVERWORLD, COMPARED_WIRE);
		controls.pauseOrResume();
	}

	private static void measuresTheWholeTimeOnAPressurePlate(ClientGameTestContext context, DebuggerControls controls, TestServerContext server) {
		standAt(server, PLATE);
		context.waitTicks(TICKS_ON_PLATE);
		standAt(server, STAND);
		context.waitTicks(PLATE_CHECK_TICKS + 5);
		controls.pauseOrResume();
		History history = controls.snapshot().history();
		List<BlockChange> changes = history.changes().stream().filter(change -> change.pos().equals(PLATE)).toList();
		DebuggerControls.checkEquals(2, changes.size(), "Changes of the pressure plate");
		BlockChange released = changes.getLast();
		DebuggerControls.checkEquals(changes.getFirst().id(), released.cause().parent(), "Change that started the release");
		DebuggerControls.checkEquals(released.tick() - changes.getFirst().tick(), (long) released.cause().delay(), "Time on the pressure plate");
		DebuggerControls.check(released.cause().delay() > PLATE_CHECK_TICKS, "The plate should have been checked more than once");
	}

	private static void forgetsOldChanges(ClientGameTestContext context, DebuggerControls controls, TestServerContext server) {
		controls.pauseOrResume();
		DebuggerControls.check(controls.snapshot().history().isEmpty(), "The history should only be shown in the pause");
		server.runCommand("tick sprint " + (HistoryLength.MEDIUM.ticks() + 50));
		context.waitTicks(5);
		while (server.computeOnServer(running -> running.tickRateManager().isSprinting())) {
			context.waitTick();
		}
		controls.pauseOrResume();
		boolean remembered = controls.snapshot().history().changes().stream().anyMatch(change -> change.pos().equals(PLATE));
		DebuggerControls.check(!remembered, "Changes older than the history length should be gone");
		controls.pauseOrResume();
	}

	private static void pullLever(ClientGameTestContext context, TestServerContext server) {
		standAt(server, LEVER.south(2));
		context.waitTicks(5);
		context.getInput().lookAt(LEVER);
		context.waitTick();
		context.getInput().pressKey(options -> options.keyUse);
		context.waitTicks(5);
		standAt(server, STAND);
	}

	private static int pathPixels(Path screenshot) {
		return Stream.of(StepKind.values()).mapToInt(kind -> pixels(screenshot, kind)).sum();
	}

	private static int pixels(Path screenshot, StepKind kind) {
		return Screenshots.countSimilar(screenshot, kind.argb(), 0.27, 0.2, 0.98, 0.85);
	}

	private static void build(ServerLevel level) {
		level.getGameRules().set(GameRules.RANDOM_TICK_SPEED, 0, level.getServer());
		for (BlockPos pos : BlockPos.betweenClosed(LEVER.offset(-1, -1, -5), LEVER.offset(11, -1, 2))) {
			level.setBlockAndUpdate(pos, Blocks.SMOOTH_STONE.defaultBlockState());
		}
		BlockState east = Blocks.STICKY_PISTON.defaultBlockState().setValue(DirectionalBlock.FACING, Direction.EAST);
		level.setBlockAndUpdate(LAMP, Blocks.REDSTONE_LAMP.defaultBlockState());
		level.setBlockAndUpdate(OBSERVER, Blocks.OBSERVER.defaultBlockState().setValue(DirectionalBlock.FACING, Direction.WEST));
		level.setBlockAndUpdate(PISTON, east);
		level.setBlockAndUpdate(PUSHED, Blocks.SANDSTONE.defaultBlockState());
		level.setBlockAndUpdate(LAST_WIRE, Blocks.REDSTONE_WIRE.defaultBlockState());
		level.setBlockAndUpdate(REPEATER, Blocks.REPEATER.defaultBlockState().setValue(RepeaterBlock.FACING, Direction.WEST));
		for (int x = 0; x < 3; x++) {
			level.setBlockAndUpdate(FIRST_WIRE.east(x), Blocks.REDSTONE_WIRE.defaultBlockState());
		}
		level.setBlockAndUpdate(LEVER.north(), Blocks.SMOOTH_STONE.defaultBlockState());
		level.setBlockAndUpdate(LEVER, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.WALL).setValue(LeverBlock.FACING, Direction.SOUTH));
		level.setBlockAndUpdate(COMPARED_WIRE, Blocks.REDSTONE_WIRE.defaultBlockState());
		level.setBlockAndUpdate(COMPARATOR, Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.WEST));
		level.setBlockAndUpdate(COMPOSTER, composter(3));
		level.setBlockAndUpdate(PLATE, Blocks.STONE_PRESSURE_PLATE.defaultBlockState());
		level.setBlockAndUpdate(STAND.below(), Blocks.SMOOTH_STONE.defaultBlockState());
		level.getServer().getPlayerList().getPlayers().forEach(player -> player.setGameMode(GameType.CREATIVE));
	}

	private static BlockState composter(int level) {
		return Blocks.COMPOSTER.defaultBlockState().setValue(ComposterBlock.LEVEL, level);
	}

	private static void standAt(TestServerContext server, BlockPos pos) {
		server.runOnServer(running -> running.getPlayerList().getPlayers().forEach(player ->
			player.teleportTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5)
		));
	}
}

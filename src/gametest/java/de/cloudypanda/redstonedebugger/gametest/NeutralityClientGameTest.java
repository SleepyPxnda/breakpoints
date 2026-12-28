package de.cloudypanda.redstonedebugger.gametest;

import de.cloudypanda.redstonedebugger.debug.DebugMode;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

@SuppressWarnings("UnstableApiUsage")
public final class NeutralityClientGameTest implements FabricClientGameTest {
	private static final int COMPARED_TICKS = 120;
	private static final int REST_TICKS = 40;
	private static final int FEWEST_PAUSES = 10;
	private static final TestCircuit CIRCUIT = new TestCircuit(new BlockPos(16, -50, 16));

	private final List<String> recording = new ArrayList<>();
	private boolean recordingActive;

	@Override
	public void runTest(ClientGameTestContext context) {
		ServerTickEvents.END_SERVER_TICK.register(this::recordTick);
		DebuggerControls controls = new DebuggerControls(context);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();

			this.startCircuit(world.getServer());
			List<String> undisturbed = this.finishCircuit(context, world.getServer());

			context.waitTicks(REST_TICKS);
			controls.start();
			this.startCircuit(world.getServer());
			context.waitTicks(3);
			this.pauseAndStep(context, controls, 25);
			context.waitTicks(7);
			this.pauseAndStep(context, controls, 12);
			List<String> debugged = this.finishCircuit(context, world.getServer());
			controls.toggle();
			compare(undisturbed, debugged);

			context.waitTicks(REST_TICKS);
			controls.start();
			controls.toggleBreakpoints(Level.OVERWORLD, CIRCUIT.lamp(), CIRCUIT.piston(), CIRCUIT.pushedBlock());
			this.startCircuit(world.getServer());
			this.resumeAtEveryBreakpoint(context, controls);
			List<String> interrupted = this.finishCircuit(context, world.getServer());
			compare(undisturbed, interrupted);

			context.waitTicks(REST_TICKS);
			controls.enableBreakpoints(false, Level.OVERWORLD, CIRCUIT.lamp(), CIRCUIT.piston(), CIRCUIT.pushedBlock());
			if (controls.snapshot().paused()) {
				controls.pauseOrResume();
				context.waitTicks(REST_TICKS);
			}
			DebuggerControls.checkEquals(3, controls.snapshot().disabledBreakpoints(), "Disabled breakpoints");
			this.startCircuit(world.getServer());
			List<String> passed = this.finishCircuit(context, world.getServer());
			DebuggerControls.check(!controls.snapshot().paused(), "Disabled breakpoints should not pause the circuit");
			compare(undisturbed, passed);

			controls.evaluate();
			DebuggerControls.checkEquals(DebugMode.EDIT, controls.snapshot().mode(), "Mode while building");
			context.waitTicks(REST_TICKS);
			this.startCircuit(world.getServer());
			List<String> edited = this.finishCircuit(context, world.getServer());
			compare(undisturbed, edited);
		}
	}

	private void pauseAndStep(ClientGameTestContext context, DebuggerControls controls, int steps) {
		controls.pauseOrResume();
		DebuggerControls.check(controls.snapshot().paused(), "The world should be paused");
		context.waitTicks(20);
		int before = this.recording.size();
		for (int step = 0; step < steps; step++) {
			controls.step();
		}
		DebuggerControls.checkEquals(before + steps, this.recording.size(), "Ticks run by single steps");
		DebuggerControls.checkEquals(steps, controls.snapshot().steps(), "Counted steps");
		controls.pauseOrResume();
		DebuggerControls.check(!controls.snapshot().paused(), "The world should be running again");
	}

	private void resumeAtEveryBreakpoint(ClientGameTestContext context, DebuggerControls controls) {
		int pauses = 0;
		while (this.recording.size() < COMPARED_TICKS) {
			if (controls.snapshot().paused()) {
				DebuggerControls.check(!controls.snapshot().triggered().isEmpty(), "Only breakpoints should pause the circuit");
				pauses++;
				controls.pauseOrResume();
			} else {
				context.waitTick();
			}
		}
		DebuggerControls.check(pauses >= FEWEST_PAUSES, "The breakpoints should pause often, but paused " + pauses + " times");
	}

	private void startCircuit(TestServerContext server) {
		server.runOnServer(running -> {
			this.recording.clear();
			this.recordingActive = true;
			CIRCUIT.build(running.overworld());
		});
	}

	private List<String> finishCircuit(ClientGameTestContext context, TestServerContext server) {
		while (this.recording.size() < COMPARED_TICKS) {
			context.waitTick();
		}
		return server.computeOnServer(running -> {
			this.recordingActive = false;
			DebuggerControls.check(CIRCUIT.delivered(running.overworld()), "The circuit should deliver items into the barrel");
			CIRCUIT.clear(running.overworld());
			return List.copyOf(this.recording.subList(0, COMPARED_TICKS));
		});
	}

	private void recordTick(MinecraftServer server) {
		if (this.recordingActive && server.tickRateManager().runsNormally()) {
			this.recording.add(CIRCUIT.describe(server.overworld()));
		}
	}

	private static void compare(List<String> undisturbed, List<String> debugged) {
		DebuggerControls.check(undisturbed.stream().anyMatch(tick -> tick.contains("moving_piston")), "The circuit should move blocks");
		DebuggerControls.check(undisturbed.stream().distinct().count() > COMPARED_TICKS / 2, "The circuit should keep changing");
		for (int tick = 0; tick < COMPARED_TICKS; tick++) {
			DebuggerControls.checkEquals(undisturbed.get(tick), debugged.get(tick), "Circuit in tick " + (tick + 1));
		}
	}
}

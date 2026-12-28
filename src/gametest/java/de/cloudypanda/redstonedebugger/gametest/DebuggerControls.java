package de.cloudypanda.redstonedebugger.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import de.cloudypanda.redstonedebugger.debug.Breakpoint;
import de.cloudypanda.redstonedebugger.debug.DebugMode;
import de.cloudypanda.redstonedebugger.debug.DebugSnapshot;
import de.cloudypanda.redstonedebugger.debug.TickDebugger;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

@SuppressWarnings("UnstableApiUsage")
final class DebuggerControls {
	private static final int SETTLE_TICKS = 3;
	private static final int KEY_REPEATS = 5;

	private final ClientGameTestContext context;

	DebuggerControls(ClientGameTestContext context) {
		this.context = context;
	}

	void breakpoint() {
		this.press(InputConstants.KEY_F6);
	}

	void toggleBreakpoints(ResourceKey<Level> dimension, BlockPos... positions) {
		for (BlockPos pos : positions) {
			this.debugger().toggleBreakpoint(GlobalPos.of(dimension, pos));
		}
		this.context.waitTicks(SETTLE_TICKS);
	}

	void toggle() {
		boolean active = this.snapshot().active();
		this.press(InputConstants.KEY_F7);
		this.context.waitFor(client -> this.snapshot().active() != active);
	}

	void evaluate() {
		this.press(InputConstants.KEY_B);
	}

	void start() {
		this.toggle();
		this.evaluate();
		this.context.waitFor(client -> this.snapshot().mode() == DebugMode.EVALUATE);
	}

	void step() {
		this.press(InputConstants.KEY_F8);
	}

	void pauseOrResume() {
		this.press(InputConstants.KEY_F9);
	}

	void previousStep() {
		this.press(InputConstants.KEY_LEFT);
	}

	void nextStep() {
		this.press(InputConstants.KEY_RIGHT);
	}

	void history() {
		this.press(InputConstants.KEY_H);
	}

	void breakpointList() {
		this.press(InputConstants.KEY_K);
	}

	void enableBreakpoints(boolean enabled, ResourceKey<Level> dimension, BlockPos... positions) {
		for (BlockPos pos : positions) {
			this.debugger().setBreakpointEnabled(GlobalPos.of(dimension, pos), enabled);
		}
		this.context.waitTicks(SETTLE_TICKS);
	}

	List<GlobalPos> breakpoints() {
		return positions(this.snapshot());
	}

	static List<GlobalPos> positions(DebugSnapshot snapshot) {
		return snapshot.breakpoints().stream().map(Breakpoint::position).toList();
	}

	void openSettings() {
		this.press(InputConstants.KEY_F10);
	}

	void holdSettingsKey() {
		this.hold(InputConstants.KEY_F10);
	}

	void hold(int key) {
		this.context.getInput().holdKey(key);
		for (int repeat = 0; repeat < KEY_REPEATS; repeat++) {
			this.context.waitTick();
			this.context.runOnClient(client -> client.keyboardHandler.keyPress(
				client.getWindow().handle(),
				InputConstants.REPEAT,
				new KeyEvent(key, 0, 0)
			));
		}
		this.context.getInput().releaseKey(key);
		this.context.waitTicks(SETTLE_TICKS);
	}

	DebugSnapshot snapshot() {
		return this.debugger().snapshot();
	}

	private TickDebugger debugger() {
		TickDebugger debugger = TickDebugger.current();
		if (debugger == null) {
			throw new AssertionError("The debugger is not attached to the world");
		}
		return debugger;
	}

	private void press(int key) {
		this.context.getInput().pressKey(key);
		this.context.waitTicks(SETTLE_TICKS);
	}

	static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}

	static void checkEquals(Object expected, Object actual, String subject) {
		check(expected.equals(actual), subject + ": expected " + expected + " but got " + actual);
	}
}

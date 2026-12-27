package de.cloudypanda.redstonedebugger.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import de.cloudypanda.redstonedebugger.debug.DebugSnapshot;
import de.cloudypanda.redstonedebugger.debug.TickDebugger;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.input.KeyEvent;

@SuppressWarnings("UnstableApiUsage")
final class DebuggerControls {
	private static final int SETTLE_TICKS = 3;
	private static final int KEY_REPEATS = 5;

	private final ClientGameTestContext context;

	DebuggerControls(ClientGameTestContext context) {
		this.context = context;
	}

	void toggle() {
		this.press(InputConstants.KEY_F7);
	}

	void step() {
		this.press(InputConstants.KEY_F8);
	}

	void pauseOrResume() {
		this.press(InputConstants.KEY_F9);
	}

	void openSettings() {
		this.press(InputConstants.KEY_F10);
	}

	void holdSettingsKey() {
		this.context.getInput().holdKey(InputConstants.KEY_F10);
		for (int repeat = 0; repeat < KEY_REPEATS; repeat++) {
			this.context.waitTick();
			this.context.runOnClient(client -> client.keyboardHandler.keyPress(
				client.getWindow().handle(),
				InputConstants.REPEAT,
				new KeyEvent(InputConstants.KEY_F10, 0, 0)
			));
		}
		this.context.getInput().releaseKey(InputConstants.KEY_F10);
		this.context.waitTicks(SETTLE_TICKS);
	}

	DebugSnapshot snapshot() {
		TickDebugger debugger = TickDebugger.current();
		if (debugger == null) {
			throw new AssertionError("The debugger is not attached to the world");
		}
		return debugger.snapshot();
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

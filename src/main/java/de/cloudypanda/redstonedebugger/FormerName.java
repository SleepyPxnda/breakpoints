package de.cloudypanda.redstonedebugger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class FormerName {
	public static final String MOD_ID = "redstone-debugger";
	private static final Logger LOGGER = LoggerFactory.getLogger(RedstoneDebugger.MOD_ID);

	private FormerName() {
	}

	public static boolean takeOver(Path file) {
		Path former = file.resolveSibling(MOD_ID + ".json");
		if (Files.exists(file) || !Files.exists(former)) {
			return false;
		}
		try {
			Files.copy(former, file);
		} catch (IOException exception) {
			LOGGER.warn("Could not take over {} as {}", former, file, exception);
			return false;
		}
		try {
			Files.delete(former);
		} catch (IOException exception) {
			LOGGER.warn("Could not delete {}", former, exception);
		}
		return true;
	}
}

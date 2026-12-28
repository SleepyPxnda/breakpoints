package de.cloudypanda.redstonedebugger.client;

import de.cloudypanda.redstonedebugger.FormerName;
import de.cloudypanda.redstonedebugger.RedstoneDebugger;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class FormerKeys {
	private static final Logger LOGGER = LoggerFactory.getLogger(RedstoneDebugger.MOD_ID);
	private static final String STORED_KEY = "key_key.";

	private FormerKeys() {
	}

	public static void takeOver(Path options) {
		if (!Files.exists(options)) {
			return;
		}
		String former = STORED_KEY + FormerName.MOD_ID + ".";
		String current = STORED_KEY + RedstoneDebugger.MOD_ID + ".";
		try {
			String stored = Files.readString(options);
			if (!stored.contains(former) || stored.contains(current)) {
				return;
			}
			Path target = options.toRealPath();
			Path renamed = target.resolveSibling(target.getFileName() + "." + RedstoneDebugger.MOD_ID);
			Files.writeString(renamed, stored.replace(former, current));
			Files.move(renamed, target, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException exception) {
			LOGGER.warn("Could not take over the keys in {}", options, exception);
		}
	}
}

package de.cloudypanda.redstonedebugger.debug;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import de.cloudypanda.redstonedebugger.FormerName;
import de.cloudypanda.redstonedebugger.RedstoneDebugger;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.GlobalPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class BreakpointStore {
	static final String FILE_NAME = RedstoneDebugger.MOD_ID + ".json";
	private static final Logger LOGGER = LoggerFactory.getLogger(RedstoneDebugger.MOD_ID);
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Codec<List<GlobalPos>> CODEC = GlobalPos.CODEC.listOf().fieldOf("breakpoints").codec();

	private final Path file;
	private final Set<GlobalPos> positions = new LinkedHashSet<>();
	private List<GlobalPos> all = List.of();

	BreakpointStore(Path file) {
		this.file = file;
		FormerName.takeOver(file);
		this.load();
	}

	List<GlobalPos> all() {
		return this.all;
	}

	boolean contains(GlobalPos position) {
		return this.positions.contains(position);
	}

	void toggle(GlobalPos position) {
		if (!this.positions.remove(position)) {
			this.positions.add(position);
		}
		this.changed();
	}

	void clear() {
		this.positions.clear();
		this.changed();
	}

	private void changed() {
		this.all = List.copyOf(this.positions);
		try {
			JsonElement json = CODEC.encodeStart(JsonOps.INSTANCE, this.all).getOrThrow();
			Files.writeString(this.file, GSON.toJson(json));
		} catch (IOException | IllegalStateException exception) {
			LOGGER.warn("Could not write {}", this.file, exception);
		}
	}

	private void load() {
		if (!Files.exists(this.file)) {
			return;
		}
		try {
			JsonElement json = JsonParser.parseString(Files.readString(this.file));
			this.positions.addAll(CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());
			this.all = List.copyOf(this.positions);
		} catch (IOException | JsonParseException | IllegalStateException exception) {
			LOGGER.warn("Could not read {}, starting without breakpoints", this.file, exception);
		}
	}
}

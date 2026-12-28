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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class BreakpointStore {
	static final String FILE_NAME = RedstoneDebugger.MOD_ID + ".json";
	private static final Logger LOGGER = LoggerFactory.getLogger(RedstoneDebugger.MOD_ID);
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Codec<List<Breakpoint>> CODEC = Breakpoint.CODEC.listOf().fieldOf("breakpoints").codec();

	private final Path file;
	private final Map<GlobalPos, Breakpoint> breakpoints = new LinkedHashMap<>();
	private List<Breakpoint> all = List.of();
	private boolean unsavedBlocks;

	BreakpointStore(Path file) {
		this.file = file;
		FormerName.takeOver(file);
		this.load();
	}

	List<Breakpoint> all() {
		return this.all;
	}

	boolean stopsAt(GlobalPos position) {
		Breakpoint breakpoint = this.breakpoints.get(position);
		return breakpoint != null && breakpoint.enabled();
	}

	void toggle(GlobalPos position) {
		if (this.breakpoints.remove(position) == null) {
			this.breakpoints.put(position, Breakpoint.at(position));
		}
		this.changed();
	}

	void setEnabled(GlobalPos position, boolean enabled) {
		if (this.breakpoints.computeIfPresent(position, (key, breakpoint) -> breakpoint.withEnabled(enabled)) != null) {
			this.changed();
		}
	}

	void remove(GlobalPos position) {
		if (this.breakpoints.remove(position) != null) {
			this.changed();
		}
	}

	void clear() {
		this.breakpoints.clear();
		this.changed();
	}

	void readBlocks(MinecraftServer server) {
		boolean different = false;
		for (Map.Entry<GlobalPos, Breakpoint> entry : this.breakpoints.entrySet()) {
			GlobalPos position = entry.getKey();
			ServerLevel level = server.getLevel(position.dimension());
			LevelChunk chunk = level == null ? null : level.getChunkSource().getChunkNow(position.pos().getX() >> 4, position.pos().getZ() >> 4);
			if (chunk == null) {
				continue;
			}
			Block block = chunk.getBlockState(position.pos()).getBlock();
			if (entry.getValue().block().filter(known -> known == block).isEmpty()) {
				entry.setValue(entry.getValue().withBlock(block));
				different = true;
			}
		}
		if (different) {
			this.all = List.copyOf(this.breakpoints.values());
			this.unsavedBlocks = true;
		}
	}

	void saveBlocks() {
		if (this.unsavedBlocks) {
			this.save();
		}
	}

	private void changed() {
		this.all = List.copyOf(this.breakpoints.values());
		this.save();
	}

	private void save() {
		this.unsavedBlocks = false;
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
			CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().forEach(breakpoint -> this.breakpoints.put(breakpoint.position(), breakpoint));
			this.all = List.copyOf(this.breakpoints.values());
		} catch (IOException | JsonParseException | IllegalStateException exception) {
			LOGGER.warn("Could not read {}, starting without breakpoints", this.file, exception);
		}
	}
}

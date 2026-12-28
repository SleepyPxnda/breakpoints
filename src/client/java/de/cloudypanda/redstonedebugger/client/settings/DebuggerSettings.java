package de.cloudypanda.redstonedebugger.client.settings;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import de.cloudypanda.redstonedebugger.FormerName;
import de.cloudypanda.redstonedebugger.RedstoneDebugger;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class DebuggerSettings {
	private static final Logger LOGGER = LoggerFactory.getLogger(RedstoneDebugger.MOD_ID);
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private final Path file;
	private AccentColor color = AccentColor.RED;
	private PanelCorner corner = PanelCorner.TOP_LEFT;
	private HistoryLength historyLength = HistoryLength.MEDIUM;
	private final Set<Toggle> hidden = EnumSet.noneOf(Toggle.class);

	public DebuggerSettings(Path file) {
		this.file = file;
		boolean takenOver = FormerName.takeOver(file);
		this.load();
		if (takenOver && this.color == AccentColor.MAGENTA) {
			this.setColor(AccentColor.RED);
		}
	}

	public static Path defaultFile() {
		return FabricLoader.getInstance().getConfigDir().resolve(RedstoneDebugger.MOD_ID + ".json");
	}

	public AccentColor color() {
		return this.color;
	}

	public PanelCorner corner() {
		return this.corner;
	}

	public HistoryLength historyLength() {
		return this.historyLength;
	}

	public boolean shows(Toggle toggle) {
		return !this.hidden.contains(toggle);
	}

	public void setColor(AccentColor color) {
		this.color = color;
		this.save();
	}

	public void setCorner(PanelCorner corner) {
		this.corner = corner;
		this.save();
	}

	public void setHistoryLength(HistoryLength historyLength) {
		this.historyLength = historyLength;
		this.save();
	}

	public void setShown(Toggle toggle, boolean shown) {
		if (shown) {
			this.hidden.remove(toggle);
		} else {
			this.hidden.add(toggle);
		}
		this.save();
	}

	public void reset() {
		this.color = AccentColor.RED;
		this.corner = PanelCorner.TOP_LEFT;
		this.historyLength = HistoryLength.MEDIUM;
		this.hidden.clear();
		this.save();
	}

	private void load() {
		if (!Files.exists(this.file)) {
			return;
		}
		try {
			Stored stored = GSON.fromJson(Files.readString(this.file), Stored.class);
			if (stored == null) {
				return;
			}
			this.color = Objects.requireNonNullElse(stored.color(), AccentColor.RED);
			this.corner = Objects.requireNonNullElse(stored.corner(), PanelCorner.TOP_LEFT);
			this.historyLength = Objects.requireNonNullElse(stored.historyLength(), HistoryLength.MEDIUM);
			if (stored.hidden() != null) {
				stored.hidden().stream().filter(Objects::nonNull).forEach(this.hidden::add);
			}
		} catch (IOException | JsonParseException exception) {
			LOGGER.warn("Could not read {}, using the default settings", this.file, exception);
		}
	}

	private void save() {
		try {
			Files.createDirectories(this.file.getParent());
			Files.writeString(this.file, GSON.toJson(new Stored(this.color, this.corner, this.historyLength, List.copyOf(this.hidden))));
		} catch (IOException exception) {
			LOGGER.warn("Could not write {}", this.file, exception);
		}
	}

	private record Stored(
		@Nullable AccentColor color,
		@Nullable PanelCorner corner,
		@Nullable HistoryLength historyLength,
		@Nullable List<@Nullable Toggle> hidden
	) {
	}
}

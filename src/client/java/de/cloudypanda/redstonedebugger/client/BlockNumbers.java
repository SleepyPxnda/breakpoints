package de.cloudypanda.redstonedebugger.client;

import de.cloudypanda.redstonedebugger.client.settings.DebuggerSettings;
import de.cloudypanda.redstonedebugger.client.settings.Toggle;
import de.cloudypanda.redstonedebugger.client.ui.Canvas;
import de.cloudypanda.redstonedebugger.client.ui.Palette;
import de.cloudypanda.redstonedebugger.client.ui.Region;
import de.cloudypanda.redstonedebugger.client.ui.TextStyle;
import de.cloudypanda.redstonedebugger.debug.DebugSnapshot;
import de.cloudypanda.redstonedebugger.debug.TickChanges;
import de.cloudypanda.redstonedebugger.debug.TickDebugger;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class BlockNumbers implements HudElement {
	private static final int HEIGHT = TextStyle.CODE.lineHeight();
	private static final int NARROWEST = 20;
	private static final int PADDING = 6;
	private static final int DISTANCE = 4;
	private static final int RADIUS = 4;
	private static final int MOST_NUMBERS = 3;

	private final DebuggerSettings settings;
	private final NearestChanges nearest = new NearestChanges();

	BlockNumbers(DebuggerSettings settings) {
		this.settings = settings;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		TickDebugger debugger = TickDebugger.current();
		ClientLevel level = Minecraft.getInstance().level;
		if (debugger == null || level == null || !this.settings.shows(Toggle.NUMBERS)) {
			return;
		}
		DebugSnapshot snapshot = debugger.snapshot();
		TickChanges changes = snapshot.changesIn(level.dimension());
		Set<BlockPos> triggered = snapshot.triggeredIn(level.dimension());
		Camera camera = Minecraft.getInstance().gameRenderer.mainCamera();
		List<BlockPos> farthestFirst = this.nearest.of(changes, camera.position()).reversed();
		for (BlockPos pos : farthestFirst) {
			if (!triggered.contains(pos)) {
				draw(graphics, camera, level, pos, label(changes, pos), Palette.ON_ACCENT, Palette.INK);
			}
		}
		for (BlockPos pos : farthestFirst) {
			if (triggered.contains(pos)) {
				draw(graphics, camera, level, pos, label(changes, pos), this.settings.color().argb(), Palette.ON_ACCENT);
			}
		}
	}

	private static Component label(TickChanges changes, BlockPos pos) {
		List<Integer> numbers = changes.numbers().getOrDefault(pos, List.of());
		String shown = numbers.stream().limit(MOST_NUMBERS).map(String::valueOf).collect(Collectors.joining(", "));
		return Component.literal(numbers.size() > MOST_NUMBERS ? shown + " …" : shown);
	}

	private static void draw(GuiGraphicsExtractor graphics, Camera camera, ClientLevel level, BlockPos pos, Component label, int fill, int ink) {
		AABB bounds = BlockBounds.outline(level, pos);
		Vec3 anchor = new Vec3(bounds.getCenter().x, bounds.maxY, bounds.getCenter().z);
		if (anchor.subtract(camera.position()).dot(new Vec3(camera.forwardVector())) <= 0) {
			return;
		}
		Vec3 projected = Minecraft.getInstance().gameRenderer.projectPointToScreen(anchor);
		if (Math.abs(projected.x) > 1 || Math.abs(projected.y) > 1) {
			return;
		}
		Canvas canvas = new Canvas(graphics);
		int textWidth = canvas.textWidth(TextStyle.CODE, label);
		int width = Math.max(NARROWEST, textWidth + 2 * PADDING);
		int x = (int) Math.round((projected.x + 1) / 2 * canvas.width()) - width / 2;
		int y = (int) Math.round((1 - projected.y) / 2 * canvas.height()) - HEIGHT - DISTANCE;
		canvas.roundedFill(new Region(x, y, width, HEIGHT), RADIUS, fill);
		canvas.text(TextStyle.CODE, label, x + (width - textWidth) / 2, y, ink);
		canvas.draw();
	}
}

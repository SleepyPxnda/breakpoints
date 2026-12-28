package de.cloudypanda.redstonedebugger.client;

import de.cloudypanda.redstonedebugger.client.settings.DebuggerSettings;
import de.cloudypanda.redstonedebugger.client.settings.Toggle;
import de.cloudypanda.redstonedebugger.client.trace.StoryStep;
import de.cloudypanda.redstonedebugger.client.trace.Trace;
import de.cloudypanda.redstonedebugger.client.ui.Canvas;
import de.cloudypanda.redstonedebugger.client.ui.Palette;
import de.cloudypanda.redstonedebugger.client.ui.Region;
import de.cloudypanda.redstonedebugger.client.ui.TextStyle;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
	private static final int STEPS_AROUND_SELECTED = 128;

	private final DebuggerSettings settings;
	private final Trace trace;

	BlockNumbers(DebuggerSettings settings, Trace trace) {
		this.settings = settings;
		this.trace = trace;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		ClientLevel level = Minecraft.getInstance().level;
		List<StoryStep> steps = this.trace.story().steps();
		if (level == null || steps.isEmpty() || !this.settings.shows(Toggle.NUMBERS)) {
			return;
		}
		int selected = this.trace.selected();
		int from = Math.max(0, selected - STEPS_AROUND_SELECTED);
		int to = Math.min(steps.size(), selected + STEPS_AROUND_SELECTED + 1);
		Map<BlockPos, List<Integer>> numbers = new LinkedHashMap<>();
		for (StoryStep step : steps.subList(from, to)) {
			if (step.first().position().dimension() == level.dimension()) {
				numbers.computeIfAbsent(step.first().pos(), pos -> new ArrayList<>()).add(step.number());
			}
		}
		Camera camera = Minecraft.getInstance().gameRenderer.mainCamera();
		StoryStep current = steps.get(selected);
		numbers.forEach((pos, shown) -> {
			if (!pos.equals(current.first().pos())) {
				int color = colorOf(steps, shown, current.number());
				draw(graphics, camera, level, pos, label(shown), color, color == Palette.ON_ACCENT ? Palette.INK : Palette.ON_ACCENT);
			}
		});
		if (current.first().position().dimension() == level.dimension()) {
			Component label = Component.literal(current.number() + " ").append(current.name());
			draw(graphics, camera, level, current.first().pos(), label, current.kind().argb(), Palette.ON_ACCENT);
		}
	}

	private static int colorOf(List<StoryStep> steps, List<Integer> numbers, int current) {
		int latest = numbers.stream().filter(number -> number <= current).mapToInt(Integer::intValue).max().orElse(0);
		return latest == 0 ? Palette.ON_ACCENT : steps.get(latest - 1).kind().argb();
	}

	private static Component label(List<Integer> numbers) {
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

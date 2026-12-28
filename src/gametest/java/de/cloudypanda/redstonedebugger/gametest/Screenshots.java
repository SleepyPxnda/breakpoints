package de.cloudypanda.redstonedebugger.gametest;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.function.IntPredicate;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.util.ARGB;

@SuppressWarnings("UnstableApiUsage")
final class Screenshots {
	private static final int RELOAD_TIMEOUT = 1200;
	private static final int FOG_TOLERANCE = 16;

	private Screenshots() {
	}

	static void useLanguage(ClientGameTestContext context, String language) {
		var reload = context.computeOnClient(client -> {
			client.getLanguageManager().setSelected(language);
			client.options.languageCode = language;
			return client.reloadResourcePacks();
		});
		context.waitFor(client -> reload.isDone() && client.gui.overlay() == null, RELOAD_TIMEOUT);
	}

	static int countPixels(Path screenshot, int color, double left, double top, double right, double bottom) {
		return countMatching(screenshot, pixel -> pixel == color, left, top, right, bottom);
	}

	static int countSimilar(Path screenshot, int color, double left, double top, double right, double bottom) {
		return countMatching(screenshot, pixel -> isNear(pixel, color), left, top, right, bottom);
	}

	private static int countMatching(Path screenshot, IntPredicate matches, double left, double top, double right, double bottom) {
		BufferedImage image = read(screenshot);
		int count = 0;
		for (int y = (int) (image.getHeight() * top); y < image.getHeight() * bottom; y++) {
			for (int x = (int) (image.getWidth() * left); x < image.getWidth() * right; x++) {
				if (matches.test(image.getRGB(x, y))) {
					count++;
				}
			}
		}
		return count;
	}

	static double shareKept(Path expected, Path actual, int color, double left, double top, double right, double bottom) {
		BufferedImage original = read(expected);
		BufferedImage compared = read(actual);
		int total = 0;
		int kept = 0;
		for (int y = (int) (original.getHeight() * top); y < original.getHeight() * bottom; y++) {
			for (int x = (int) (original.getWidth() * left); x < original.getWidth() * right; x++) {
				if (isNear(original.getRGB(x, y), color)) {
					total++;
					if (isNear(compared.getRGB(x, y), color)) {
						kept++;
					}
				}
			}
		}
		return total == 0 ? 0 : kept / (double) total;
	}

	static int countTinted(Path before, Path after, int color, double left, double top, double right, double bottom) {
		BufferedImage original = read(before);
		BufferedImage tinted = read(after);
		int count = 0;
		for (int y = (int) (original.getHeight() * top); y < original.getHeight() * bottom; y++) {
			for (int x = (int) (original.getWidth() * left); x < original.getWidth() * right; x++) {
				if (isTinted(original.getRGB(x, y), tinted.getRGB(x, y), color)) {
					count++;
				}
			}
		}
		return count;
	}

	private static boolean isNear(int pixel, int color) {
		return Math.abs(ARGB.red(pixel) - ARGB.red(color)) <= FOG_TOLERANCE
			&& Math.abs(ARGB.green(pixel) - ARGB.green(color)) <= FOG_TOLERANCE
			&& Math.abs(ARGB.blue(pixel) - ARGB.blue(color)) <= FOG_TOLERANCE;
	}

	private static boolean isTinted(int before, int after, int color) {
		if (before == after || after == color) {
			return false;
		}
		float red = blend(ARGB.red(before), ARGB.red(after), ARGB.red(color));
		float green = blend(ARGB.green(before), ARGB.green(after), ARGB.green(color));
		float blue = blend(ARGB.blue(before), ARGB.blue(after), ARGB.blue(color));
		float weakest = Math.min(red, Math.min(green, blue));
		float strongest = Math.max(red, Math.max(green, blue));
		return weakest > 0.3F && strongest < 0.9F && strongest - weakest < 0.1F;
	}

	private static float blend(int before, int after, int color) {
		return color == before ? 0 : (after - before) / (float) (color - before);
	}

	private static BufferedImage read(Path screenshot) {
		try {
			return ImageIO.read(screenshot.toFile());
		} catch (IOException exception) {
			throw new UncheckedIOException(exception);
		}
	}
}

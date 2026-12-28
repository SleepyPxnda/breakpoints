package de.cloudypanda.redstonedebugger.client.trace;

import de.cloudypanda.redstonedebugger.debug.BlockChange;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Property;

public final class ChangeText {
	private static final String ARROW = " → ";
	private static final List<BooleanProperty> SIGNALS = List.of(
		BlockStateProperties.POWERED,
		BlockStateProperties.LIT,
		BlockStateProperties.EXTENDED,
		BlockStateProperties.TRIGGERED,
		BlockStateProperties.ENABLED
	);

	private ChangeText() {
	}

	public static Component describe(BlockChange change) {
		BlockState before = change.before();
		BlockState after = change.after();
		if (change.onlyOutput()) {
			return StoryText.translate("action.output");
		}
		if (!before.is(after.getBlock())) {
			return Component.literal("→ ").append(after.getBlock().getName());
		}
		if (differs(before, after, BlockStateProperties.POWER)) {
			return Component.literal(value(before, BlockStateProperties.POWER) + ARROW + value(after, BlockStateProperties.POWER));
		}
		for (BooleanProperty signal : SIGNALS) {
			if (differs(before, after, signal)) {
				return onOrOff(before.getValue(signal)).append(ARROW).append(onOrOff(after.getValue(signal)));
			}
		}
		return after.getProperties().stream()
			.filter(property -> differs(before, after, property))
			.findFirst()
			.map(property -> Component.literal(property.getName() + ARROW + value(after, property)))
			.orElseGet(Component::empty);
	}

	static boolean differs(BlockState before, BlockState after, Property<?> property) {
		return after.hasProperty(property) && !before.getValue(property).equals(after.getValue(property));
	}

	private static <T extends Comparable<T>> String value(BlockState state, Property<T> property) {
		return property.getName(state.getValue(property));
	}

	private static MutableComponent onOrOff(boolean on) {
		return Component.translatable("redstone-debugger.story." + (on ? "on" : "off"));
	}
}

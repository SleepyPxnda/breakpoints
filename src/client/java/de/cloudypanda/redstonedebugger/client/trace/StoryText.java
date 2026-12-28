package de.cloudypanda.redstonedebugger.client.trace;

import de.cloudypanda.redstonedebugger.debug.Actor;
import de.cloudypanda.redstonedebugger.debug.BlockChange;
import de.cloudypanda.redstonedebugger.debug.Cause;
import de.cloudypanda.redstonedebugger.debug.History;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public final class StoryText {
	private static final List<BooleanProperty> SWITCHES = List.of(
		BlockStateProperties.POWERED,
		BlockStateProperties.LIT,
		BlockStateProperties.TRIGGERED,
		BlockStateProperties.ENABLED
	);

	private StoryText() {
	}

	public static Component name(BlockChange change) {
		BlockState before = change.before();
		BlockState after = change.after();
		boolean appears = before.isAir() || before.is(Blocks.MOVING_PISTON);
		BlockState named = appears && !after.isAir() ? after : before;
		return name(named.getBlock());
	}

	public static Component name(Block block) {
		return block == Blocks.MOVING_PISTON ? translate("moving_block") : block.getName();
	}

	public static Component reason(BlockChange change, History history) {
		Cause cause = change.cause();
		Actor actor = cause.actor();
		if (cause.kind() == Cause.Kind.BLOCK_EVENT && actor != null && actor.kind() == Actor.Kind.BLOCK && !change.pos().equals(actor.pos())) {
			return translate("reason.moved_by", name(actor));
		}
		Optional<BlockChange> parent = history.find(cause.parent());
		if (parent.isEmpty() && (cause.hasParent() || actor == null)) {
			return translate("reason.unknown");
		}
		Component source = parent.map(StoryText::name).orElseGet(() -> name(actor));
		return switch (cause.kind()) {
			case DIRECT -> parent.isPresent() ? translate("reason.same_action") : translate("reason.by", source);
			case NEIGHBOR_UPDATE, BLOCK_EVENT -> translate("reason.triggered", source);
			case SCHEDULED_TICK -> parent.filter(started -> started.position().equals(change.position())).isPresent()
				? translate(cause.delay() == 1 ? "reason.later.one" : "reason.later", cause.delay())
				: translate(cause.delay() == 1 ? "reason.after.one" : "reason.after", cause.delay(), source);
			case MOVEMENT_FINISHED -> translate(cause.delay() == 1 ? "reason.moved.one" : "reason.moved", cause.delay());
		};
	}

	static Component action(BlockChange first, BlockChange last) {
		BlockState before = first.before();
		BlockState after = last.after();
		if (after.is(Blocks.MOVING_PISTON)) {
			return translate("action.starts_moving");
		}
		if (before.is(Blocks.MOVING_PISTON)) {
			return translate("action.arrives");
		}
		if (!before.is(after.getBlock())) {
			return before.isAir() || after.isAir()
				? translate(before.isAir() ? "action.appears" : "action.disappears")
				: translate("action.becomes", after.getBlock().getName());
		}
		if (ChangeText.differs(first.before(), first.after(), BlockStateProperties.POWER)) {
			int from = first.after().getValue(BlockStateProperties.POWER);
			int to = after.getValue(BlockStateProperties.POWER);
			if (to == 0) {
				return translate("action.off");
			}
			return translate("action.signal", from == to ? String.valueOf(to) : from + "–" + to);
		}
		if (ChangeText.differs(before, after, BlockStateProperties.EXTENDED)) {
			return translate(after.getValue(BlockStateProperties.EXTENDED) ? "action.extends" : "action.retracts");
		}
		if (ChangeText.differs(before, after, BlockStateProperties.OPEN)) {
			return translate(after.getValue(BlockStateProperties.OPEN) ? "action.opens" : "action.closes");
		}
		for (BooleanProperty property : SWITCHES) {
			if (ChangeText.differs(before, after, property)) {
				return translate(after.getValue(property) ? "action.on" : "action.off");
			}
		}
		return ChangeText.describe(last);
	}

	private static Component name(Actor actor) {
		Component name = actor.name();
		return name == null ? translate(actor.kind() == Actor.Kind.RANDOM_TICK ? "actor.random_tick" : "actor.other") : name;
	}

	static Component translate(String key, Object... arguments) {
		return Component.translatable("breakpoints.story." + key, arguments);
	}
}

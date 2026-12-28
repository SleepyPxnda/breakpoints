package de.cloudypanda.redstonedebugger.debug;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;

public record Breakpoint(GlobalPos position, boolean enabled, Optional<Block> block) {
	static final Codec<Breakpoint> CODEC = RecordCodecBuilder.create(fields -> fields.group(
		GlobalPos.MAP_CODEC.forGetter(Breakpoint::position),
		Codec.BOOL.optionalFieldOf("enabled", true).forGetter(Breakpoint::enabled),
		BuiltInRegistries.BLOCK.byNameCodec().lenientOptionalFieldOf("block").forGetter(Breakpoint::block)
	).apply(fields, Breakpoint::new));

	static Breakpoint at(GlobalPos position) {
		return new Breakpoint(position, true, Optional.empty());
	}

	public BlockPos pos() {
		return this.position.pos();
	}

	Breakpoint withEnabled(boolean enabled) {
		return new Breakpoint(this.position, enabled, this.block);
	}

	Breakpoint withBlock(Block block) {
		return new Breakpoint(this.position, this.enabled, Optional.of(block));
	}
}

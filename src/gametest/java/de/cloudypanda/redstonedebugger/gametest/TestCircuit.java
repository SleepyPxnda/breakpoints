package de.cloudypanda.redstonedebugger.gametest;

import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

final class TestCircuit {
	private static final int FIRST_ITEM_ID = 1_000_000;
	private static final List<Item> ITEMS = List.of(Items.REDSTONE, Items.COBBLESTONE, Items.GOLD_INGOT);

	private final BlockPos observer;
	private final BlockPos hopper;
	private final BlockPos barrel;

	TestCircuit(BlockPos observer) {
		this.observer = observer;
		this.hopper = observer.offset(5, -1, 0);
		this.barrel = this.hopper.below(2);
	}

	BlockPos lamp() {
		return this.observer.west(2);
	}

	BlockPos piston() {
		return this.observer.east(2);
	}

	BlockPos pushedBlock() {
		return this.observer.east(3);
	}

	void build(ServerLevel level) {
		for (int x = -2; x <= 4; x++) {
			this.place(level, this.observer.offset(x, -1, 0), Blocks.SMOOTH_STONE.defaultBlockState());
		}
		this.place(level, this.barrel, Blocks.BARREL.defaultBlockState());
		this.place(level, this.hopper.below(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
		this.place(level, this.hopper, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
		this.place(level, this.lamp(), Blocks.REDSTONE_LAMP.defaultBlockState());
		this.place(level, this.observer.west(), Blocks.REPEATER.defaultBlockState().setValue(RepeaterBlock.FACING, Direction.EAST));
		this.place(level, this.piston(), Blocks.STICKY_PISTON.defaultBlockState().setValue(DirectionalBlock.FACING, Direction.EAST));
		this.place(level, this.pushedBlock(), Blocks.STONE.defaultBlockState());
		for (int index = 0; index < ITEMS.size(); index++) {
			this.dropItem(level, index);
		}
		this.place(level, this.observer, Blocks.OBSERVER.defaultBlockState().setValue(DirectionalBlock.FACING, Direction.EAST));
		this.place(level, this.observer.east(), Blocks.OBSERVER.defaultBlockState().setValue(DirectionalBlock.FACING, Direction.WEST));
	}

	void clear(ServerLevel level) {
		this.items(level).forEach(ItemEntity::discard);
		this.positions().forEach(pos -> level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS));
	}

	String describe(ServerLevel level) {
		StringBuilder description = new StringBuilder();
		for (BlockPos pos : this.positions()) {
			BlockState state = level.getBlockState(pos);
			if (!state.isAir()) {
				description.append(pos.subtract(this.observer).toShortString()).append(' ').append(state);
				BlockEntity blockEntity = level.getBlockEntity(pos);
				if (blockEntity != null) {
					description.append(' ').append(blockEntity.saveWithoutMetadata(level.registryAccess()));
				}
				description.append('\n');
			}
		}
		for (ItemEntity item : this.items(level)) {
			description.append(item.getId()).append(' ').append(item.getItem())
				.append(" at ").append(item.position())
				.append(" moving ").append(item.getDeltaMovement())
				.append(" age ").append(item.getAge()).append('\n');
		}
		return description.toString();
	}

	boolean delivered(ServerLevel level) {
		return level.getBlockEntity(this.barrel) instanceof Container container && !container.isEmpty();
	}

	private void place(ServerLevel level, BlockPos pos, BlockState state) {
		level.setBlock(pos, state, Block.UPDATE_ALL);
	}

	private void dropItem(ServerLevel level, int index) {
		double x = this.observer.getX() + 4.2 + index * 0.25;
		double y = this.observer.getY();
		double z = this.observer.getZ() + 0.3 + index * 0.2;
		ItemEntity item = new ItemEntity(level, x, y, z, new ItemStack(ITEMS.get(index), 8), 0, 0, 0);
		item.setId(FIRST_ITEM_ID + index);
		level.addFreshEntity(item);
	}

	private List<BlockPos> positions() {
		return BlockPos.betweenClosedStream(this.observer.offset(-3, -4, -1), this.observer.offset(7, 1, 1)).map(BlockPos::immutable).toList();
	}

	private List<ItemEntity> items(ServerLevel level) {
		return level.getEntitiesOfClass(ItemEntity.class, new AABB(this.observer).inflate(8)).stream()
			.sorted(Comparator.comparingInt(ItemEntity::getId))
			.toList();
	}
}

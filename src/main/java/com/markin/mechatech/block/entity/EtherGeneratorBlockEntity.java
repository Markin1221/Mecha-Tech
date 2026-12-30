package com.markin.mechatech.block.entity;

import com.markin.mechatech.items.ModItems;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Gerador de Éter: igual ao de combustão, mas queima Cristal de Éter e gera 10x mais. */
public class EtherGeneratorBlockEntity extends CombustionGeneratorBlockEntity {
	public EtherGeneratorBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.ETHER_GENERATOR, pos, state, 200, 1024);
	}

	@Override
	protected int burnDuration(Level level, ItemStack fuel) {
		return fuel.is(ModItems.ETHER_CRYSTAL) ? 2400 : 0;
	}

	@Override
	public Component getDisplayName() {
		return Component.translatable("container.mechatech.ether_generator");
	}
}

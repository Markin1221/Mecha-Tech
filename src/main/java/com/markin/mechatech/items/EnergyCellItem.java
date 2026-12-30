package com.markin.mechatech.items;

import java.util.function.Consumer;

import com.markin.mechatech.component.ModComponents;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** Célula de Energia: carrega na Estação de Recarga e abastece um mecha com clique direito. */
public class EnergyCellItem extends Item {
	public static final int MAX = 40000;

	public EnergyCellItem(Properties properties) {
		super(properties.stacksTo(1).component(ModComponents.EXO_ENERGY, 0));
	}

	public static int energy(ItemStack stack) {
		return stack.getOrDefault(ModComponents.EXO_ENERGY, 0);
	}

	@Override
	public boolean isBarVisible(ItemStack stack) {
		return true;
	}

	@Override
	public int getBarWidth(ItemStack stack) {
		return Math.round(13f * energy(stack) / MAX);
	}

	@Override
	public int getBarColor(ItemStack stack) {
		return 0x4FE8D6;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		tooltip.accept(Component.translatable("tooltip.mechatech.mecha_energy", energy(stack), MAX).withColor(0x7DF9E8));
	}
}

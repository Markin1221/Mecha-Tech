package com.markin.mechatech.mecha;

import java.util.List;

import net.minecraft.world.item.crafting.Ingredient;

/**
 * Variante de uma peça (ex: Torso Blindado, Braço Broca) com atributos base e custo.
 * Atributos: peso, blindagem, força, velocidade, energia (EM/s), capacidade (só torso: peso máximo).
 */
public record PartVariant(String id, PartType type, int weight, int armor, int power, int speed, int energy,
						  int capacity, int time, List<Cost> cost) {

	public record Cost(Ingredient ingredient, int count) {}

	/** Peça gigante gasta mais material: x1 até 130%, x2 até 190%, x3 acima. */
	public static int costFactor(int scale) {
		return scale <= 130 ? 1 : scale <= 190 ? 2 : 3;
	}

	/** Só cai de inimigos: não aparece na Forja. */
	public boolean exclusive() {
		return cost.isEmpty();
	}

	public static Cost cost(net.minecraft.world.level.ItemLike item, int count) {
		return new Cost(Ingredient.of(item), count);
	}
}

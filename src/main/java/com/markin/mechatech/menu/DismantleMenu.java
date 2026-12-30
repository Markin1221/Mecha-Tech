package com.markin.mechatech.menu;

import java.util.Random;

import com.markin.mechatech.block.entity.PartForgeBlockEntity;
import com.markin.mechatech.entity.MechaWreck;
import com.markin.mechatech.items.ModItems;
import com.markin.mechatech.mecha.MechaData;
import com.markin.mechatech.mecha.MechaExtra;
import com.markin.mechatech.mecha.MechaPartData;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/**
 * Puzzle de desmontagem: 9 parafusos piscam numa ordem e o jogador repete. Acertou tudo = peça inteira.
 * Errou = metade das vezes a peça vira sucata; senão, tenta de novo com outra ordem.
 */
public class DismantleMenu extends AbstractContainerMenu {
	public static final int PART = 0, STEP = 1, LENGTH = 2, SEED = 3, RESULT = 4;
	/** RESULT: 0 nada, 1 soltou a peça, 2 errou, 3 a peça quebrou. */
	public static final int[] ORDER = {5, 2, 3, 0, 4, 1};

	private final MechaWreck wreck; // null no cliente
	public final ContainerData data;

	public DismantleMenu(int id, Inventory inventory) {
		this(id, inventory, null);
	}

	public DismantleMenu(int id, Inventory inventory, MechaWreck wreck) {
		super(ModMenus.DISMANTLE, id);
		this.wreck = wreck;
		this.data = new SimpleContainerData(5);
		addDataSlots(data);
		if (wreck != null) next(0);
	}

	/** A ordem dos parafusos sai da semente, igual no servidor e no cliente. */
	public static int[] sequence(int seed, int length) {
		Random r = new Random(seed);
		int[] s = new int[length];
		for (int i = 0; i < length; i++) {
			do s[i] = r.nextInt(9); while (i > 0 && s[i] == s[i - 1]);
		}
		return s;
	}

	private void next(int result) {
		data.set(RESULT, result);
		data.set(STEP, 0);
		data.set(SEED, 1 + wreck.level().getRandom().nextInt(32000));
		data.set(LENGTH, 2 + wreck.tier());
		data.set(PART, -1);
		for (int i : ORDER) if (MechaData.present(wreck.data().parts().get(i))) {
			data.set(PART, i);
			return;
		}
	}

	@Override
	public boolean clickMenuButton(Player player, int bolt) {
		if (wreck == null || bolt < 0 || bolt > 8 || data.get(PART) < 0) return false;
		int part = data.get(PART), step = data.get(STEP);
		if (sequence(data.get(SEED), data.get(LENGTH))[step] == bolt) {
			player.level().playSound(null, wreck.blockPosition(), SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.PLAYERS, 0.5f, 1.2f + step * 0.15f);
			if (step + 1 < data.get(LENGTH)) {
				data.set(STEP, step + 1);
				return true;
			}
			give(player, part, true);
			next(1);
		} else if (player.getRandom().nextBoolean()) {
			player.level().playSound(null, wreck.blockPosition(), SoundEvents.ITEM_BREAK.value(), SoundSource.PLAYERS, 1f, 0.7f);
			give(player, part, false);
			next(3);
		} else {
			player.level().playSound(null, wreck.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.4f, 1.6f);
			next(2);
		}
		return true;
	}

	private void give(Player player, int part, boolean intact) {
		MechaPartData d = wreck.data().parts().get(part);
		MechaExtra look = wreck.data().extra();
		wreck.takePart(part);
		// Peça de inimigo vem usada: precisa de conserto na Montadora ou na Estação
		ItemStack s = intact ? PartForgeBlockEntity.createPart(d.def(), d.withWear(20 + player.getRandom().nextInt(40)), look)
			: new ItemStack(ModItems.MECHA_SCRAP, 1 + wreck.tier());
		if (!player.getInventory().add(s)) player.drop(s, false);
		for (InteractionHand h : InteractionHand.values()) {
			if (!player.getItemInHand(h).is(ModItems.DISMANTLE_KEY)) continue;
			player.getItemInHand(h).hurtAndBreak(1, player, h == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
			break;
		}
	}

	@Override
	public boolean stillValid(Player player) {
		return wreck == null || !wreck.isRemoved() && wreck.distanceTo(player) < 8 && player.isHolding(ModItems.DISMANTLE_KEY);
	}

	@Override
	public void removed(Player player) {
		super.removed(player);
		if (wreck != null && wreck.user == player) wreck.user = null;
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		return ItemStack.EMPTY;
	}
}

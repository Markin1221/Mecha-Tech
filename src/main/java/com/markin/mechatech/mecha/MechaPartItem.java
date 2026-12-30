package com.markin.mechatech.mecha;

import java.util.function.Consumer;

import com.markin.mechatech.ModSounds;
import com.markin.mechatech.component.ModComponents;
import com.markin.mechatech.items.ModItems;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** Item de peça de mecha. A variante e a escala ficam no componente MECHA_PART. */
public class MechaPartItem extends Item {
	public final PartType type;

	public MechaPartItem(PartType type, Properties properties) {
		super(properties.stacksTo(1));
		this.type = type;
	}

	@Override
	public Component getName(ItemStack stack) {
		MechaPartData data = stack.get(ModComponents.MECHA_PART);
		if (data != null && data.def() != null) {
			Component name = Component.translatable("part.mechatech." + data.variant());
			return data.level() == 0 ? name : name.copy().append(" +" + data.level());
		}
		return super.getName(stack);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
								Consumer<Component> tooltip, TooltipFlag flag) {
		MechaPartData d = stack.get(ModComponents.MECHA_PART);
		if (d == null || d.def() == null) {
			tooltip.accept(Component.translatable("tooltip.mechatech.part_blank").withStyle(ChatFormatting.GRAY));
			return;
		}
		tooltip.accept(Component.translatable("tooltip.mechatech.part_scale", d.scale()).withStyle(ChatFormatting.DARK_AQUA));
		if (d.level() > 0) tooltip.accept(Component.translatable("tooltip.mechatech.part_level", d.level()).withStyle(ChatFormatting.LIGHT_PURPLE));
		if (d.wear() > 0) tooltip.accept(d.broken() ? Component.translatable("part.mechatech.broken").withStyle(ChatFormatting.RED)
			: Component.translatable("tooltip.mechatech.part_wear", d.wear()).withStyle(ChatFormatting.YELLOW));
		line(tooltip, "weight", d.weight(), ChatFormatting.GRAY);
		if (d.armor() > 0) line(tooltip, "armor", d.armor(), ChatFormatting.BLUE);
		if (d.power() > 0) line(tooltip, "power", d.power(), ChatFormatting.RED);
		if (d.speed() > 0) line(tooltip, "speed", d.speed(), ChatFormatting.GREEN);
		if (d.capacity() > 0) line(tooltip, "capacity", d.capacity(), ChatFormatting.GOLD);
		if (d.energy() > 0) line(tooltip, "energy", d.energy(), ChatFormatting.AQUA);
	}

	/** Kit de Melhoria no cursor + clique direito na peça: sobe um nível (gasta 1, 2 e 3 kits). */
	@Override
	public boolean overrideOtherStackedOnMe(ItemStack part, ItemStack held, Slot slot, ClickAction action, Player player, SlotAccess cursor) {
		MechaPartData d = part.get(ModComponents.MECHA_PART);
		if (action != ClickAction.SECONDARY || !held.is(ModItems.UPGRADE_KIT) || d == null || d.def() == null || !slot.allowModification(player)) return false;
		if (d.level() < MechaPartData.MAX_LEVEL && held.getCount() > d.level()) {
			held.shrink(d.level() + 1);
			part.set(ModComponents.MECHA_PART, d.upgraded());
			slot.setChanged();
			player.playSound(ModSounds.UPGRADE, 0.8f, 1f);
		}
		return true;
	}

	private static void line(Consumer<Component> tooltip, String key, int value, ChatFormatting color) {
		tooltip.accept(Component.translatable("stat.mechatech." + key, value).withStyle(color));
	}
}

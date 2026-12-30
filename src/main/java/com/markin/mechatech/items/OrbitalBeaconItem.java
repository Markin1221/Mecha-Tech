package com.markin.mechatech.items;

import java.util.function.Consumer;

import com.markin.mechatech.component.ModComponents;
import com.markin.mechatech.entity.MechaEntity;
import com.markin.mechatech.entity.ModEntities;
import com.markin.mechatech.mecha.MechaData;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Guarda um mecha em órbita (clique nele) e o derruba onde o jogador mirar. */
public class OrbitalBeaconItem extends Item {
	public OrbitalBeaconItem(Properties properties) {
		super(properties.stacksTo(1));
	}

	public static void store(ItemStack beacon, MechaData d) {
		beacon.set(ModComponents.MECHA_DATA, d);
		beacon.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
		ItemStack beacon = player.getItemInHand(hand);
		MechaData d = beacon.get(ModComponents.MECHA_DATA);
		if (d == null) return fail(sp, "message.mechatech.orbital_empty");
		if (!(player.pick(48, 1f, false) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return InteractionResult.FAIL;
		BlockPos p = hit.getBlockPos().relative(hit.getDirection());
		if (sl.dimensionType().hasCeiling() || sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()) > p.getY()) return fail(sp, "message.mechatech.need_sky");
		MechaEntity m = ModEntities.MECHA.create(sl, EntitySpawnReason.SPAWN_ITEM_USE);
		if (m == null) return InteractionResult.FAIL;
		m.setData(d);
		float yaw = player.getYRot() + 180f;
		m.snapTo(p.getX() + 0.5, p.getY() + 150, p.getZ() + 0.5, yaw, 0);
		m.yBodyRot = m.yHeadRot = yaw;
		m.startDrop(p.getY());
		if (!sl.addFreshEntity(m)) return InteractionResult.FAIL;
		beacon.remove(ModComponents.MECHA_DATA);
		beacon.remove(DataComponents.ENCHANTMENT_GLINT_OVERRIDE);
		player.getCooldowns().addCooldown(beacon, 100);
		return InteractionResult.SUCCESS;
	}

	private static InteractionResult fail(ServerPlayer p, String key) {
		p.sendOverlayMessage(Component.translatable(key));
		return InteractionResult.FAIL;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		MechaData d = stack.get(ModComponents.MECHA_DATA);
		tooltip.accept(d == null ? Component.translatable("tooltip.mechatech.orbital_beacon.empty").withStyle(ChatFormatting.GRAY)
			: Component.translatable("tooltip.mechatech.orbital_beacon.full", d.scale()).withStyle(ChatFormatting.AQUA));
	}
}

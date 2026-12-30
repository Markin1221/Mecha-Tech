package com.markin.mechatech.items;

import java.util.function.Consumer;

import com.markin.mechatech.entity.InvasionEntity;
import com.markin.mechatech.entity.ModEntities;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/** Chama a invasão mecha no lugar clicado (gasta o item). */
public class WarBeaconItem extends Item {
	public WarBeaconItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		if (!(ctx.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
		BlockPos p = ctx.getClickedPos().relative(ctx.getClickedFace());
		String error = level.getDifficulty() == Difficulty.PEACEFUL ? "message.mechatech.peaceful"
			: level.dimensionType().hasCeiling() || level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()) > p.getY() ? "message.mechatech.need_sky"
			: !level.getEntitiesOfClass(InvasionEntity.class, new AABB(p).inflate(160)).isEmpty() ? "message.mechatech.invasion_near" : null;
		if (error != null) {
			if (ctx.getPlayer() instanceof ServerPlayer sp) sp.sendOverlayMessage(Component.translatable(error));
			return InteractionResult.FAIL;
		}
		InvasionEntity e = ModEntities.INVASION.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
		if (e == null) return InteractionResult.FAIL;
		e.snapTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0, 0);
		level.addFreshEntity(e);
		ctx.getItemInHand().consume(1, ctx.getPlayer());
		return InteractionResult.SUCCESS;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
		tooltip.accept(Component.translatable("tooltip.mechatech.war_beacon").withStyle(ChatFormatting.RED));
	}
}

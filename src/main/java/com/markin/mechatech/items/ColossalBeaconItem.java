package com.markin.mechatech.items;

import com.markin.mechatech.colossal.ColossalEntities;
import com.markin.mechatech.colossal.ColossalEntity;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

/** Chama o mecha colossal no lugar clicado, de frente pra quem chamou. */
public class ColossalBeaconItem extends Item {
	public ColossalBeaconItem(Properties properties) {
		super(properties.stacksTo(1));
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		if (!(ctx.getLevel() instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
		ColossalEntity c = ColossalEntities.COLOSSAL.create(sl, EntitySpawnReason.SPAWN_ITEM_USE);
		if (c == null) return InteractionResult.FAIL;
		Vec3 at = ctx.getClickLocation();
		float yaw = ctx.getRotation() + 180;
		c.snapTo(at.x, at.y, at.z, yaw, 0);
		c.yBodyRot = c.yHeadRot = yaw;
		if (!sl.addFreshEntity(c)) return InteractionResult.FAIL;
		ctx.getItemInHand().consume(1, ctx.getPlayer());
		if (ctx.getPlayer() instanceof net.minecraft.server.level.ServerPlayer p) p.sendOverlayMessage(Component.translatable("message.mechatech.colossal_ready"));
		return InteractionResult.SUCCESS;
	}
}

package com.markin.mechatech.colossal;

import com.markin.mechatech.MechaTech;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Registro do mecha colossal. */
public final class ColossalEntities {
	// Caixa mínima de propósito: quem anda sobre o relevo é ColossalEntity.move e quem leva tiro são as partes
	public static final EntityType<ColossalEntity> COLOSSAL = register("colossal", EntityType.Builder.<ColossalEntity>of(ColossalEntity::new, MobCategory.MISC)
		.sized(0.1f, 0.1f).eyeHeight(27).clientTrackingRange(16).updateInterval(1).fireImmune().noLootTable());
	public static final EntityType<ColossalPart> PART = register("colossal_part", EntityType.Builder.<ColossalPart>of(ColossalPart::new, MobCategory.MISC)
		.sized(1, 1).clientTrackingRange(16).updateInterval(Integer.MAX_VALUE).fireImmune().noSave().noSummon().noLootTable());

	/** Socos do colossal quebram blocos (desligado por padrão). */
	public static final GameRule<Boolean> GRIEFING = GameRuleBuilder.forBoolean(false).category(GameRuleCategory.MISC).buildAndRegister(MechaTech.id("colossal_griefing"));

	private ColossalEntities() { }

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MechaTech.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	public static void initialize() {
		FabricDefaultAttributeRegistry.register(COLOSSAL, ColossalEntity.createAttributes());
		PayloadTypeRegistry.serverboundPlay().register(ColossalActionPayload.TYPE, ColossalActionPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(ColossalFxPayload.TYPE, ColossalFxPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ColossalActionPayload.TYPE, (msg, ctx) -> ctx.server().execute(() -> {
			if (!(ctx.player().getVehicle() instanceof ColossalEntity c)) return;
			switch (msg.action()) {
				case ColossalActionPayload.PRESS, ColossalActionPayload.PRESS_SKILL -> c.press(ctx.player(), msg.action() + 1);
				case ColossalActionPayload.RELEASE, ColossalActionPayload.RELEASE_SKILL -> c.release(ctx.player(), msg.action() - 1);
				case ColossalActionPayload.GROUP -> c.nextGroup(ctx.player());
				case ColossalActionPayload.REPAIR, ColossalActionPayload.REPAIR_END -> c.repair(ctx.player(), msg.action() == ColossalActionPayload.REPAIR);
				case ColossalActionPayload.SEAT -> c.nextSeat(ctx.player());
				case ColossalActionPayload.VIEW_NEAR, ColossalActionPayload.VIEW_FAR -> c.view(ctx.player(), msg.action() == ColossalActionPayload.VIEW_FAR);
				default -> { }
			}
		}));
		ServerPlayerEvents.LEAVE.register(ColossalEntity::leave);
		// Tripulante está protegido lá dentro
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, source, amount) -> !(e.getVehicle() instanceof ColossalEntity) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY));
	}
}

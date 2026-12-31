package com.markin.mechatech.network;

import com.markin.mechatech.MechaTech;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Servidor → clientes por perto: momento de um ataque, transformação ou morte. Só visual. */
public record MobFxPayload(int entity, int event, int ticks, float size, Vec3 dir) implements CustomPacketPayload {
	/** ANIM = golpe animado sem aviso (ticks até acertar, size = ataque de MechaRig, 0 cancela); PLASMA = tiro saiu (size = carga 0..1, dir = direção, ticks = lado).
	 * WINDUP = aviso antes do golpe; SLASH = corte em arco; DASH = avanço; SLAM = pancada no chão; TRANSFORM = 2ª fase; BLAST = explosão final. */
	public static final int WINDUP = 0, SLASH = 1, DASH = 2, SLAM = 3, TRANSFORM = 4, BLAST = 5, ANIM = 6, PLASMA = 7;
	public static final CustomPacketPayload.Type<MobFxPayload> TYPE = new CustomPacketPayload.Type<>(MechaTech.id("mob_fx"));
	public static final StreamCodec<RegistryFriendlyByteBuf, MobFxPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, MobFxPayload::entity, ByteBufCodecs.VAR_INT, MobFxPayload::event, ByteBufCodecs.VAR_INT, MobFxPayload::ticks,
		ByteBufCodecs.FLOAT, MobFxPayload::size, Vec3.STREAM_CODEC, MobFxPayload::dir, MobFxPayload::new);

	/** Vetor que só leva o lado do braço (0 esquerdo, 1 direito). */
	public static Vec3 side(int side) { return new Vec3(side, 0, 0); }

	public static void send(Entity e, int event, int ticks, double size, Vec3 dir) {
		MobFxPayload msg = new MobFxPayload(e.getId(), event, ticks, (float) size, dir);
		for (ServerPlayer p : PlayerLookup.tracking(e)) ServerPlayNetworking.send(p, msg);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}

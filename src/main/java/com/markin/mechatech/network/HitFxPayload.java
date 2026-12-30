package com.markin.mechatech.network;

import com.markin.mechatech.MechaTech;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Servidor → clientes por perto: um golpe acertou. O cliente só desenha; dano e combo já foram decididos. */
public record HitFxPayload(int target, int attacker, Vec3 point, Vec3 dir, boolean crit, int combo) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<HitFxPayload> TYPE = new CustomPacketPayload.Type<>(MechaTech.id("hit_fx"));
	public static final StreamCodec<RegistryFriendlyByteBuf, HitFxPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, HitFxPayload::target, ByteBufCodecs.VAR_INT, HitFxPayload::attacker,
		Vec3.STREAM_CODEC, HitFxPayload::point, Vec3.STREAM_CODEC, HitFxPayload::dir,
		ByteBufCodecs.BOOL, HitFxPayload::crit, ByteBufCodecs.VAR_INT, HitFxPayload::combo, HitFxPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}

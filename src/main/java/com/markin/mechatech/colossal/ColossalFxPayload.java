package com.markin.mechatech.colossal;

import com.markin.mechatech.MechaTech;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/** Servidor → clientes por perto: o golpe do membro limb acertou alguém (size = força) ou o chão (size = raio). Só visual e a pausa do impacto. */
public record ColossalFxPayload(int entity, int kind, int limb, Vec3 at, Vec3 dir, float size) implements CustomPacketPayload {
	public static final int HIT = 0, GROUND = 1;
	public static final CustomPacketPayload.Type<ColossalFxPayload> TYPE = new CustomPacketPayload.Type<>(MechaTech.id("colossal_fx"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ColossalFxPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, ColossalFxPayload::entity, ByteBufCodecs.VAR_INT, ColossalFxPayload::kind, ByteBufCodecs.VAR_INT, ColossalFxPayload::limb,
		Vec3.STREAM_CODEC, ColossalFxPayload::at, Vec3.STREAM_CODEC, ColossalFxPayload::dir, ByteBufCodecs.FLOAT, ColossalFxPayload::size, ColossalFxPayload::new);

	static void send(ColossalEntity e, int kind, int limb, Vec3 at, Vec3 dir, float size) {
		ColossalFxPayload p = new ColossalFxPayload(e.getId(), kind, limb, at, dir, size);
		PlayerLookup.tracking(e).forEach(s -> ServerPlayNetworking.send(s, p));
	}

	@Override
	public Type<? extends CustomPacketPayload> type() { return TYPE; }
}

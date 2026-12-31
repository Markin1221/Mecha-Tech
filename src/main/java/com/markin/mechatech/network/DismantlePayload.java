package com.markin.mechatech.network;

import com.markin.mechatech.MechaTech;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Cliente → servidor: desmontando a carcaça. BOLT soltou um parafuso, SLIP a chave escorregou, PULL está puxando a peça (value 0..1), LET_GO largou. */
public record DismantlePayload(int wreck, int part, int action, float value) implements CustomPacketPayload {
	public static final int BOLT = 0, SLIP = 1, PULL = 2, LET_GO = 3;
	public static final CustomPacketPayload.Type<DismantlePayload> TYPE = new CustomPacketPayload.Type<>(MechaTech.id("dismantle"));
	public static final StreamCodec<RegistryFriendlyByteBuf, DismantlePayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, DismantlePayload::wreck, ByteBufCodecs.VAR_INT, DismantlePayload::part,
		ByteBufCodecs.VAR_INT, DismantlePayload::action, ByteBufCodecs.FLOAT, DismantlePayload::value, DismantlePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}

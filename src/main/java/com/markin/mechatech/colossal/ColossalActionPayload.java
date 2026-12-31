package com.markin.mechatech.colossal;

import com.markin.mechatech.MechaTech;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Cliente → servidor: tripulante do colossal apertou ou soltou um botão, trocou de posto, de parte comandada (cabeça) ou de câmera, ou está consertando. */
public record ColossalActionPayload(int action) implements CustomPacketPayload {
	public static final int PRESS = 0, PRESS_SKILL = 1, RELEASE = 2, RELEASE_SKILL = 3, SEAT = 4, GROUP = 5, VIEW_NEAR = 6, VIEW_FAR = 7, REPAIR = 8, REPAIR_END = 9;
	public static final CustomPacketPayload.Type<ColossalActionPayload> TYPE = new CustomPacketPayload.Type<>(MechaTech.id("colossal_action"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ColossalActionPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, ColossalActionPayload::action, ColossalActionPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() { return TYPE; }
}

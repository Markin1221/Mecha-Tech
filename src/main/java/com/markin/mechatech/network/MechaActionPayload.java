package com.markin.mechatech.network;

import com.markin.mechatech.MechaTech;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Cliente → servidor: piloto usou uma habilidade do mecha ou da bota da exo. */
public record MechaActionPayload(int action) implements CustomPacketPayload {
	/** 0 e 1 = habilidades do mecha, 2 = Overdrive; 20 e 21 = soltou o botão da habilidade 0/1; os outros são da bota da exo-armadura. */
	public static final int OVERDRIVE = 2, DOUBLE_JUMP = 10, JET = 11, RELEASE = 20;
	public static final CustomPacketPayload.Type<MechaActionPayload> TYPE = new CustomPacketPayload.Type<>(MechaTech.id("mecha_action"));
	public static final StreamCodec<RegistryFriendlyByteBuf, MechaActionPayload> CODEC =
		StreamCodec.composite(ByteBufCodecs.VAR_INT, MechaActionPayload::action, MechaActionPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}

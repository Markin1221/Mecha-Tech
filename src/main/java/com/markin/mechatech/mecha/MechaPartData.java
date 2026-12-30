package com.markin.mechatech.mecha;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Dados guardados no item-peça: variante, escala (80% a 260%) e desgaste (0 = nova, 100 = quebrada). */
public record MechaPartData(String variant, int scale, int wear) {
	public static final int MIN_SCALE = 80, MAX_SCALE = 260, STEP = 10;

	public MechaPartData(String variant, int scale) {
		this(variant, scale, 0);
	}

	public MechaPartData withWear(int w) {
		return new MechaPartData(variant, scale, Math.max(0, Math.min(100, w)));
	}

	public boolean broken() {
		return wear >= 100;
	}

	public static final Codec<MechaPartData> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.STRING.fieldOf("variant").forGetter(MechaPartData::variant),
		Codec.INT.optionalFieldOf("scale", 100).forGetter(MechaPartData::scale),
		Codec.INT.optionalFieldOf("wear", 0).forGetter(MechaPartData::wear)
	).apply(i, MechaPartData::new));

	public static final StreamCodec<RegistryFriendlyByteBuf, MechaPartData> STREAM_CODEC = StreamCodec.composite(
		ByteBufCodecs.STRING_UTF8, MechaPartData::variant,
		ByteBufCodecs.VAR_INT, MechaPartData::scale,
		ByteBufCodecs.VAR_INT, MechaPartData::wear,
		MechaPartData::new);

	public PartVariant def() {
		return MechaParts.byId(variant);
	}

	private float s() { return scale / 100f; }

	// Peça maior = mais pesada, mais forte e blindada, mas mais lenta (e vice-versa)
	public int weight() { PartVariant v = def(); return v == null ? 0 : Math.round(v.weight() * s() * s()); }
	public int armor() { PartVariant v = def(); return v == null ? 0 : Math.round(v.armor() * s()); }
	public int power() { PartVariant v = def(); return v == null || broken() ? 0 : Math.round(v.power() * s()); }
	public int speed() { PartVariant v = def(); return v == null ? 0 : broken() ? 0 : Math.round(v.speed() * Math.max(0.5f, 2f - s())); }
	public int energy() { PartVariant v = def(); return v == null ? 0 : Math.round(v.energy() * s()); }
	public int capacity() { PartVariant v = def(); return v == null ? 0 : Math.round(v.capacity() * s() * s()); }
}

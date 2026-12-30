package com.markin.mechatech.mecha;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * O que é do mecha inteiro e não de uma peça: núcleo (0 básico, 1 reforçado, 2 éter), cores (-1 = original),
 * dono (UUID, "" = livre) e vida em % (pra não curar ao empacotar).
 */
public record MechaExtra(int core, int primary, int accent, int light, String owner, int health) {
	public static final MechaExtra DEFAULT = new MechaExtra(0, -1, -1, -1, "", 100);

	public static final Codec<MechaExtra> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.INT.optionalFieldOf("core", 0).forGetter(MechaExtra::core),
		Codec.INT.optionalFieldOf("primary", -1).forGetter(MechaExtra::primary),
		Codec.INT.optionalFieldOf("accent", -1).forGetter(MechaExtra::accent),
		Codec.INT.optionalFieldOf("light", -1).forGetter(MechaExtra::light),
		Codec.STRING.optionalFieldOf("owner", "").forGetter(MechaExtra::owner),
		Codec.INT.optionalFieldOf("health", 100).forGetter(MechaExtra::health)
	).apply(i, MechaExtra::new));

	public MechaExtra withCore(int c) { return new MechaExtra(c, primary, accent, light, owner, health); }
	public MechaExtra withOwner(String o) { return new MechaExtra(core, primary, accent, light, o, health); }
	public MechaExtra withHealth(int h) { return new MechaExtra(core, primary, accent, light, owner, h); }

	/** layer: 0 = placas, 1 = detalhes, 2 = luzes. */
	public MechaExtra paint(int layer, int rgb) {
		return new MechaExtra(core, layer == 0 ? rgb : primary, layer == 1 ? rgb : accent, layer == 2 ? rgb : light, owner, health);
	}

	String encode() { return core + "," + primary + "," + accent + "," + light + "," + owner + "," + health; }

	static MechaExtra decode(String s) {
		String[] p = s.split(",", -1);
		try {
			return new MechaExtra(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]), p[4], Integer.parseInt(p[5]));
		} catch (RuntimeException e) {
			return DEFAULT;
		}
	}
}

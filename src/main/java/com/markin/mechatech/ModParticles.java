package com.markin.mechatech;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;

/** Partículas próprias (texturas em textures/particle, cor escolhida na hora pelo efeito). */
public final class ModParticles {
	public static final SimpleParticleType HIT_BURST = register("hit_burst"), HIT_STREAK = register("hit_streak"),
		HIT_SPARK = register("hit_spark"), HIT_RING = register("hit_ring"),
		SLASH = register("slash"), GROUND_CRACK = register("ground_crack"), SCORCH = register("scorch");

	private ModParticles() { }

	private static SimpleParticleType register(String name) {
		return Registry.register(BuiltInRegistries.PARTICLE_TYPE, MechaTech.id(name), FabricParticleTypes.simple());
	}

	public static void initialize() { }
}

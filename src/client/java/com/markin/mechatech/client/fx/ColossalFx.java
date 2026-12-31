package com.markin.mechatech.client.fx;

import com.markin.mechatech.ModSounds;
import com.markin.mechatech.client.fx.FxParticle.Style;
import com.markin.mechatech.colossal.ColossalEntity;
import com.markin.mechatech.colossal.ColossalFxPayload;
import com.markin.mechatech.colossal.ColossalLimb;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Golpes do colossal: energia juntando na ponta do membro, rastro, impacto, onda no chão e propulsores. */
public final class ColossalFx {
	public static final int BLUE = 0x58E6FF;
	private static final Vec3 UP = new Vec3(0, 1, 0);

	private ColossalFx() { }

	static void register() {
		ColossalEntity.FX = ColossalFx::limb;
		ClientPlayNetworking.registerGlobalReceiver(ColossalFxPayload.TYPE, (msg, ctx) -> impact(msg));
	}

	private static Vec3 any(RandomSource r) { return new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize(); }

	private static void limb(ColossalEntity e, ColossalLimb a) {
		if (!(e.level() instanceof ClientLevel level)) return;
		RandomSource r = level.getRandom();
		Vec3 f = e.tip(a, 1);
		if (!MobFx.near(f, 90)) return;
		float c = a.charge(1);
		if (c > 0) {
			for (int i = HitFx.scaled(r, 2 + Math.round(4 * c)); i > 0; i--) {
				Vec3 d = any(r).scale(2.5 + 2.5 * r.nextFloat());
				HitFx.add(level, f.add(d), d.scale(-0.13), Style.CHARGE, 0.16f + 0.16f * c, 7, i % 3 == 0 ? 0xFFFFFF : BLUE);
			}
			if (Math.round(c * ColossalLimb.FULL) == 4) sound(level, f, ModSounds.PLASMA_CHARGE, 3f, 0.6f);
			if (c >= 1 && e.tickCount % 6 == 0) HitFx.add(level, f, Vec3.ZERO, Style.BURST, 2.4f, 4, BLUE);
		}
		if (a.act() == ColossalLimb.Act.LEAP && !e.onGround()) for (int i = HitFx.scaled(r, 5); i > 0; i--) { // jato saindo das solas
			Vec3 d = any(r).scale(0.5);
			HitFx.add(level, f.add(d), d.scale(0.2).add(0, -0.9, 0), Style.STREAK, 1.4f + r.nextFloat() * 1.4f, 7, i % 2 == 0 ? 0xFFFFFF : BLUE);
			if (i % 2 == 0) level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, f.x, f.y - 0.5, f.z, d.x * 0.2, -0.2, d.z * 0.2);
		}
		if (a.striking()) for (int i = HitFx.scaled(r, 7); i > 0; i--) {
			Vec3 d = any(r).scale(1.6);
			HitFx.add(level, f.add(d), Vec3.directionFromRotation(0, e.yBodyRot).scale(-0.5).add(d.scale(0.05)), Style.STREAK, 1.2f + r.nextFloat() * 1.6f, 6, i % 2 == 0 ? 0xFFFFFF : BLUE);
		}
	}

	private static void impact(ColossalFxPayload msg) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) return;
		if (level.getEntity(msg.entity()) instanceof ColossalEntity e) e.stall(msg.limb());
		RandomSource r = level.getRandom();
		Vec3 at = msg.at();
		float s = msg.size();
		if (msg.kind() == ColossalFxPayload.HIT) {
			HitFx.add(level, at, Vec3.ZERO, Style.BURST, 4f + 2 * s, 7, 0xFFFFFF);
			HitFx.add(level, at, Vec3.ZERO, Style.BURST, 6f + 3 * s, 9, BLUE);
			HitFx.add(level, at, msg.dir(), Style.RING, 7f + 4 * s, 11, 0xFFFFFF);
			HitFx.add(level, at.add(msg.dir()), msg.dir(), Style.RING, 5f + 3 * s, 14, BLUE);
			for (int i = HitFx.scaled(r, 26); i > 0; i--) {
				Vec3 d = any(r).add(msg.dir().scale(0.6));
				HitFx.add(level, at.add(d), d.scale(0.5 + 0.5 * r.nextFloat()), i % 2 == 0 ? Style.STREAK : Style.SPARK, i % 2 == 0 ? 1.8f : 0.24f, 9 + r.nextInt(8), i % 3 == 0 ? 0xFFFFFF : BLUE);
			}
			sound(level, at, ModSounds.HIT_IMPACT, 3f, 0.55f);
			sound(level, at, ModSounds.HIT_CRIT, 2.5f, 0.5f);
			sound(level, at, ModSounds.BLAST, 2f, 1.1f);
			MobFx.shakeAt(at, 0.8f + 0.3f * s, 70);
			return;
		}
		Vec3 feet = new Vec3(at.x, Math.floor(at.y - 1) + 0.1, at.z);
		for (int i = 0; i < 6 && !level.getBlockState(BlockPos.containing(feet)).getCollisionShape(level, BlockPos.containing(feet)).isEmpty(); i++) feet = feet.add(0, 1, 0);
		BlockState ground = level.getBlockState(BlockPos.containing(feet).below());
		HitFx.add(level, feet, UP, Style.GROUND, s * 0.8f, 100, BLUE);
		HitFx.add(level, feet.add(0, 0.04, 0), UP, Style.RING, s * 1.5f, 14, 0xFFFFFF);
		HitFx.add(level, feet.add(0, 0.06, 0), UP, Style.RING, s * 1.1f, 18, BLUE);
		HitFx.add(level, at, Vec3.ZERO, Style.BURST, s * 0.8f, 7, BLUE);
		for (int i = HitFx.scaled(r, 60); i > 0; i--) {
			double t = r.nextFloat() * Math.PI * 2, d = s * (0.2 + 0.7 * r.nextFloat());
			Vec3 p = feet.add(Math.cos(t) * d, 0.1, Math.sin(t) * d);
			if (!ground.isAir()) level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), p.x, p.y, p.z, Math.cos(t) * 0.3, 0.4 + r.nextFloat() * 0.5, Math.sin(t) * 0.3);
			if (i % 3 == 0) level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, p.x, p.y, p.z, Math.cos(t) * 0.12, 0.05, Math.sin(t) * 0.12);
			if (i % 4 == 0) HitFx.add(level, p, new Vec3(Math.cos(t) * 0.1, 0.6 + r.nextFloat() * 0.4, Math.sin(t) * 0.1), Style.STREAK, 1.5f, 9, i % 8 == 0 ? 0xFFFFFF : BLUE);
		}
		sound(level, at, ModSounds.SLAM, 4f, 0.55f);
		sound(level, at, ModSounds.BLAST, 2.5f, 0.6f);
		MobFx.shakeAt(at, 1.1f, 80);
	}

	private static void sound(ClientLevel level, Vec3 p, SoundEvent s, float volume, float pitch) { level.playLocalSound(p.x, p.y, p.z, s, SoundSource.NEUTRAL, volume, pitch, false); }
}

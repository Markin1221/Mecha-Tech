package com.markin.mechatech.client.fx;

import com.markin.mechatech.ModSounds;
import com.markin.mechatech.client.fx.FxParticle.Style;
import com.markin.mechatech.entity.MechaAnim;
import com.markin.mechatech.entity.MechaLike;
import com.markin.mechatech.entity.PlasmaEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Plasma (carga, disparo e impacto) e poeira dos passos. Tudo no cliente. */
public final class PlasmaFx implements MechaAnim.Fx {
	private static final Vec3 UP = new Vec3(0, 1, 0);

	private PlasmaFx() { }

	static void register() {
		MechaAnim.FX = new PlasmaFx();
		PlasmaEntity.IMPACT = PlasmaFx::impact;
	}

	private static int hot(int color) { return ARGB.srgbLerp(0.65f, 0xFF000000 | color, 0xFFFFFFFF); }
	private static Vec3 dir(RandomSource r) { return new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize(); }

	/** 0..1: quanto do tiro já juntou. */
	public static float level(MechaAnim a, float pt) {
		return a.plasma < 0 ? 0 : Math.min(1, (a.plasma + pt) / a.plasmaMax);
	}

	// ===== Carga =====
	/** Zumbido que sobe de tom e volume junto com a carga. */
	private static final class Hum extends AbstractTickableSoundInstance {
		private final LivingEntity mecha;
		private final MechaAnim a;

		Hum(LivingEntity mecha, MechaAnim a) {
			super(ModSounds.PLASMA_CHARGE, mecha.getSoundSource(), RandomSource.create());
			this.mecha = mecha;
			this.a = a;
			looping = true;
			delay = 0;
			tick();
		}

		@Override
		public void tick() {
			if (a.plasma < 0 || mecha.isRemoved()) {
				stop();
				return;
			}
			float c = level(a, 0);
			volume = 0.35f + 0.75f * c;
			pitch = 0.6f + 1.1f * c;
			x = mecha.getX();
			y = mecha.getY() + 1;
			z = mecha.getZ();
		}
	}

	static void start(LivingEntity mecha, MechaAnim a) {
		Minecraft.getInstance().getSoundManager().play(new Hum(mecha, a));
	}

	@Override
	public void charge(LivingEntity e, MechaAnim a) {
		Vec3 tip = a.muzzle();
		if (tip == null || !MobFx.near(tip, 48)) return;
		ClientLevel level = (ClientLevel) e.level();
		RandomSource r = level.getRandom();
		float c = level(a, 0), s = ((MechaLike) e).layout().torso;
		int color = MobFx.color((MechaLike) e), hot = hot(color);
		boolean cockpit = Minecraft.getInstance().options.getCameraType().isFirstPerson() && Minecraft.getInstance().player.getVehicle() == e;
		// Energia sugada pro cano, girando
		for (int i = HitFx.scaled(r, 2 + Math.round(4 * c)); i > 0; i--) {
			Vec3 d = dir(r).scale(s * (0.7 + r.nextFloat() * 0.6)), swirl = a.tipDir.cross(d).scale(0.06);
			HitFx.add(level, tip.add(d), d.scale(-0.17).add(swirl), i % 3 == 0 && !cockpit ? Style.STREAK : Style.CHARGE, (i % 3 == 0 && !cockpit ? 0.35f : 0.07f) * s * (0.6f + 0.6f * c), 6, i % 2 == 0 ? hot : color);
		}
		if (a.plasma == a.plasmaMax) { // cheio: estalo e anel avisando
			HitFx.add(level, tip, Vec3.ZERO, Style.BURST, 0.9f * s, 5, 0xFFFFFF);
			HitFx.add(level, tip, a.tipDir, Style.RING, 1.1f * s, 8, hot);
			level.playLocalSound(tip.x, tip.y, tip.z, ModSounds.READY, e.getSoundSource(), 0.5f, 1.8f, false);
		}
	}

	// ===== Disparo =====
	static void fire(ClientLevel level, LivingEntity e, MechaAnim a, float charge, Vec3 dir) {
		Vec3 tip = a.muzzle() != null ? a.muzzle() : e.getEyePosition().add(dir.scale(e.getBbWidth()));
		RandomSource r = level.getRandom();
		float s = ((MechaLike) e).layout().torso * (1 + charge * 0.9f), flash = Math.max(0.35f, FxConfig.INSTANCE.flash / 100f);
		int color = MobFx.color((MechaLike) e), hot = hot(color);
		boolean mine = Minecraft.getInstance().player != null && Minecraft.getInstance().player.getVehicle() == e;
		boolean cockpit = mine && Minecraft.getInstance().options.getCameraType().isFirstPerson();
		if (cockpit) flash *= 0.55f; // colado na câmera: não pode tapar a mira
		if (MobFx.near(tip, 64)) {
			HitFx.add(level, tip.add(dir.scale(0.15 * s)), Vec3.ZERO, Style.BURST, 1.35f * s * flash, 5, color);
			HitFx.add(level, tip.add(dir.scale(0.2 * s)), Vec3.ZERO, Style.BURST, 0.8f * s * flash, 4, 0xFFFFFF);
			// Anéis de choque atravessados no cano, um atrás do outro
			for (int i = 0; i < (charge > 0 ? 4 : 2); i++) HitFx.add(level, tip.add(dir.scale(0.45 * s * i)), dir, Style.RING, s * (1.15f - 0.22f * i), 7 + i * 2, i % 2 == 0 ? 0xFFFFFF : color);
			for (int i = HitFx.scaled(r, charge > 0 ? 22 : 10); i > 0; i--) {
				Vec3 v = dir.add(dir(r).scale(0.35)).normalize();
				HitFx.add(level, tip.add(v.scale(0.2 * s)), v.scale(0.6 + r.nextFloat() * 0.5), i % 3 == 0 || cockpit ? Style.SPARK : Style.STREAK, (i % 3 == 0 || cockpit ? 0.1f : 0.55f) * s, 5 + r.nextInt(4), i % 2 == 0 ? hot : color);
			}
			// Gás quente escapando pra trás do braço
			for (int i = HitFx.scaled(r, charge > 0 ? 8 : 3); i > 0; i--) level.addParticle(ParticleTypes.SMOKE, tip.x, tip.y, tip.z, -dir.x * 0.08 + r.nextGaussian() * 0.03, 0.04, -dir.z * 0.08 + r.nextGaussian() * 0.03);
		}
		if (mine) HitFx.shake(0.4f + 0.5f * charge);
		else MobFx.shakeAt(tip, 0.3f + 0.4f * charge, 14);
		SoundSource src = e.getSoundSource();
		level.playLocalSound(tip.x, tip.y, tip.z, charge > 0 ? ModSounds.PLASMA_BIG : ModSounds.PLASMA_FIRE, src, charge > 0 ? 2.2f : 1.5f, 0.95f + r.nextFloat() * 0.1f, false);
	}

	// ===== Impacto =====
	private static void impact(PlasmaEntity e) {
		ClientLevel level = (ClientLevel) e.level();
		RandomSource r = level.getRandom();
		Vec3 at = e.position(), n = new Vec3(e.face().step());
		float s = e.size() * 5.5f; // raio da explosão
		int color = e.color(), hot = hot(color);
		if (MobFx.near(at, 64)) {
			float flash = Math.max(0.35f, FxConfig.INSTANCE.flash / 100f);
			HitFx.add(level, at.add(n.scale(0.1)), Vec3.ZERO, Style.BURST, s * 1.25f * flash, 6, color);
			HitFx.add(level, at.add(n.scale(0.15)), Vec3.ZERO, Style.BURST, s * 0.75f * flash, 5, 0xFFFFFF);
			HitFx.add(level, at.add(n.scale(0.05)), n, Style.RING, s * 1.7f, 11, 0xFFFFFF);
			HitFx.add(level, at.add(n.scale(0.09)), n, Style.RING, s * 1.25f, 14, color);
			for (int i = HitFx.scaled(r, Math.round(9 + s * 7)); i > 0; i--) {
				Vec3 d = dir(r);
				if (d.dot(n) < 0) d = d.subtract(n.scale(2 * d.dot(n))); // só pro lado de fora da parede
				if (i % 2 == 0) HitFx.add(level, at.add(d.scale(s * 0.2)), d.scale(0.35 + s * 0.3), Style.STREAK, s * (0.4f + r.nextFloat() * 0.35f), 6 + r.nextInt(4), i % 4 == 0 ? 0xFFFFFF : hot);
				else HitFx.add(level, at, d.scale(0.12 + s * 0.1).add(0, 0.12, 0), Style.SPARK, 0.05f + s * 0.05f, 12 + r.nextInt(12), i % 3 == 0 ? hot : color);
			}
			BlockPos under = BlockPos.containing(at.subtract(n.scale(0.1)));
			if (!level.getBlockState(under).getCollisionShape(level, under).isEmpty()) { // queimado só onde tem bloco
				HitFx.add(level, at.add(n.scale(0.018)), n, Style.SCORCH, s * 0.95f, 140, 0xFFFFFF);
				HitFx.add(level, at.add(n.scale(0.026)), n, Style.GROUND, s * 0.7f, 40, color);
			}
		}
		MobFx.shakeAt(at, Math.min(0.9f, 0.18f + s * 0.17f), 8 + s * 4);
		level.playLocalSound(at.x, at.y, at.z, ModSounds.PLASMA_HIT, e.getSoundSource(), Math.min(2.4f, 0.8f + s * 0.45f), Mth.clamp(1.25f - s * 0.12f, 0.65f, 1.2f) + r.nextFloat() * 0.1f, false);
	}

	// ===== Passos =====
	@Override
	public void step(LivingEntity e, Vec3 at, float size, boolean landing) {
		if (!MobFx.near(at, 40 + size * 12) || !(e.level() instanceof ClientLevel level)) return;
		RandomSource r = level.getRandom();
		BlockState ground = level.getBlockState(BlockPos.containing(at.x, at.y - 0.2, at.z));
		if (ground.getRenderShape() != RenderShape.INVISIBLE) for (int i = HitFx.scaled(r, Math.round((landing ? 26 : 5) * size)); i > 0; i--) {
			double t = r.nextFloat() * Math.PI * 2, d = (landing ? 0.9 : 0.25) * size * (0.4 + 0.6 * r.nextFloat());
			level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x + Math.cos(t) * d, at.y + 0.1, at.z + Math.sin(t) * d, Math.cos(t) * 0.12 * size, 0.08 + 0.08 * size * r.nextFloat(), Math.sin(t) * 0.12 * size);
			if (i % (landing ? 3 : 4) == 0) level.addParticle(ParticleTypes.POOF, at.x + Math.cos(t) * d, at.y + 0.1, at.z + Math.sin(t) * d, Math.cos(t) * 0.05 * size, 0.01, Math.sin(t) * 0.05 * size);
		}
		level.playLocalSound(at.x, at.y, at.z, landing ? ModSounds.SLAM : ModSounds.STEP, e.getSoundSource(), landing ? 0.7f : 0.3f * size, Mth.clamp(1.45f - 0.25f * size, 0.6f, 1.4f) + r.nextFloat() * 0.1f, false);
		if (size > 3) MobFx.shakeAt(at, landing ? 0.8f : 0.3f, 60); // colossal: o chão inteiro sente
		else if (landing) MobFx.shakeAt(at, 0.45f, 12);
	}

	/** Falha elétrica: faíscas saltando do corpo enquanto ele morre. */
	static void shortCircuit(ClientLevel level, LivingEntity e) {
		if (!MobFx.near(e.position(), 48) || e.deathTime % 5 > 1) return;
		RandomSource r = level.getRandom();
		Vec3 at = new Vec3(e.getRandomX(0.4), e.getY() + e.getBbHeight() * (0.2 + 0.7 * r.nextFloat()), e.getRandomZ(0.4));
		HitFx.add(level, at, Vec3.ZERO, Style.BURST, 0.5f, 3, 0xCFF4FF);
		for (int i = HitFx.scaled(r, 7); i > 0; i--) HitFx.add(level, at, dir(r).scale(0.2).add(0, 0.12, 0), i % 3 == 0 ? Style.STREAK : Style.SPARK, i % 3 == 0 ? 0.4f : 0.08f, 8 + r.nextInt(8), i % 2 == 0 ? 0xFFFFFF : 0x9FE8FF);
		if (e.deathTime % 5 == 0) level.playLocalSound(at.x, at.y, at.z, ModSounds.LASER, e.getSoundSource(), 0.35f, 1.6f + r.nextFloat() * 0.4f, false);
	}
}

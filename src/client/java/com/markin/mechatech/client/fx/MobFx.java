package com.markin.mechatech.client.fx;

import com.markin.mechatech.ModSounds;
import com.markin.mechatech.client.fx.FxParticle.Style;
import com.markin.mechatech.entity.HostileMecha;
import com.markin.mechatech.entity.MechaAnim;
import com.markin.mechatech.entity.MechaLike;
import com.markin.mechatech.entity.MechaRig;
import net.minecraft.world.entity.LivingEntity;
import com.markin.mechatech.mecha.MechaLayout;
import com.markin.mechatech.network.MobFxPayload;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Efeitos dos ataques, da 2ª fase e da morte dos mechas. */
public final class MobFx {
	private static final Vec3 UP = new Vec3(0, 1, 0);

	private MobFx() { }

	static void register() {
		ClientPlayNetworking.registerGlobalReceiver(MobFxPayload.TYPE, (msg, ctx) -> play(msg));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (mc.level == null || mc.isPaused()) return;
			for (Entity e : mc.level.entitiesForRendering()) {
				if (e instanceof HostileMecha m && near(m.position(), 48)) ambient(mc.level, m);
				if (e instanceof MechaLike && e instanceof LivingEntity l && l.deathTime > 0 && l.deathTime < HostileMecha.DEATH_BLAST) PlasmaFx.shortCircuit(mc.level, l);
			}
		});
	}

	/** Cor das luzes do mecha (a 2ª fase troca a cor). */
	public static int color(MechaLike m) {
		int c = m instanceof HostileMecha h && h.overdrive() && h.kind().rage != 0 ? h.kind().rage : m.data().extra().light();
		return c < 0 ? 0x6FF0E0 : c;
	}

	static boolean near(Vec3 p, double r) {
		return Minecraft.getInstance().gameRenderer.getMainCamera().position().distanceToSqr(p) < r * r;
	}

	private static Vec3 randomDir(RandomSource r) {
		return new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize();
	}

	private static Vec3 inside(HostileMecha m) {
		return new Vec3(m.getRandomX(0.45), m.getRandomY(), m.getRandomZ(0.45));
	}

	// ===== Contínuos: carga antes do golpe, aura da 2ª fase e luz vazando na morte =====
	private static void ambient(ClientLevel level, HostileMecha m) {
		RandomSource r = level.getRandom();
		MechaAnim a = m.anim();
		int color = color(m), hot = ARGB.srgbLerp(0.6f, 0xFF000000 | color, 0xFFFFFFFF);
		float w = m.getBbWidth(), h = m.getBbHeight();
		Vec3 chest = m.position().add(0, h * 0.6, 0);
		if (m.deathTime > 0) {
			if (m.deathTime > 10 && m.deathTime < HostileMecha.DEATH_BLAST) { // raios de luz saindo das rachaduras
				for (int i = HitFx.scaled(r, 1 + m.deathTime / 8); i > 0; i--) {
					Vec3 d = randomDir(r);
					HitFx.add(level, inside(m).add(d.scale(w * 0.3)), d.scale(0.35), Style.STREAK, w * (0.5f + r.nextFloat() * 0.6f), 6, i % 2 == 0 ? 0xFFFFFF : hot);
				}
			} else if (m.deathTime >= HostileMecha.DEATH_BLAST) { // dissolvendo
				for (int i = HitFx.scaled(r, 9); i > 0; i--) HitFx.add(level, inside(m), new Vec3(r.nextGaussian() * 0.03, 0.05 + r.nextFloat() * 0.08, r.nextGaussian() * 0.03),
					Style.MOTE, 0.06f + r.nextFloat() * 0.09f, 16 + r.nextInt(16), i % 3 == 0 ? 0xFFFFFF : i % 3 == 1 ? hot : color);
			}
			return;
		}
		if (a.windup > 0 && a.plasma < 0) { // o plasma tem a carga dele no cano
			// energia correndo pro peito
			for (int i = HitFx.scaled(r, 4); i > 0; i--) {
				Vec3 d = randomDir(r).scale(w * (0.9 + r.nextFloat() * 0.8));
				HitFx.add(level, chest.add(d), d.scale(-0.16), Style.CHARGE, 0.07f + r.nextFloat() * 0.07f, 7, i % 2 == 0 ? hot : color);
			}
			if (a.windup == 3) { // brilho no olho logo antes do golpe
				MechaLayout l = m.kind().layout;
				Vec3 eye = m.position().add(0, l.eyeY, 0).add(Vec3.directionFromRotation(0, m.yBodyRot).scale(0.3 - l.eyeZ));
				HitFx.add(level, eye, Vec3.ZERO, Style.BURST, 0.35f * l.head + 0.15f, 5, 0xFFFFFF);
				HitFx.add(level, eye, Vec3.ZERO, Style.BURST, 0.6f * l.head + 0.25f, 6, color);
			}
		}
		if (m.overdrive() && m.kind().rage != 0) {
			for (int i = HitFx.scaled(r, 2); i > 0; i--) HitFx.add(level, inside(m), new Vec3(0, 0.07 + r.nextFloat() * 0.06, 0), Style.MOTE, 0.05f + r.nextFloat() * 0.08f, 12 + r.nextInt(8), i % 2 == 0 ? hot : color);
		}
	}

	// ===== Momentos =====
	private static void play(MobFxPayload msg) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null || !(level.getEntity(msg.entity()) instanceof Entity e) || !(e instanceof MechaLike m)) return;
		RandomSource r = level.getRandom();
		MechaAnim a = m.anim();
		// na transformação a cor nova ainda pode não ter sincronizado
		int color = msg.event() == MobFxPayload.TRANSFORM && m instanceof HostileMecha b ? b.kind().rage : color(m);
		int hot = ARGB.srgbLerp(0.6f, 0xFF000000 | color, 0xFFFFFFFF);
		float w = e.getBbWidth(), h = e.getBbHeight(), size = msg.size();
		Vec3 feet = e.position().add(0, 0.06, 0), chest = e.position().add(0, h * 0.55, 0), dir = msg.dir();
		boolean see = near(chest, 64);
		switch (msg.event()) {
			case MobFxPayload.WINDUP -> {
				int id = Math.round(msg.size()), arm = (int) dir.x;
				if (id == MechaRig.PLASMA) {
					a.startPlasma(arm, msg.ticks());
					if (e instanceof HostileMecha) a.startWindup(msg.ticks());
					PlasmaFx.start((LivingEntity) e, a);
					return;
				}
				a.startWindup(msg.ticks());
				if (!a.base.isEmpty() && id != MechaRig.NONE) a.play(id, arm, msg.ticks());
				// o som dura 23 ticks: o tom ajusta pra terminar junto com o golpe
				sound(level, chest, ModSounds.CHARGE, 0.9f, Mth.clamp(23f / msg.ticks(), 0.7f, 2f));
			}
			case MobFxPayload.ANIM -> {
				int id = Math.round(size);
				if (id == MechaRig.NONE) a.cancel();
				else if (!a.base.isEmpty()) {
					a.play(id, (int) dir.x, msg.ticks());
					if (id == MechaRig.SHOT) a.plasma = -1;
					if (id == MechaRig.ROAR && m.layout().frame == MechaLayout.Frame.BEAST) sound(level, chest, ModSounds.ROAR, 1.6f, 1f);
				}
			}
			case MobFxPayload.PLASMA -> {
				a.firePlasma(msg.ticks(), size);
				PlasmaFx.fire(level, (LivingEntity) e, a, size, dir);
			}
			case MobFxPayload.DASH -> {
				a.dash = msg.ticks();
				if (see) for (int i = HitFx.scaled(r, 10); i > 0; i--) {
					Vec3 v = dir.scale(-0.5 - r.nextFloat() * 0.4);
					HitFx.add(level, new Vec3(e.getRandomX(0.6), e.getRandomY(), e.getRandomZ(0.6)), v, Style.STREAK, w * (0.5f + r.nextFloat() * 0.5f), 6, i % 2 == 0 ? hot : color);
				}
			}
			case MobFxPayload.SLASH -> {
				if (!see) return;
				Vec3 side = dir.cross(UP).normalize();
				Vec3 normal = UP.add(side.scale((r.nextFloat() - 0.5) * 1.1)).normalize();
				HitFx.slash(level, chest, dir, normal, size, 6, color);
				HitFx.slash(level, chest.add(normal.scale(0.05)), dir, normal, size * 0.93f, 5, 0xFFFFFF);
				for (int i = HitFx.scaled(r, 10); i > 0; i--) {
					Vec3 d = dir.yRot((r.nextFloat() - 0.5f) * 2.4f);
					HitFx.add(level, chest.add(d.scale(size * 0.85)), d.add(0, 0.2, 0).scale(0.2), Style.SPARK, 0.06f + r.nextFloat() * 0.07f, 8 + r.nextInt(6), i % 2 == 0 ? hot : color);
				}
			}
			case MobFxPayload.SLAM -> {
				if (see) {
					HitFx.add(level, feet, UP, Style.GROUND, size * 0.9f, 60, color);
					HitFx.add(level, feet.add(0, 0.03, 0), UP, Style.RING, size * 1.15f, 12, 0xFFFFFF);
					HitFx.add(level, feet.add(0, 0.05, 0), UP, Style.RING, size * 0.8f, 15, color);
					HitFx.add(level, feet.add(0, 0.6, 0), Vec3.ZERO, Style.BURST, size * 0.4f, 6, color);
					for (int i = HitFx.scaled(r, 26); i > 0; i--) {
						double t = r.nextFloat() * Math.PI * 2, d = size * (0.2 + 0.7 * r.nextFloat());
						Vec3 p = feet.add(Math.cos(t) * d, 0.1, Math.sin(t) * d);
						if (i % 3 == 0) HitFx.add(level, p, new Vec3(0, 0.4 + r.nextFloat() * 0.3, 0), Style.STREAK, 0.6f + r.nextFloat() * 0.8f, 8, i % 2 == 0 ? 0xFFFFFF : hot);
						else HitFx.add(level, p, new Vec3(Math.cos(t) * 0.12, 0.25 + r.nextFloat() * 0.2, Math.sin(t) * 0.12), Style.SPARK, 0.08f + r.nextFloat() * 0.1f, 12 + r.nextInt(10), i % 2 == 0 ? hot : color);
					}
				}
				shakeAt(feet, 0.9f, size + 10);
				sound(level, feet, ModSounds.SLAM, 1.6f, 0.9f + r.nextFloat() * 0.15f);
			}
			case MobFxPayload.TRANSFORM -> {
				a.hit((net.minecraft.world.entity.LivingEntity) e, UP, true);
				if (!a.base.isEmpty()) {
					a.play(MechaRig.ROAR, 1, 11);
					if (m.layout().frame == MechaLayout.Frame.BEAST) sound(level, chest, ModSounds.ROAR, 2.2f, 0.85f);
				}
				if (see) {
					explosion(level, r, chest, feet, size, color, hot, 26);
					for (int i = HitFx.scaled(r, 18); i > 0; i--) {
						double t = r.nextFloat() * Math.PI * 2;
						HitFx.add(level, feet.add(Math.cos(t) * w * 0.7, r.nextFloat() * h * 0.4, Math.sin(t) * w * 0.7), new Vec3(0, 0.5 + r.nextFloat() * 0.5, 0), Style.STREAK, 0.8f + r.nextFloat() * w, 10, i % 3 == 0 ? 0xFFFFFF : color);
					}
				}
				shakeAt(chest, 1f, 24);
				sound(level, chest, ModSounds.OVERDRIVE, 2f, 0.85f);
				sound(level, chest, ModSounds.BLAST, 1.4f, 1.1f);
			}
			case MobFxPayload.BLAST -> {
				if (see) explosion(level, r, chest, feet, size, color, hot, 36);
				shakeAt(chest, 1.1f, 26);
				sound(level, chest, ModSounds.BLAST, 2f, 0.9f + r.nextFloat() * 0.1f);
			}
			default -> { }
		}
	}

	private static void explosion(ClientLevel level, RandomSource r, Vec3 at, Vec3 feet, float size, int color, int hot, int lines) {
		HitFx.add(level, at, Vec3.ZERO, Style.BURST, size * 1.1f, 8, color);
		HitFx.add(level, at, Vec3.ZERO, Style.BURST, size * 0.7f, 7, 0xFFFFFF);
		HitFx.add(level, feet, UP, Style.RING, size * 1.8f, 14, color);
		HitFx.add(level, at, new Vec3(r.nextGaussian(), 0.4, r.nextGaussian()), Style.RING, size * 1.4f, 11, 0xFFFFFF);
		HitFx.add(level, at, new Vec3(r.nextGaussian(), 0.4, r.nextGaussian()), Style.RING, size * 1.1f, 13, hot);
		for (int i = HitFx.scaled(r, lines); i > 0; i--) {
			Vec3 d = randomDir(r);
			if (i % 2 == 0) HitFx.add(level, at.add(d.scale(size * 0.25)), d.scale(0.8 + r.nextFloat() * 0.6), Style.STREAK, size * (0.35f + r.nextFloat() * 0.35f), 7 + r.nextInt(4), i % 4 == 0 ? 0xFFFFFF : hot);
			else HitFx.add(level, at, d.scale(0.35).add(0, 0.15, 0), Style.SPARK, 0.1f + r.nextFloat() * 0.12f, 14 + r.nextInt(12), color);
		}
	}

	static void shakeAt(Vec3 p, float amount, double range) {
		double d = Minecraft.getInstance().gameRenderer.getMainCamera().position().distanceTo(p);
		if (d < range) HitFx.shake(amount * (1 - (float) (d / range) * 0.8f));
	}

	private static void sound(ClientLevel level, Vec3 p, SoundEvent s, float volume, float pitch) {
		level.playLocalSound(p.x, p.y, p.z, s, SoundSource.HOSTILE, volume, pitch, false);
	}
}

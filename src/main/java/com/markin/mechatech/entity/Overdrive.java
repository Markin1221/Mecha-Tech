package com.markin.mechatech.entity;

import java.util.List;

import com.markin.mechatech.ModSounds;
import com.markin.mechatech.network.MobFxPayload;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Especial do Overdrive: muda conforme o chassi do mecha. */
public final class Overdrive {
	/** Barra cheia e duração em ticks. */
	public static final int FULL = 1000, DURATION = 300;
	public static final DustParticleOptions RED = new DustParticleOptions(0xFF2818, 1.2f);

	private Overdrive() { }

	static void start(ServerLevel level, MechaEntity m, Player p) {
		float dmg = 16 + m.data().power();
		level.playSound(null, m.blockPosition(), ModSounds.OVERDRIVE, p.getSoundSource(), 2f, 1f);
		level.sendParticles(ParticleTypes.EXPLOSION, m.getX(), m.getY() + 1, m.getZ(), 4, 1, 0.5, 1, 0);
		level.sendParticles(RED, m.getX(), m.getY() + m.layout().torsoBottom, m.getZ(), 80, m.getBbWidth(), m.getBbHeight() * 0.4, m.getBbWidth(), 0);
		m.playAction();
		Vec3 look = p.getLookAngle();
		switch (m.layout().frame) {
			case RAPTOR -> {
				m.setMeteor(dmg * 1.6f);
				push(m, new Vec3(look.x * 0.9, 1.5, look.z * 0.9));
			}
			case BEAST -> roar(level, m, p, dmg);
			case SPIDER -> {
				List<LivingEntity> t = MechaAbilities.targets(level, p, 28, -1);
				Vec3 from = m.position().add(0, m.layout().eyeY, 0);
				for (int i = 0; i < Math.min(8, t.size()); i++) {
					Vec3 d = t.get(i).getBoundingBox().getCenter().subtract(from).normalize();
					MechaAbilities.rail(level, p, from.add(d.scale(m.getBbWidth() * 0.6)), d, dmg * 1.2f, ModSounds.LASER);
				}
			}
			case TANK -> m.setBarrage(48);
			default -> slash(level, p, m, look, 14, dmg * 1.5f);
		}
	}

	/** Corte de energia em leque na frente. */
	static void slash(ServerLevel level, LivingEntity attacker, LivingEntity body, Vec3 look, double range, float damage) {
		Vec3 f = new Vec3(look.x, 0, look.z).normalize();
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, body.getBoundingBox().inflate(range, 3, range), e -> e != body && e != attacker && !e.isPassenger())) {
			if (body instanceof HostileMecha && e instanceof HostileMecha) continue;
			Vec3 d = e.position().subtract(body.position());
			double flat = Math.sqrt(d.x * d.x + d.z * d.z);
			if (flat - e.getBbWidth() / 2 > range || flat > 1 && (d.x * f.x + d.z * f.z) / flat < 0.35) continue;
			MechaAbilities.hit(level, attacker, e, damage);
			e.setDeltaMovement(f.x * 0.9, 0.35, f.z * 0.9);
			e.hurtMarked = true;
		}
		MobFxPayload.send(body, MobFxPayload.SLASH, 0, range, f);
		level.playSound(null, body.blockPosition(), ModSounds.BLADE, body.getSoundSource(), 1.3f, range > 10 ? 0.7f : 1f);
	}

	private static void roar(ServerLevel level, MechaEntity m, Player p, float dmg) {
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, m.getBoundingBox().inflate(12, 4, 12), e -> e != m && e != p && e.getVehicle() != m)) {
			MechaAbilities.hit(level, p, e, dmg);
			e.igniteForSeconds(6);
			e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 2));
			e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
			Vec3 d = e.position().subtract(m.position()).normalize();
			e.setDeltaMovement(d.x * 1.6, 0.6, d.z * 1.6);
			e.hurtMarked = true;
		}
		for (int i = 0; i < 72; i++) {
			double a = i * Math.PI / 36, y = m.getY() + 0.6;
			for (int k = 1; k <= 3; k++) level.sendParticles(ParticleTypes.FLAME, m.getX() + Math.cos(a) * k * 3, y, m.getZ() + Math.sin(a) * k * 3, 0, Math.cos(a), 0.15, Math.sin(a), 0.35);
		}
	}

	/** Empurra o mecha e avisa o cliente (quem move o mecha pilotado é o cliente do piloto). */
	static void push(MechaEntity m, Vec3 v) {
		m.setDeltaMovement(v);
		m.hurtMarked = true;
	}
}

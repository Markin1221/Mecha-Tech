package com.markin.mechatech.entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.markin.mechatech.network.HitFxPayload;
import com.markin.mechatech.network.MobFxPayload;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Lado do servidor do impacto: decide crítico, combo e empurrão, e avisa quem está vendo o mob. */
public final class HitFeedback {
	/** Combo zera depois de 2 s sem acertar. */
	public static final int COMBO_TICKS = 40;
	private static final Map<UUID, int[]> COMBOS = new HashMap<>(); // jogador -> {golpes, tick do último}

	private HitFeedback() { }

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(HitFxPayload.TYPE, HitFxPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(MobFxPayload.TYPE, MobFxPayload.CODEC);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, source, base, taken, blocked) -> {
			if (taken > 0 && e instanceof HostileMecha m && source.getEntity() instanceof ServerPlayer p) hit(m, p, source, taken, false);
		});
		// O golpe que mata não passa pelo AFTER_DAMAGE
		ServerLivingEntityEvents.AFTER_DEATH.register((e, source) -> {
			if (e instanceof HostileMecha m && source.getEntity() instanceof ServerPlayer p) hit(m, p, source, 0, true);
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> COMBOS.remove(handler.player.getUUID()));
	}

	private static void hit(HostileMecha m, ServerPlayer p, DamageSource source, float taken, boolean kill) {
		boolean melee = source.getDirectEntity() == p;
		boolean pilot = p.getVehicle() instanceof MechaEntity;
		// A pé vale a regra do jogo (bater caindo); pilotando: Overdrive. Golpe muito forte ou final também conta.
		boolean crit = kill || taken >= m.getMaxHealth() * 0.08f || pilot && ((MechaEntity) p.getVehicle()).overdrive()
			|| melee && !p.isPassenger() && p.fallDistance > 0 && !p.onGround() && !p.onClimbable() && !p.isInWater() && !p.isSprinting();

		int now = m.level().getServer().getTickCount();
		int[] c = COMBOS.computeIfAbsent(p.getUUID(), k -> new int[2]);
		c[0] = now - c[1] <= COMBO_TICKS ? c[0] + 1 : 1;
		c[1] = now;

		Vec3 dir, point;
		AABB box = m.getBoundingBox();
		if (melee) {
			dir = p.getLookAngle();
			Vec3 eye = p.getEyePosition();
			point = box.clip(eye, eye.add(dir.scale(16))).orElseGet(() -> closest(box, eye));
			// Empurrão extra: a resistência dos mechas grandes zerava o do jogo
			double power = (crit ? 0.7 : 0.4) * (m.getMaxHealth() > 500 ? 0.25 : 1.15 - m.kind().tier * 0.15);
			m.push(dir.x * power, 0.08, dir.z * power);
			m.needsSync = true;
		} else {
			Entity from = source.getDirectEntity() != null ? source.getDirectEntity() : p;
			point = closest(box, from.position());
			dir = box.getCenter().subtract(from == p ? p.getEyePosition() : from.position());
		}
		dir = dir.lengthSqr() < 1e-4 ? new Vec3(0, 1, 0) : dir.normalize();
		HitFxPayload msg = new HitFxPayload(m.getId(), p.getId(), point, dir, crit, c[0]);
		for (ServerPlayer viewer : PlayerLookup.tracking(m)) ServerPlayNetworking.send(viewer, msg);
	}

	private static Vec3 closest(AABB b, Vec3 v) {
		return new Vec3(Math.clamp(v.x, b.minX, b.maxX), Math.clamp(v.y, b.minY, b.maxY), Math.clamp(v.z, b.minZ, b.maxZ));
	}
}

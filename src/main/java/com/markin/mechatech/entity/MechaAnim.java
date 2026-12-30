package com.markin.mechatech.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Relógio das animações do mecha (só roda no cliente). Usado pelo mecha do jogador e pelos inimigos. */
public class MechaAnim {
	public float pos, posO, speed, speedO, air, airO, land, landO, action, actionO;
	/** Reação a golpe: flash (ticks restantes), dor (0..1 e pra onde o golpe empurra) e hit stop. */
	public int flash, flashMax, freeze;
	public boolean crit;
	public float pain, painO;
	public Vec3 painDir = Vec3.ZERO, off = Vec3.ZERO, offO = Vec3.ZERO;
	/** Pose guardada pelo desenho enquanto está congelado. */
	public float[] held;
	/** Preparo do golpe: ticks que faltam; charge vai de 0 a 1 e release fica ligado durante o golpe que sai dele. */
	public int windup, windupMax = 1, dash;
	public float charge, chargeO;
	public boolean release;
	/** Cópias deixadas pra trás no avanço (mais nova no fim). */
	public final java.util.ArrayDeque<Ghost> ghosts = new java.util.ArrayDeque<>();
	private Vec3 hold = Vec3.ZERO;
	private boolean wasOnGround = true;
	private int lastAction = -1;

	public static final int GHOST_LIFE = 8;

	/** Retrato do mecha num instante do avanço. */
	public record Ghost(Vec3 at, float bodyRot, float pos, float speed, float air, float action, int born) { }

	public void startWindup(int ticks) {
		windup = windupMax = Math.max(1, ticks);
		release = false;
	}

	public void hit(LivingEntity e, Vec3 dir, boolean critical) {
		flash = flashMax = critical ? 4 : 3;
		crit = critical;
		if (freeze == 0) { // golpe durante a pausa não prende o mob pra sempre
			freeze = critical ? 3 : 2;
			hold = e.position().add(off);
		}
		pain = painO = 1;
		painDir = dir;
	}

	public void tick(LivingEntity e, float height, int actionCount) {
		if (flash > 0) flash--;
		while (!ghosts.isEmpty() && e.tickCount - ghosts.getFirst().born > GHOST_LIFE) ghosts.removeFirst();
		if (dash > 0) {
			dash--;
			if (ghosts.size() < 5) ghosts.addLast(new Ghost(e.position(), e.yBodyRot, pos, speed, air, action, e.tickCount));
		}
		painO = pain;
		offO = off;
		if (freeze > 0 || e.isDeadOrDying()) { // morrendo: congela até o fim
			// Hit stop só na imagem: o servidor continua andando e o modelo alcança depois
			if (freeze > 0) {
				freeze--;
				off = hold.subtract(e.position());
				if (off.lengthSqr() > 9) off = Vec3.ZERO;
			} else off = off.scale(0.5);
			chargeO = charge; posO = pos; speedO = speed; airO = air; landO = land; actionO = action;
			return;
		}
		chargeO = charge;
		if (windup > 0) {
			windup--;
			charge = 1f - (float) windup / windupMax;
			charge = 1 - (1 - charge) * (1 - charge); // sobe rápido e segura
			if (windup == 0) release = true;
		} else charge *= 0.45f;
		off = off.lengthSqr() < 1e-4 ? Vec3.ZERO : off.scale(0.4);
		pain = pain < 0.02f ? 0 : pain * 0.74f;
		posO = pos; speedO = speed; airO = air; landO = land; actionO = action;
		double dx = e.getX() - e.xo, dz = e.getZ() - e.zo;
		float dist = (float) Math.sqrt(dx * dx + dz * dz), h = Math.max(1.5f, height);
		speed += (Math.min(1f, dist * 9f / h) - speed) * 0.3f;
		pos += dist * (Mth.TWO_PI / (h * 0.95f));
		boolean ground = e.onGround();
		air += ((ground ? 0f : 1f) - air) * 0.25f;
		if (ground && !wasOnGround) land = 1f;
		wasOnGround = ground;
		land *= 0.82f;
		if (lastAction >= 0 && actionCount != lastAction) action = 1f;
		lastAction = actionCount;
		action = Math.max(0, action - (release ? 0.13f : 0.08f));
		if (action == 0 && windup == 0 && charge < 0.05f) release = false;
	}
}

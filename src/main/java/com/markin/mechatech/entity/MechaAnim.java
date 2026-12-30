package com.markin.mechatech.entity;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

/** Relógio das animações do mecha (só roda no cliente). Usado pelo mecha do jogador e pelos inimigos. */
public class MechaAnim {
	public float pos, posO, speed, speedO, air, airO, land, landO, action, actionO;
	private boolean wasOnGround = true;
	private int lastAction = -1;

	public void tick(LivingEntity e, float height, int actionCount) {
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
		action = Math.max(0, action - 0.08f);
	}
}

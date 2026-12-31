package com.markin.mechatech.entity;

import com.markin.mechatech.mecha.MechaLayout;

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
	// ===== Esqueleto GeckoLib =====
	public String base = "", attack = "";
	/** Passos dados, em ciclos: anda junto com a distância pra o pé não escorregar. */
	public double phase, phaseO;
	int attackSeq, attackSeen, attackTicks = 1, attackId;
	/** Braço do ataque de agora: 0 esquerdo, 1 direito. */
	public int attackSide = 1;
	/** Anda sobre o chão: o ritmo das pernas segue a distância. */
	boolean rolling;
	private MechaLike owner;
	/** Broca e serra girando (graus). */
	public float spin, spinO;
	private float spinSpeed;
	/** Quanto as armas de fogo estão travadas na linha da mira (o coice solta). */
	public float track, trackO;
	double attackHit;
	/** Segundo atual da animação de ataque. */
	public float attackTime;
	private int attackStart, combo, lastSwing = -99, airTicks, baseTicks;
	private float bodyO;
	private boolean running, powered = true;
	/** Quanto o braço da arma está preso na mira (0..1). */
	public float aim, aimO;
	// ===== Plasma (qualquer mecha) =====
	/** Ticks carregando (-1 = não está), quantos pra encher e o braço. */
	public int plasma = -1, plasmaMax = 30, plasmaSide;
	public float recoil, recoilO;
	/** Ponta do cano no último quadro desenhado e pra onde ele aponta. */
	public Vec3 tip, tipDir = Vec3.ZERO;
	private int tipTick, now;
	/** Rastro das garras nos últimos quadros (o desenho guarda e limpa). */
	public final java.util.ArrayDeque<Object> trail = new java.util.ArrayDeque<>();

	/** Efeitos que só existem no cliente (poeira do passo, energia no cano). */
	public interface Fx {
		void step(LivingEntity e, Vec3 at, float size, boolean landing);
		void charge(LivingEntity e, MechaAnim a);
	}
	public static Fx FX;

	private Vec3 hold = Vec3.ZERO;
	private boolean wasOnGround = true;
	private int lastAction = -1;

	public static final int GHOST_LIFE = 8;

	/** Retrato do mecha num instante do avanço. */
	public record Ghost(Vec3 at, float bodyRot, float pos, float speed, float air, float action, int born, Object[] rig) { }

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

	/** Toca uma animação de ataque: o golpe dela cai daqui a "ticks". */
	public void play(int id, int side, int ticks) {
		attackId = id;
		attackSide = side;
		attack = id == MechaRig.NONE || owner == null ? "" : MechaRig.name(id, side, owner.data(), owner.layout());
		attackHit = MechaRig.hit(attack);
		attackTicks = Math.max(1, ticks);
		attackStart = now;
		attackSeq++;
	}

	public void startPlasma(int side, int max) {
		plasma = 0;
		plasmaMax = Math.max(1, max);
		plasmaSide = side;
		play(MechaRig.PLASMA, side, 1);
	}

	/** Saiu o tiro (carga 0..1): coice. */
	public void firePlasma(int side, float charge) {
		plasma = -1;
		recoil = recoilO = 1 + charge;
		play(MechaRig.PLASMA, side, 1);
		attack = (charge > 0 ? "plasma_big_" : "plasma_") + (side == 0 ? "l" : "r");
		aim = Math.min(aim, 0.3f);
	}

	public void cancel() {
		plasma = -1;
		play(MechaRig.NONE, 0, 1);
	}

	public void tip(Vec3 at, Vec3 dir) { tip = at; tipDir = dir; tipTick = now; }

	/** Ligando e as luzes ainda estão piscando. */
	public boolean waking() { return baseTicks < 4 || baseTicks < 16 && baseTicks % 5 > 1; }

	/** Ponta do cano, se o mecha foi desenhado agora há pouco. */
	public Vec3 muzzle() { return tip != null && now - tipTick < 3 ? tip : null; }

	/** O ataque está no trecho em que a garra corta o ar? */
	public boolean slicing() {
		boolean claw = attackId >= MechaRig.CLAW1 && attackId <= MechaRig.SLAM || attack.startsWith("lunge") || attack.startsWith("smash");
		double hit = attack.startsWith("dash") ? 0.85 : attackHit;
		return claw && !attack.isEmpty() && attackTime > hit - 0.11 && attackTime < hit + 0.14;
	}

	/** Escolhe a animação do corpo e conta os passos. */
	private void body(LivingEntity e, MechaLayout l) {
		MechaRig.Gait g = MechaRig.gait(l);
		boolean floats = l.frame == MechaLayout.Frame.DRONE;
		rolling = !floats;
		boolean ground = floats || e.onGround() || e.isInWater() || e instanceof net.minecraft.world.entity.Mob mob && mob.isNoAi(), on = e instanceof HostileMecha || e.isVehicle();
		int wasAir = airTicks;
		airTicks = ground ? 0 : airTicks + 1;
		baseTicks++;
		phaseO = phase;
		float turn = Math.abs(Mth.wrapDegrees(e.yBodyRot - bodyO)), yaw = e.yBodyRot * Mth.DEG_TO_RAD;
		bodyO = e.yBodyRot;
		double dx = e.getX() - e.xo, dz = e.getZ() - e.zo, dist = Math.sqrt(dx * dx + dz * dz), px = l.legs / 16;
		double way = Math.max(dist / px, turn * Mth.DEG_TO_RAD * 9); // girar no lugar também é dar passo
		boolean back = dx * -Mth.sin(yaw) + dz * Mth.cos(yaw) < -0.01, moving = way > 0.12;
		double cadence = way / g.walk() * 20;
		running = !back && (floats ? dist > (running ? 0.18 : 0.25) : dist > 0.05 && cadence > (running ? 1.5 : 1.9));
		// Com jato, no ar ele voa em vez de cair (soltou o pulo e despencou: cai)
		double rise = e.getY() - e.yo;
		boolean flying = airTicks > (base.equals("hover") || base.equals("fly") ? 2 : 8) && ((MechaLike) e).data().flies() && rise > (e.isNoGravity() ? -9 : -0.35);
		String next;
		if (e.isDeadOrDying()) next = "death";
		else if (!on) next = "power_off";
		else if (!powered) next = "power_on";
		else if (flying) next = dist > (base.equals("fly") ? 0.08 : 0.12) && !back ? "fly" : "hover";
		else if (airTicks > 2) next = e.getY() - e.yo > 0.05 && !base.equals("fall") && !base.equals("hover") && !base.equals("fly") ? "jump" : "fall";
		else if (!floats && wasAir > 4 && ground) next = "land";
		else if (base.equals("land") && baseTicks < (moving ? 5 : 14) || base.equals("power_on") && baseTicks < (moving ? 16 : 32)) next = base;
		else next = moving ? running ? "run" : "walk" : "idle";
		powered = on;
		if (next.equals("power_off") && (base.isEmpty() || base.equals("off"))) next = "off"; // apareceu já desligado
		if (!next.equals(base)) {
			base = next;
			baseTicks = 0;
			if (next.equals("land") && FX != null) FX.step(e, e.position(), l.legs * 1.4f, true);
		}
		boolean run = base.equals("run");
		if (!run && !base.equals("walk")) return;
		phase += Math.min(0.15, way / (run ? g.run() : g.walk())) * (back ? -1 : 1); // na investida as pernas não viram hélice
		double[] steps = run ? g.runAt() : g.walkAt();
		for (int i = 0; i < steps.length && FX != null; i++) {
			double at = steps[i];
			if (Math.floor(phase - at) == Math.floor(phaseO - at)) continue;
			FX.step(e, e.position().add(new Vec3(g.feet()[i][0] * px, 0, g.feet()[i][run ? 2 : 1] * px).yRot(-yaw)), l.legs * (run ? 1.15f : 0.8f), false);
		}
	}

	/** Clique do piloto: cada balanço de braço vira o próximo golpe do combo. */
	private void swing(LivingEntity e, MechaLike m) {
		LivingEntity p = e.getControllingPassenger();
		if (p == null || !p.swinging || p.swingTime > 1 || now - lastSwing < 8 || plasma >= 0) return;
		combo = now - lastSwing < 32 ? (combo + 1) % 3 : 0;
		lastSwing = now;
		play(MechaRig.CLAW1 + combo, MechaRig.meleeSide(m.data()), 2);
	}

	public void tick(LivingEntity e, float height, int actionCount) {
		now++;
		owner = (MechaLike) e;
		body(e, owner.layout());
		swing(e, owner);
		if (e.isDeadOrDying() || now - attackStart > 90 && plasma < 0 || attack.startsWith("guard") && owner.shield() == 0 && now - attackStart > 5) attack = "";
		boolean grinding = attack.startsWith("drill") || attack.startsWith("saw");
		spinSpeed += ((grinding && now - attackStart < 26 ? 52 : base.equals("off") || base.startsWith("power") || e.isDeadOrDying() ? 0 : 2) - spinSpeed) * (grinding ? 0.5f : 0.08f);
		spinO = spin;
		spin += spinSpeed;
		trackO = track;
		track = !attack.isEmpty() && plasma < 0 && now - attackStart < 14 ? track * 0.4f : Math.min(1, track + 0.12f);
		aimO = aim;
		aim = plasma >= 0 ? Math.min(1, aim + 0.34f) : aim * 0.45f;
		recoilO = recoil;
		recoil = recoil < 0.02f ? 0 : recoil * 0.7f;
		if (plasma >= 0) {
			if (++plasma > 130 || e.isDeadOrDying()) cancel(); // o aviso de "soltou" se perdeu
			else if (FX != null) FX.charge(e, this);
		}
		if (flash > 0) flash--;
		while (!ghosts.isEmpty() && e.tickCount - ghosts.getFirst().born > GHOST_LIFE) ghosts.removeFirst();
		if (dash > 0) {
			dash--;
			if (ghosts.size() < 5) ghosts.addLast(new Ghost(e.position(), e.yBodyRot, pos, speed, air, action, e.tickCount, new Object[1]));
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

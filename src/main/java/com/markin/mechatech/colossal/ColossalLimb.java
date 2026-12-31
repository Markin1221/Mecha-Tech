package com.markin.mechatech.colossal;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/** Braço ou perna pilotada: guarda, carga e golpe, com o mesmo relógio no servidor e no cliente. */
public final class ColossalLimb {
	/** Golpes: animação, ticks até acabar, janela em que acerta e onde começa se já veio carregado. */
	public enum Act {
		NONE("", 0, 0, 0, 0), PUNCH("punch", 27, 7, 11, 6), DOUBLE("double", 30, 7, 11, 6), CANNON("cannon", 22, 6, 6, 0), KICK("kick", 26, 7, 13, 5), STOMP("stomp", 28, 13, 13, 0), LEAP("", 16, 99, 99, 0);

		final String anim;
		final int end, from, to, ready;

		Act(String anim, int end, int from, int to, int ready) {
			this.anim = anim;
			this.end = end;
			this.from = from;
			this.to = to;
			this.ready = ready;
		}
	}
	/** Soco mirado pro chão demora mais pra levantar. */
	private static final int END_LOW = 32;
	/** Ticks segurando até a carga cheia. */
	public static final int FULL = 30;
	public static final int ATTACK = 1, SKILL = 2;

	/** Posição na lista de membros, lado (R ou L), parte com vida, posto e osso da ponta (mão ou pé). */
	public final int index, part, seat, tip;
	public final String side, skill;
	public final boolean leg;

	/** Guarda erguida, carga visível (0..1), escudo, mira relativa ao corpo e quanto o soco é pra baixo. */
	float armed, armedO, wind, windO, guard, guardO, yaw, yawO, pitch, pitchO, low;
	/** Botão segurado (0 nenhum, ATTACK ou SKILL), o último apertado e há quantos ticks segura. */
	int button, kind, charging;
	Act act = Act.NONE;
	float time = -1, timeO = -1, power;
	/** Pausa curta quando acerta, pra sentir o peso. */
	int stall, seen = -1;
	// só no servidor
	final Set<Entity> hit = new HashSet<>();
	Vec3 last;
	boolean ground;
	/** Rastro da ponta (só no desenho). */
	public final java.util.ArrayDeque<Object> trail = new java.util.ArrayDeque<>();

	ColossalLimb(int index, String part) {
		this.index = index;
		ColossalRig rig = ColossalEntity.RIG;
		this.part = rig.part(part);
		side = part.substring(4);
		leg = part.startsWith("leg");
		tip = rig.bone((leg ? "foot" : "hand") + side);
		int s = 0;
		for (int i = 0; i < rig.seats.size(); i++) if (rig.seats.get(i).part() == this.part) s = i;
		seat = s;
		skill = rig.seats.get(s).skill();
	}

	public boolean busy() { return act != Act.NONE; }
	public Act act() { return act; }
	public boolean charging() { return charging > 0 && !blocking(); }
	public boolean blocking() { return button == SKILL && skill.equals("shield"); }
	public float charge(float pt) { return charging() ? Mth.clamp((charging - 1 + pt) / FULL, 0, 1) : 0; }
	public float shield(float pt) { return Mth.lerp(pt, guardO, guard); }
	public boolean striking() { return busy() && act != Act.LEAP && act != Act.CANNON && time >= act.from - 1 && time <= act.to; }

	void start(Act a, float power) {
		act = a;
		this.power = power;
		time = timeO = power > 0.2f ? a.ready : 0; // quem segurou já está com o golpe armado
		charging = 0;
		hit.clear();
		ground = false;
		last = null;
	}

	private float end() { return act == Act.PUNCH ? Mth.lerp(low, act.end, END_LOW) : act.end; }

	/** aimYaw/aimPitch: pra onde o piloto mira, relativo ao corpo (graus; pitch positivo = pra baixo). */
	void tick(boolean manned, int button, float aimYaw, float aimPitch) {
		armedO = armed; windO = wind; guardO = guard; yawO = yaw; pitchO = pitch; timeO = time;
		this.button = button;
		if (button > 0) kind = button;
		armed += ((!leg && (manned || button > 0 || busy()) ? 1 : 0) - armed) * 0.14f;
		charging = button > 0 && !busy() ? charging + 1 : 0;
		wind += ((charging > 2 && !blocking() ? 1 : 0) - wind) * (charging > 0 ? 0.3f : 0.6f);
		guard += ((blocking() ? 1 : 0) - guard) * 0.3f;
		if (!busy() || time < act.from) { // depois que o golpe sai, não muda mais de rumo
			float in = leg ? 22 : 45, out = leg ? 30 : 70;
			boolean right = side.equals("R");
			yaw += Mth.clamp((Mth.clamp(aimYaw, right ? -in : -out, right ? out : in) - yaw) * 0.45f, -14, 14);
			pitch += Mth.clamp((Mth.clamp(aimPitch, -45, 60) - pitch) * 0.45f, -14, 14);
			float g = Mth.clamp((pitch - 14) / 24, 0, 1);
			low = g * g * (3 - 2 * g);
		}
		if (!busy()) return;
		if (stall > 0) stall--;
		else if (++time > end()) {
			act = Act.NONE;
			time = timeO = -1;
		}
	}

	/** Peso do golpe na pose: entra e sai suave. */
	float weight(float pt) {
		if (act.anim.isEmpty()) return 0;
		float t = Mth.lerp(pt, timeO, time);
		return Math.min(1, (t + 1) / 3) * Mth.clamp((end() - t) / 4, 0, 1);
	}

	/** Perna: assume o corpo da cintura pra baixo; o resto só se os braços estiverem soltos. */
	void poseLeg(ColossalRig.Pose p, float walk, float armR, float armL, float pt) {
		float w = weight(pt), c = Mth.lerp(pt, windO, wind), torso = 1 - 0.6f * Math.max(armR, armL);
		p.scope(1 - walk, 1 - armR, 1 - armL, torso);
		if (c > 0.01f && kind == ATTACK) p.blend("kick_" + side, 0.27 * charge(pt), c); // puxa a perna enquanto carrega
		if (w <= 0) return;
		p.scope(1, 1 - armR, 1 - armL, torso).blend(act.anim + "_" + side, Mth.lerp(pt, timeO, time) / 20, w);
		if (act == Act.KICK) p.turn(ColossalEntity.RIG.bone("leg_up" + side), 0, -Mth.lerp(pt, yawO, yaw) * w, 0);
	}

	/** Braço. stand = quanto as pernas estão livres (0 andando), other = o outro braço em uso. */
	void poseArm(ColossalRig.Pose p, double clock, float stand, float other, float pt) {
		float a = Mth.lerp(pt, armedO, armed), w = Mth.lerp(pt, windO, wind), t = Mth.lerp(pt, timeO, time), s = shield(pt), hitting = weight(pt);
		if (a < 0.01f) return;
		boolean right = side.equals("R");
		if (act == Act.DOUBLE) { // os dois braços fazem o mesmo: um lado escreve a pose inteira
			if (right) p.scope(stand, 1, 1, 1).blend("double", t / 20, hitting);
		} else {
			float r = right ? 1 : 1 - other, l = right ? 1 - other : 1;
			p.scope(stand, r, l, 1 - 0.5f * other).blend("guard_" + side, clock, a);
			p.scope(stand, r, l, 1);
			if (kind == SKILL) p.blend("cannon_" + side, 0.24, w); // braço estendido, juntando energia
			else p.blend("windup_" + side, charge(pt), w);
			p.blend("shield_" + side, clock, s);
			p.blend(act.anim.isEmpty() ? "guard_" + side : act.anim + "_" + side, t / 20, hitting);
			if (act == Act.PUNCH) p.blend("low_" + side, t / 20, hitting * low);
		}
		float aim = a * Math.max(0.6f, Math.max(hitting, s)), y = -Mth.lerp(pt, yawO, yaw) * aim, x = -Mth.lerp(pt, pitchO, pitch) * aim * (1 - (act == Act.PUNCH ? low * hitting : 0)), share = 1 - 0.5f * other;
		p.turn(ColossalEntity.RIG.bone("torso"), x * 0.2f * share, y * 0.35f * share, 0).turn(ColossalEntity.RIG.bone("arm_up" + side), x * 0.8f, y * 0.65f, 0);
	}
}

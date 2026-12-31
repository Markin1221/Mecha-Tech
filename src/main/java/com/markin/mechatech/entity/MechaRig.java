package com.markin.mechatech.entity;

import java.util.HashMap;
import java.util.Map;

import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.animation.AnimationController;
import com.geckolib.animation.RawAnimation;
import com.geckolib.animation.object.PlayState;
import com.markin.mechatech.mecha.MechaData;
import com.markin.mechatech.mecha.MechaLayout;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Ponte com a GeckoLib. Duas camadas: "base" (parado, andar, cair, morrer...) e "attack", somada por cima,
 * pra atacar com a parte de cima enquanto as pernas andam. As animações estão em geckolib/animations/entity.
 */
public final class MechaRig {
	/** Ataques com animação própria (vão no campo size do {@code MobFxPayload.WINDUP}). */
	public static final int NONE = 0, CLAW1 = 1, CLAW2 = 2, CLAW3 = 3, DASH = 4, SLAM = 5, PLASMA = 6, GRAB = 7, ROAR = 8, SHOT = 9, SKILL = 10;
	private static final Map<String, RawAnimation> CACHE = new HashMap<>();

	private MechaRig() { }

	/**
	 * Medidas da animação de cada chassi: pixels andados por ciclo (andando e correndo), fase em que cada pé encosta e onde ele encosta
	 * (x, z andando, z correndo); arma de fogo: quanto o braço e o antebraço mudam pra apontar pra frente.
	 */
	public record Gait(String model, double walk, double run, double[] walkAt, double[] runAt, double[][] feet, float gunUp, float gunLow) { }

	private static final double[] TWO = {0, 0.5};
	private static final Map<MechaLayout.Frame, Gait> GAITS = Map.of(
		MechaLayout.Frame.HUMANOID, new Gait("biped", 25, 47.2, TWO, TWO, new double[][] {{3.4, 7, 9}, {-3.4, 7, 9}}, -14, 78),
		MechaLayout.Frame.RAPTOR, new Gait("raptor", 32.7, 63.3, TWO, TWO, new double[][] {{3, 8, 10}, {-3, 8, 10}}, -14, 78),
		MechaLayout.Frame.BEAST, new Gait("beast", 21.5, 53, new double[] {0.25, 0.75, 0, 0.5}, new double[] {0.46, 0.57, 0, 0.09}, new double[][] {{5.4, 14, 14}, {-5.4, 14, 14}, {5.4, -3, -3}, {-5.4, -3, -3}}, -48, 58),
		MechaLayout.Frame.SPIDER, new Gait("spider", 19.8, 31.1, TWO, TWO, new double[][] {{8, 16, 18}, {-8, 16, 18}}, -14, 78),
		MechaLayout.Frame.TANK, new Gait("tank", 40, 70, new double[0], new double[0], new double[0][], -14, 78),
		MechaLayout.Frame.DRONE, new Gait("drone", 40, 70, new double[0], new double[0], new double[0][], -26, 78));

	public static Gait gait(MechaLayout l) { return GAITS.get(l.frame); }

	/** O som do passo vem do pé da animação encostando no chão (esteira e voador não têm pé). */
	static boolean steps(MechaLayout l) { return l.legs().length > 0; }

	/** Tamanho do bloco de 16 px do esqueleto: o das pernas, ou o do torso se não tiver pernas. */
	public static float unit(MechaLayout l) { return l.frame == MechaLayout.Frame.DRONE ? l.torso : l.legs; }

	/** Quanto o cotovelo de cada arma fica mais (ou menos) dobrado em repouso. */
	public static float elbow(String arm) {
		return switch (arm) {
			case "fist_arm" -> -10;
			case "drill_arm", "saw_arm" -> 14;
			case "blade_arm" -> 32;
			case "shield_arm" -> 2;
			default -> 0;
		};
	}

	public static boolean gun(String arm) {
		return arm.equals("cannon_arm") || arm.equals("railgun_arm") || arm.equals("plasma_arm") || arm.equals("missile_arm");
	}

	/** Lado que bate: o direito, a não ser que ele seja arma de fogo e o esquerdo não. */
	static int meleeSide(MechaData d) {
		return gun(d.armRight().variant()) && !gun(d.armLeft().variant()) ? 0 : 1;
	}

	/** Animação do ataque conforme a arma daquele braço. */
	static String name(int id, int side, MechaData d, MechaLayout l) {
		String s = side == 0 ? "_l" : "_r", v = (side == 0 ? d.armLeft() : d.armRight()).variant(), arm = v.isEmpty() ? "gun" : v.substring(0, v.length() - 4);
		// A fera golpeia do jeito dela com qualquer arma
		boolean beast = l.frame == MechaLayout.Frame.BEAST;
		return switch (id) {
			case CLAW1, CLAW2, CLAW3 -> (beast ? "claw" : gun(v) ? "gun" : arm) + id + s;
			case DASH -> "dash" + s;
			case SLAM -> "slam";
			case PLASMA -> "plasma" + s + "_hold";
			case GRAB -> "grab" + s;
			case ROAR -> "roar";
			case SHOT -> gun(v) ? (beast ? "plasma" : arm) + s : "claw2" + s;
			case SKILL -> switch (arm) {
				case "fist" -> beast ? "claw3" + s : "smash" + s;
				case "blade" -> beast ? "dash" + s : "lunge" + s;
				case "shield" -> beast ? "grab" + s : "guard" + s;
				default -> beast ? "grab" + s : "place" + s;
			};
			default -> "";
		};
	}

	/** Segundo da animação em que o golpe acerta (ou o tiro sai). */
	static double hit(String anim) {
		int end = anim.indexOf('_');
		return switch (end < 0 ? anim : anim.substring(0, end)) {
			case "", "plasma" -> 0;
			case "grab" -> 0.1;
			case "guard" -> 0.12;
			case "place" -> 0.2;
			case "lunge" -> 0.25;
			case "cannon", "railgun", "missile", "smash" -> 0.35;
			case "dash" -> 0.5;
			case "roar" -> 0.55;
			case "slam" -> 1;
			default -> 0.6;
		};
	}

	private static RawAnimation get(String name) {
		return CACHE.computeIfAbsent(name, n -> switch (n) {
			case "idle", "walk", "run", "fall", "off", "hover", "fly" -> RawAnimation.begin().thenLoop(n);
			case "land", "power_on" -> RawAnimation.begin().thenPlay(n).thenLoop("idle");
			case "power_off" -> RawAnimation.begin().thenPlay(n).thenLoop("off");
			default -> n.endsWith("_hold") || n.equals("death") || n.equals("jump") ? RawAnimation.begin().thenPlayAndHold(n) : RawAnimation.begin().thenPlay(n);
		});
	}

	static <T extends LivingEntity & MechaLike> void register(AnimatableManager.ControllerRegistrar controllers) {
		controllers.add(new AnimationController<T>("base", 5, s -> {
			T e = s.animatable();
			MechaAnim a = e.anim();
			if (a.base.isEmpty()) return PlayState.STOP;
			AnimationController<T> c = s.controller();
			double speed = 1;
			if (a.freeze > 0) speed = 0; // hit stop
			else if (a.rolling && (a.base.equals("walk") || a.base.equals("run"))) {
				// O pé fica preso no chão: o relógio da animação persegue a distância andada
				double want = Mth.lerp(s.renderState().getPartialTick(), a.phaseO, a.phase), err = want - c.getCurrentAnimationTime();
				err -= Math.round(err);
				speed = Mth.clamp((a.phase - a.phaseO) * 20 + err * 8, -4, 8);
			} else if (a.base.equals("death") && !(e instanceof HostileMecha)) speed = 2.1; // o do jogador some em 1 s
			c.setAnimationSpeed(speed);
			c.setTransitionTicks(switch (a.base) { case "land" -> 1; case "jump", "death" -> 2; case "power_on", "power_off" -> 3; case "hover", "fly" -> 7; default -> 5; });
			return s.setAndContinue(get(a.base));
		}));
		controllers.add(new AnimationController<T>("attack", 0, s -> {
			MechaAnim a = s.animatable().anim();
			AnimationController<T> c = s.controller();
			if (a.attack.isEmpty() || a.base.isEmpty()) return PlayState.STOP;
			RawAnimation raw = get(a.attack);
			if (a.attackSeen != a.attackSeq) {
				a.attackSeen = a.attackSeq;
				if (raw == c.getCurrentRawAnimation()) c.reset();
				c.setTransitionTicks(c.isAnimatingBones() ? 2 : 0); // vindo de outro golpe, emenda
			}
			// Antes do golpe a animação corre ou segura pra acertar junto com o servidor; depois segue no ritmo dela
			double hit = a.attackHit + c.getTransitionTicks() / 20.0;
			a.attackTime = (float) (c.getCurrentTimelineTime() - c.getTransitionTicks() / 20.0);
			c.setAnimationSpeed(a.freeze > 0 ? 0 : a.attackHit > 0 && c.getCurrentTimelineTime() < hit ? hit * 20 / a.attackTicks : 1);
			return s.setAndContinue(raw);
		}).additiveAnimations());
	}

	/** Ponta do cano (mundo) com o braço apontado: é daqui que o servidor solta o tiro. side 0 = esquerdo. */
	public static Vec3 muzzle(LivingEntity e, MechaLayout l, int side, Vec3 dir) {
		float px = 1 / 16f, arm = (side == 0 ? l.armL : l.armR) * px, t = l.torso * px, body = -e.yBodyRot * Mth.DEG_TO_RAD;
		double x = (side == 0 ? 8.5 : -8.5) * t, lean = Math.toRadians(l.frame.pitch + 9); // olhando pra frente (+z), a direita é -x
		Vec3 shoulder = new Vec3(x, 11 * Math.cos(lean) * t, 11 * Math.sin(lean) * t);
		Vec3 elbow = shoulder.add(0, -7 * Math.cos(0.24) * arm, -7 * Math.sin(0.24) * arm);
		// O torso gira pra mira
		float yaw = body - Mth.clamp(Mth.wrapDegrees((float) (Mth.atan2(dir.z, dir.x) * Mth.RAD_TO_DEG) - 90 - e.yBodyRot), -65, 65) * Mth.DEG_TO_RAD;
		Vec3 waist = new Vec3(0, l.torsoBottom, -l.torsoZ).yRot(body);
		return e.position().add(waist).add(elbow.yRot(yaw)).add(dir.scale(16 * arm));
	}
}

package com.markin.mechatech.client.render;

import com.geckolib.animation.state.BoneSnapshot;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.renderer.GeoEntityRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.RenderPassInfo;
import com.markin.mechatech.client.fx.PlasmaFx;
import com.markin.mechatech.entity.MechaRig;
import com.markin.mechatech.mecha.MechaLayout;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.util.ArrayList;
import java.util.List;

import com.markin.mechatech.client.fx.MobFx;
import com.markin.mechatech.entity.HostileMecha;
import com.markin.mechatech.entity.MechaAnim;
import net.minecraft.util.ARGB;
import com.markin.mechatech.entity.MechaLike;
import com.markin.mechatech.mecha.MechaData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.markin.mechatech.client.fx.FxConfig;

/** Desenha o mecha: esqueleto da GeckoLib com as peças penduradas nos bones. */
public class MechaEntityRenderer<T extends LivingEntity & MechaLike> extends GeoEntityRenderer<T, MechaEntityRenderer.State> {
	private final ItemModelResolver items;

	public static class State extends EntityRenderState {
		MechaPose.Parts parts = new MechaPose.Parts();
		final MechaPose.Anim anim = new MechaPose.Anim();
		float bodyRot, deathTime;
		Vec3 off = Vec3.ZERO;
		boolean mob;
		final List<GhostState> ghosts = new ArrayList<>();
		// ===== Esqueleto =====
		boolean gunL, gunR;
		float aim, gaze, track, spin, unit;
		/** Arma do braço que está atacando. */
		String weapon = "";
		MechaAnim live;
		int color, id;
		/** Arma cortando o ar neste quadro: pares ponta/base no mundo (3 dedos da garra ou 1 fio). */
		boolean slicing;
		final Vec3[] cut = new Vec3[6];
		int cuts;
	}

	/** Peça parada no lugar onde estava (rastro da investida), com a câmera daquele momento. */
	private record Frozen(PartMesh[] mesh, float scale, Matrix4f pose, Vec3 cam) { }
	private record Cut(float age, Vec3[] at) { }

	record GhostState(MechaAnim.Ghost ghost, int color) { }

	public MechaEntityRenderer(EntityRendererProvider.Context context) {
		super(context, new MechaGeoModel<>());
		this.items = context.getItemModelResolver();
		this.shadowRadius = 1.1f;
		MechaPose.clear(); // renderizadores são recriados ao recarregar texturas
	}

	@Override
	public State createRenderState(T e, Void related) {
		return new State();
	}

	@Override
	public void extractRenderState(T e, State s, float pt) {
		super.extractRenderState(e, s, pt);
		MechaData d = e.data();
		HostileMecha mob = e instanceof HostileMecha h ? h : null;
		boolean phase2 = mob != null && mob.overdrive() && mob.kind().rage != 0;
		if (phase2) {
			// 2ª fase: cor nova nas luzes e nos detalhes
			d = mob.kind().rageData;
		} else if (e.overdrive()) {
			// Overdrive do piloto e pavio do Rastejador: luzes piscando e tudo aceso
			d = d.withExtra(d.extra().paint(2, e.tickCount / 3 % 2 == 0 ? 0xFF2010 : 0xFFB040));
			s.lightCoords = 0xF000F0;
		}
		// Desligado: olhos e luzes apagados; ligando, eles piscam antes de acender
		String base = e.anim().base;
		if (base.equals("off") || base.equals("power_off") || base.equals("power_on") && e.anim().waking()) d = d.withExtra(d.extra().paint(2, 0x20282C));
		s.parts = MechaPose.parts(items, d, e.level());
		s.bodyRot = Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot);
		s.mob = e instanceof HostileMecha;
		s.deathTime = e.deathTime > 0 ? e.deathTime + pt : 0;
		s.shadowRadius = s.parts.layout.height * 0.35f;
		MechaPose.Anim a = s.anim;
		MechaAnim m = e.anim();
		a.walkPos = Mth.lerp(pt, m.posO, m.pos);
		a.walkSpeed = Mth.lerp(pt, m.speedO, m.speed);
		a.air = Mth.lerp(pt, m.airO, m.air);
		a.land = Mth.lerp(pt, m.landO, m.land);
		a.action = Mth.lerp(pt, m.actionO, m.action);
		a.age = e.tickCount + pt;
		a.shield = e.shield() > 0;
		a.attack = e.getAttackAnim(pt);
		a.headYaw = Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(pt, e.yHeadRotO, e.yHeadRot) - s.bodyRot), -65f, 65f);
		a.headPitch = Mth.clamp(Mth.lerp(pt, e.xRotO, e.getXRot()), -35f, 35f);
		a.hideHead = false;
		s.live = m;
		s.id = e.getId();
		s.gunL = MechaRig.gun(d.armLeft().variant());
		s.gunR = MechaRig.gun(d.armRight().variant());
		s.aim = Mth.lerp(pt, m.aimO, m.aim);
		s.gaze = base.equals("off") || base.startsWith("power") || base.equals("death") ? 0 : 1;
		s.slicing = m.slicing();
		s.track = Mth.lerp(pt, m.trackO, m.track);
		s.spin = Mth.lerp(pt, m.spinO, m.spin);
		s.unit = MechaRig.unit(s.parts.layout);
		s.weapon = (m.attackSide == 0 ? d.armLeft() : d.armRight()).variant();
		a.sink = m;
		a.recoil = Mth.lerp(pt, m.recoilO, m.recoil);
		a.plasma = PlasmaFx.level(m, pt);
		a.plasmaSide = m.plasmaSide;
		if (e.getControllingPassenger() instanceof Player p) {
			a.attack = p.getAttackAnim(pt);
			a.headYaw = Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(pt, p.yHeadRotO, p.yHeadRot) - s.bodyRot), -65f, 65f);
			a.headPitch = Mth.clamp(Mth.lerp(pt, p.xRotO, p.getXRot()), -35f, 35f);
			Minecraft mc = Minecraft.getInstance();
			// Em primeira pessoa o piloto está dentro da cabeça: não desenha ela
			a.hideHead = p == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
		}
		hitReaction(s, a, m, pt);
		int color = s.color = MobFx.color(e);
		float glow = FxConfig.INSTANCE.flash / 100f;
		a.charge = Mth.lerp(pt, m.chargeO, m.charge);
		a.release = m.release;
		float pulse = 0.5f + 0.5f * Mth.sin((e.tickCount + pt) * (m.windup > 0 ? 1.4f : 0.25f));
		a.aura = tint(color, m.windup > 0 ? a.charge * (0.18f + 0.22f * pulse) * glow : 0);
		a.cracks = tint(color, phase2 ? (0.3f + 0.35f * pulse) * glow : 0);
		a.dissolve = 1;
		if (mob != null && s.deathTime > 0) dying(s, a, color);
		// Cópias que ficam pra trás no avanço
		s.ghosts.clear();
		if (FxConfig.INSTANCE.particles > 0 && !a.hideHead) for (MechaAnim.Ghost g : m.ghosts) {
			float life = 1 - (e.tickCount + pt - g.born()) / (MechaAnim.GHOST_LIFE + 1f);
			if (life > 0 && g.at().distanceToSqr(s.x, s.y, s.z) > 0.2) s.ghosts.add(new GhostState(g, tint(color, life * 0.5f)));
		}
	}

	private static int tint(int rgb, float alpha) {
		int a = (int) (Mth.clamp(alpha, 0, 1) * 255);
		return a < 4 ? 0 : a << 24 | rgb & 0xFFFFFF;
	}

	/** Morte: pausa, luz rachando o corpo cada vez mais forte e, depois da explosão, dissolve. */
	private static void dying(State s, MechaPose.Anim a, int color) {
		float t = s.deathTime, crack = Mth.clamp((t - 8) / (HostileMecha.DEATH_BLAST - 8f), 0, 1);
		a.painPitch = a.painRoll = 0;
		a.charge = 0;
		a.aura = t > HostileMecha.DEATH_BLAST - 8 && t < HostileMecha.DEATH_BLAST + 3 ? tint(0xFFFFFF, crack * 0.7f) : 0;
		a.cracks = tint(t % 4 < 2 ? 0xFFFFFF : color, crack);
		a.dissolve = 1 - Mth.clamp((t - HostileMecha.DEATH_BLAST) / (HostileMecha.DEATH_END - HostileMecha.DEATH_BLAST), 0, 1);
		if (a.dissolve < 1) a.cracks = tint(color, a.dissolve * 0.8f);
		float j = crack * a.dissolve * 0.07f;
		s.off = s.off.add(Mth.sin(t * 5.1f) * j, 0, Mth.cos(t * 4.3f) * j);
	}

	/** Flash, hit stop e dor de quando leva um golpe. */
	private static void hitReaction(State s, MechaPose.Anim a, MechaAnim m, float pt) {
		if (m.freeze > 0 || s.deathTime > 0) {
			if (m.held == null) m.held = new float[] {s.bodyRot, a.age, a.attack, a.headYaw, a.headPitch};
			s.bodyRot = m.held[0]; a.age = m.held[1]; a.attack = m.held[2]; a.headYaw = m.held[3]; a.headPitch = m.held[4];
		} else {
			m.held = null;
		}
		s.off = m.offO.lerp(m.off, pt);
		if (m.freeze > 0) { // treme no lugar durante a pausa
			float j = Mth.sin((m.freeze - pt) * 9f) * (m.crit ? 0.09f : 0.05f);
			s.off = s.off.add(-m.painDir.z * j, 0, m.painDir.x * j);
		}
		float rot = s.bodyRot * Mth.DEG_TO_RAD, p = Mth.lerp(pt, m.painO, m.pain) * (m.crit ? 1.7f : 1f);
		// Direção do golpe vista do corpo: golpe pela frente joga pra trás
		a.painPitch = p * (float) (m.painDir.x * Mth.sin(rot) - m.painDir.z * Mth.cos(rot));
		a.painRoll = p * (float) (m.painDir.x * Mth.cos(rot) + m.painDir.z * Mth.sin(rot));
		a.overlay = OverlayTexture.NO_OVERLAY;
		float strength = FxConfig.INSTANCE.flash / 100f;
		if (m.flash > 0 && strength > 0) {
			// Primeiro branco, depois vermelho
			boolean white = m.flash * 2 > m.flashMax;
			a.overlay = OverlayTexture.pack(OverlayTexture.u(white ? Math.min(1, (m.crit ? 1f : 0.75f) * strength) : 0), OverlayTexture.v(!white));
			if (white) s.lightCoords = 0xF000F0;
		}
	}

	// ===== Esqueleto GeckoLib =====
	/** O modelo não tem cubos: quem desenha são as peças, bone a bone. */
	@Override
	public void submitRenderTasks(RenderPassInfo<State> info, OrderedSubmitNodeCollector collector, RenderType type) { }

	@Override
	public void preRenderPass(RenderPassInfo<State> info, SubmitNodeCollector collector) {
		State s = info.renderState();
		PoseStack pose = info.poseStack();
		s.anim.view = PartMesh.View.of(info.cameraState());
		s.anim.cam = info.cameraState().pos;
		List<Frozen> fresh = null;
		for (GhostState g : s.ghosts) {
			if (g.ghost.rig()[0] instanceof List<?> l) for (Object o : l) frozen((Frozen) o, g.color, s, collector);
			else g.ghost.rig()[0] = fresh = new ArrayList<>(); // rastro novo: fotografa a pose deste quadro
		}
		List<Frozen> photo = fresh;
		s.parts.rig.forEach((name, seg) -> info.model().getBone(name).ifPresent(bone -> info.addPerBoneRender(bone, (i, b, c) -> bone(s, name, seg, i.poseStack(), c, photo))));
	}

	@Override
	public void adjustRenderPose(RenderPassInfo<State> info) {
		State s = info.renderState();
		PoseStack pose = info.poseStack();
		pose.translate(s.off.x, s.off.y, s.off.z);
		pose.mulPose(Axis.YP.rotationDegrees(180f - s.bodyRot));
		pose.scale(s.unit, s.unit, s.unit);
	}

	private static void bone(State s, String name, MechaPose.Seg seg, PoseStack pose, SubmitNodeCollector c, List<Frozen> photo) {
		MechaPose.Anim a = s.anim;
		float k = seg.scale() / s.unit;
		if (!(a.hideHead && (name.equals("head") || name.equals("jaw")))) MechaPose.part(seg.mesh(), pose, c, a, s.lightCoords, k);
		if (photo != null && seg.mesh() != null) photo.add(new Frozen(seg.mesh(), k, new Matrix4f(pose.last().pose()), a.cam));
		if (name.equals(a.plasmaSide == 0 ? "barrelL" : "barrelR") && seg.mesh() != null) MechaPose.muzzle(pose, a, -9.6f / 16 * k);
		if (s.slicing && s.cuts < 6 && seg.mesh() != null && name.contains(s.live.attackSide == 0 ? "L" : "R")) {
			boolean claw = s.weapon.equals("claw_arm");
			if (claw ? !name.startsWith("finger") : !name.endsWith("_low") || !name.startsWith("arm")) return;
			float[] edge = switch (s.weapon) { // ponta e base do fio, em pixels a partir do cotovelo (ou do dedo)
				case "claw_arm" -> new float[] {-7.6f, -3.4f};
				case "blade_arm" -> new float[] {-22.5f, -10};
				case "drill_arm" -> new float[] {-16, -9};
				case "saw_arm" -> new float[] {-13.6f, -9.4f};
				case "shield_arm" -> new float[] {-13, -5};
				default -> new float[] {-10.6f, -6.5f};
			};
			for (int i = 0; i < 2; i++) {
				Vector3f p = pose.last().pose().transformPosition(new Vector3f(0, edge[i] / 16 * k, claw ? (i == 0 ? 3.2f : 1) / 16 * k : 0));
				s.cut[s.cuts++] = a.cam.add(p.x, p.y, p.z);
			}
		}
	}

	private static void frozen(Frozen f, int color, State s, SubmitNodeCollector c) {
		PoseStack pose = new PoseStack();
		Vec3 d = f.cam.subtract(s.anim.cam);
		pose.last().pose().set(f.pose).translateLocal((float) d.x, (float) d.y, (float) d.z);
		MechaPose.Anim a = new MechaPose.Anim();
		a.ghost = color;
		a.view = s.anim.view;
		MechaPose.part(f.mesh, pose, c, a, 0xF000F0, f.scale);
	}

	/** Por cima da animação: mira, dor e encaixe de peças de tamanhos diferentes. */
	@Override
	public void adjustModelBonesForRender(RenderPassInfo<State> info, BoneSnapshots bones) {
		State s = info.renderState();
		MechaPose.Anim a = s.anim;
		MechaLayout l = s.parts.layout;
		float d = Mth.DEG_TO_RAD, yaw = -a.headYaw * s.gaze, pitch = -a.headPitch * s.gaze, w = s.aim;
		MechaRig.Gait g = MechaRig.gait(l);
		boolean beast = l.frame == MechaLayout.Frame.BEAST;
		float follow = !beast && (s.gunL || s.gunR) ? 1 : 0.4f + 0.6f * w; // com arma de fogo o torso inteiro acompanha a mira
		turn(bones, "root", a.painPitch * 5 * d, 0, a.painRoll * 5 * d);
		// Atirando o torso inteiro vira pra mira; no resto do tempo ele vai só um pouco e a cabeça completa
		turn(bones, "torso", (pitch * 0.2f * (1 - w) + a.painPitch * 13) * d, yaw * follow * d, a.painRoll * 9 * d);
		turn(bones, "neck", (pitch * (0.8f + 0.2f * w) + a.painPitch * 16) * d, yaw * (1 - follow) * d, 0);
		for (int side = 0; side < 2; side++) {
			String arm = side == 0 ? "armL" : "armR", v = s.parts.arm[side], bit = side == 0 ? "bitL" : "bitR";
			if (v.equals("drill_arm")) turn(bones, bit, 0, s.spin * d, 0);
			if (v.equals("saw_arm")) turn(bones, bit, s.spin * d, 0, 0);
			if (!MechaRig.gun(v)) {
				turn(bones, arm + "_low", MechaRig.elbow(v) * d, 0, 0);
				continue;
			}
			turn(bones, arm + "_up", g.gunUp() * d, 0, 0);
			turn(bones, arm + "_low", g.gunLow() * d, 0, 0);
			float lock = Math.max(side == a.plasmaSide ? w : 0, beast ? 0 : s.track) * s.gaze;
			if (!beast) turn(bones, arm + "_low", pitch * 0.8f * (1 - lock) * d, 0, 0); // no coice ele ainda olha pra mira
			if (lock < 0.01f) continue;
			// Antebraço exatamente na linha da mira, não importa o que o corpo esteja fazendo
			float sum = 0;
			for (String b : new String[] {"root", "body", "torso"}) sum += bones.get(b).map(BoneSnapshot::getRotX).orElse(0f);
			float body = sum, up = beast ? 0 : lock * 0.75f;
			bones.ifPresent(arm + "_up", b -> b.setRotX(Mth.lerp(up, b.getRotX(), -14 * d - body)).setRotZ(b.getRotZ() * (1 - lock)).setRotY(b.getRotY() * (1 - lock)));
			for (String b : new String[] {arm + "_up", arm + "_low"}) sum += bones.get(b).map(BoneSnapshot::getRotX).orElse(0f);
			turn(bones, arm + "_low", lock * ((90 + pitch) * d - sum), 0, 0);
		}
		float unit = s.unit;
		if (l.torso != unit || l.head != unit || l.armL != unit || l.armR != unit) for (String n : s.parts.rig.keySet()) {
			if (n.equals("body") || n.equals("torso") || n.startsWith("tail") || Character.isUpperCase(n.charAt(0))) continue; // pernas começam com maiúscula
			boolean left = n.contains("L"), own = n.endsWith("_low") || n.startsWith("barrel") || n.startsWith("bit") || n.startsWith("finger") || n.startsWith("prong");
			fit(info, bones, n, (n.equals("jaw") ? l.head : own ? left ? l.armL : l.armR : l.torso) / unit - 1);
		}
		// Cabine: sobe os braços pra eles aparecerem na tela do piloto
		if (a.hideHead) for (String arm : new String[] {"armL_up", "armR_up"}) bones.ifPresent(arm, b -> b.setTranslation(b.getTranslateX(), b.getTranslateY() + (beast ? 14 : 2), b.getTranslateZ() - (beast ? 8 : 7)));
		if (l.torso != unit) fit(info, bones, "neck", l.torso / unit - 1);
	}

	private static void turn(BoneSnapshots bones, String name, float x, float y, float z) {
		bones.ifPresent(name, b -> b.setRotation(b.getRotX() + x, b.getRotY() + y, b.getRotZ() + z));
	}

	/** Afasta ou aproxima o encaixe do bone conforme a escala da peça onde ele está preso. */
	private static void fit(RenderPassInfo<State> info, BoneSnapshots bones, String name, float k) {
		GeoBone bone = info.model().getBone(name).orElse(null);
		if (bone == null || bone.parent() == null || k == 0) return;
		GeoBone p = bone.parent();
		bones.ifPresent(name, b -> b.setTranslation(b.getTranslateX() - (bone.pivotX() - p.pivotX()) * k, b.getTranslateY() + (bone.pivotY() - p.pivotY()) * k, b.getTranslateZ() + (bone.pivotZ() - p.pivotZ()) * k));
	}

	/** Depois do corpo: energia crescendo no cano e rasgos das garras no ar. */
	@Override
	public void postRenderPass(RenderPassInfo<State> info, SubmitNodeCollector c) {
		State s = info.renderState();
		PoseStack pose = info.poseStack();
		Vec3 here = new Vec3(s.x, s.y, s.z), eye = info.cameraState().pos.subtract(here);
		if (s.anim.plasma > 0 && s.live.muzzle() != null) {
			Vec3 at = s.live.muzzle().add(s.live.tipDir.scale(0.1)).subtract(here);
			float g = s.anim.plasma, r = s.parts.layout.torso * (0.05f + 0.17f * g * g) * (g >= 1 ? 1 + 0.08f * Mth.sin(s.anim.age * 3) : 1);
			pose.pushPose();
			pose.translate(at.x, at.y, at.z);
			PlasmaRenderer.orb(pose, c, eye.subtract(at), r, s.anim.age, s.color, s.id, 0.5f + 0.5f * g);
			pose.popPose();
		}
		if (s.cuts > 0) s.live.trail.addLast(new Cut(s.anim.age, java.util.Arrays.copyOf(s.cut, s.cuts)));
		while (s.live.trail.peekFirst() instanceof Cut f && (s.anim.age - f.age > 5 || s.live.trail.size() > 60)) s.live.trail.removeFirst();
		if (s.live.trail.size() > 1) {
			List<Cut> cuts = new ArrayList<>();
			for (Object o : s.live.trail) cuts.add((Cut) o);
			c.submitCustomGeometry(pose, MechaPose.GLOW, (last, buffer) -> {
				for (int i = 1; i < cuts.size(); i++) {
					Cut p = cuts.get(i - 1), q = cuts.get(i);
					if (q.age - p.age > 3 || q.age < p.age || q.at.length != p.at.length) continue; // outro golpe: não emenda
					Cut o = i > 1 && p.age - cuts.get(i - 2).age < 3 && cuts.get(i - 2).at.length == p.at.length ? cuts.get(i - 2) : p, r = i + 1 < cuts.size() && cuts.get(i + 1).age - q.age < 3 && cuts.get(i + 1).at.length == p.at.length ? cuts.get(i + 1) : q;
					int steps = Mth.clamp((int) (p.at[0].distanceTo(q.at[0]) * 4), 1, 10); // curva suave mesmo com FPS baixo
					for (int f = 0; f < p.at.length; f += 2) {
						Vec3 a = p.at[f].subtract(here), b = p.at[f + 1].subtract(here);
						int cp = tint(s.color, 0.85f * (1 - (s.anim.age - p.age) / 5));
						for (int k = 1; k <= steps; k++) {
							float t = (float) k / steps;
							Vec3 g = curve(t, o.at[f].subtract(here), p.at[f].subtract(here), q.at[f].subtract(here), r.at[f].subtract(here)), e = curve(t, o.at[f + 1].subtract(here), p.at[f + 1].subtract(here), q.at[f + 1].subtract(here), r.at[f + 1].subtract(here));
							int cq = tint(s.color, 0.85f * (1 - (s.anim.age - Mth.lerp(t, p.age, q.age)) / 5));
							// cor na lâmina inteira sumindo pra dentro, fio branco na ponta
							PlasmaRenderer.quad(buffer, last, a, b, e, g, cp, cp & 0xFFFFFF, cq & 0xFFFFFF, cq);
							PlasmaRenderer.quad(buffer, last, a, a.lerp(b, 0.3), g.lerp(e, 0.3), g, cp | 0xFFFFFF, cp & 0xFFFFFF, cq & 0xFFFFFF, cq | 0xFFFFFF);
							a = g; b = e; cp = cq;
						}
					}
				}
			});
		}
		super.postRenderPass(info, c);
	}

	private static Vec3 curve(float t, Vec3 a, Vec3 b, Vec3 c, Vec3 d) {
		return new Vec3(Mth.catmullrom(t, (float) a.x, (float) b.x, (float) c.x, (float) d.x), Mth.catmullrom(t, (float) a.y, (float) b.y, (float) c.y, (float) d.y), Mth.catmullrom(t, (float) a.z, (float) b.z, (float) c.z, (float) d.z));
	}
}

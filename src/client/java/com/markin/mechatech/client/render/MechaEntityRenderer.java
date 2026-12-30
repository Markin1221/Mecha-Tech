package com.markin.mechatech.client.render;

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
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.renderer.texture.OverlayTexture;
import com.markin.mechatech.client.fx.FxConfig;

/** Desenha o mecha montando e animando os modelos 3D das peças. */
public class MechaEntityRenderer<T extends LivingEntity & MechaLike> extends EntityRenderer<T, MechaEntityRenderer.State> {
	private final ItemModelResolver items;

	public static class State extends EntityRenderState {
		MechaPose.Parts parts = new MechaPose.Parts();
		final MechaPose.Anim anim = new MechaPose.Anim();
		float bodyRot, deathTime;
		Vec3 off = Vec3.ZERO;
		boolean mob;
		final List<GhostState> ghosts = new ArrayList<>();
	}

	record GhostState(MechaAnim.Ghost ghost, int color) { }

	public MechaEntityRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.items = context.getItemModelResolver();
		this.shadowRadius = 1.1f;
	}

	@Override
	public State createRenderState() {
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
			d = d.withExtra(d.extra().paint(2, mob.kind().rage).paint(1, ARGB.srgbLerp(0.55f, 0xFF000000 | mob.kind().rage, 0xFF101014) & 0xFFFFFF));
		} else if (e.overdrive()) {
			// Overdrive do piloto e pavio do Rastejador: luzes piscando e tudo aceso
			d = d.withExtra(d.extra().paint(2, e.tickCount / 3 % 2 == 0 ? 0xFF2010 : 0xFFB040));
			s.lightCoords = 0xF000F0;
		}
		s.parts = MechaPose.parts(items, d, e.level());
		s.bodyRot = Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot);
		s.mob = e instanceof HostileMecha;
		s.deathTime = e.deathTime > 0 ? e.deathTime + pt : 0;
		s.shadowRadius = d.height() * 0.35f;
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
		if (e.getControllingPassenger() instanceof Player p) {
			a.attack = p.getAttackAnim(pt);
			a.headYaw = Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(pt, p.yHeadRotO, p.yHeadRot) - s.bodyRot), -65f, 65f);
			a.headPitch = Mth.clamp(Mth.lerp(pt, p.xRotO, p.getXRot()), -35f, 35f);
			Minecraft mc = Minecraft.getInstance();
			// Em primeira pessoa o piloto está dentro da cabeça: não desenha ela
			a.hideHead = p == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
		}
		hitReaction(s, a, m, pt);
		int color = MobFx.color(e);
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

	@Override
	public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(s.off.x, s.off.y, s.off.z);
		pose.mulPose(Axis.YP.rotationDegrees(180f - s.bodyRot));
		if (s.deathTime > 0 && !s.mob) {
			float f = Math.min(1f, Math.max(0, (s.deathTime - 1f) / 20f * 1.6f));
			pose.mulPose(Axis.ZP.rotationDegrees(f * 90f));
		}
		MechaPose.submit(s.parts, pose, collector, s.lightCoords, s.anim, 6, -1, 0);
		pose.popPose();
		for (GhostState g : s.ghosts) {
			MechaAnim.Ghost o = g.ghost;
			MechaPose.Anim ga = new MechaPose.Anim();
			ga.walkPos = o.pos(); ga.walkSpeed = o.speed(); ga.air = o.air(); ga.action = o.action();
			ga.age = s.anim.age;
			ga.ghost = g.color;
			pose.pushPose();
			pose.translate(o.at().x - s.x, o.at().y - s.y, o.at().z - s.z);
			pose.mulPose(Axis.YP.rotationDegrees(180f - o.bodyRot()));
			MechaPose.submit(s.parts, pose, collector, 0xF000F0, ga, 6, -1, 0);
			pose.popPose();
		}
		super.submit(s, pose, collector, camera);
	}
}

package com.markin.mechatech.client.render;

import java.util.ArrayList;
import java.util.List;

import com.markin.mechatech.entity.PlasmaEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** Bola de plasma: núcleo branco, cascas coloridas translúcidas, raios em volta e rastro em fita. Tudo aceso. */
public class PlasmaRenderer extends EntityRenderer<PlasmaEntity, PlasmaRenderer.State> {
	/** Esfera de raio 1: faces de 4 cantos, 3 números por canto. */
	private static final float[] SPHERE = sphere(8, 12);

	public static class State extends EntityRenderState {
		float size, blast;
		int color, seed;
		Vec3 off = Vec3.ZERO;
		final List<Vec3> trail = new ArrayList<>();
	}

	public PlasmaRenderer(EntityRendererProvider.Context context) { super(context); }

	@Override
	public State createRenderState() { return new State(); }

	@Override
	protected boolean affectedByCulling(PlasmaEntity e) { return false; } // o rastro e a explosão passam da caixa

	@Override
	public void extractRenderState(PlasmaEntity e, State s, float pt) {
		super.extractRenderState(e, s, pt);
		s.size = e.size();
		s.color = e.color();
		s.seed = e.getId();
		s.blast = e.blast < 0 ? -1 : (e.blast + pt) / PlasmaEntity.BLAST_TICKS;
		// Sai da ponta do cano que está na tela e entra na trajetória do servidor em 4 ticks
		float k = Math.max(0, 1 - (e.tickCount - 1 + pt) / 4f);
		s.off = e.muzzle.scale(k);
		s.trail.clear();
		int age = e.tickCount - e.trail.size();
		for (Vec3 p : e.trail) s.trail.add(p.subtract(s.x, s.y, s.z).add(e.muzzle.scale(Math.max(0, 1 - age++ / 4.0))));
		if (e.blast < 0) s.trail.add(s.off);
	}

	@Override
	public void submit(State s, PoseStack pose, SubmitNodeCollector c, CameraRenderState camera) {
		Vec3 eye = camera.pos.subtract(s.x, s.y, s.z);
		ribbon(s.trail, pose, c, eye, s.size * 1.35f, s.color, 0.55f);
		ribbon(s.trail, pose, c, eye, s.size * 0.6f, 0xFFFFFF, 0.7f);
		pose.pushPose();
		if (s.blast < 0) {
			pose.translate(s.off.x, s.off.y, s.off.z);
			orb(pose, c, eye.subtract(s.off), s.size, s.ageInTicks, s.color, s.seed, 1);
		} else if (s.blast < 1) {
			// Esfera abre rápido e afina até sumir; o miolo branco apaga primeiro
			float t = s.blast, r = s.size * 5.5f * (1 - (1 - t) * (1 - t) * (1 - t)), out = 1 - t;
			ball(pose, c, r, s.color, 0.5f * out * out);
			ball(pose, c, r * 0.72f, ARGB.srgbLerp(0.6f, 0xFF000000 | s.color, 0xFFFFFFFF), 0.55f * out * out);
			if (t < 0.45f) ball(pose, c, r * 0.5f, 0xFFFFFF, 1 - t / 0.45f);
			bolts(pose, c, eye, r * 1.05f, s.color, 7, s.seed * 31 + (int) (s.ageInTicks / 2), out);
		}
		pose.popPose();
		super.submit(s, pose, c, camera);
	}

	/** A bola de energia; também é o brilho que cresce no cano enquanto carrega. {@code eye} = câmera vista do centro dela. */
	static void orb(PoseStack pose, SubmitNodeCollector c, Vec3 eye, float r, float age, int color, int seed, float power) {
		float pulse = 1 + 0.09f * Mth.sin(age * 1.9f) + 0.05f * Mth.sin(age * 4.7f);
		// De fora pra dentro: o núcleo branco fica por cima das cascas
		ball(pose, c, r * 2.4f * pulse, color, 0.12f * power);
		ball(pose, c, r * 1.95f / pulse, color, 0.17f * power);
		ball(pose, c, r * 1.55f * pulse, color, 0.32f * power);
		ball(pose, c, r * 1.22f / pulse, ARGB.srgbLerp(0.5f, 0xFF000000 | color, 0xFFFFFFFF), 0.6f);
		ball(pose, c, r * 0.95f * pulse, 0xFFFFFF, 1);
		bolts(pose, c, eye, r * 2.1f, color, 6, seed * 31 + (int) (age / 2), power);
	}

	static void ball(PoseStack pose, SubmitNodeCollector c, float r, int rgb, float alpha) {
		int argb = ARGB.color(Mth.clamp((int) (alpha * 255), 0, 255), rgb);
		if (ARGB.alpha(argb) < 5) return;
		c.submitCustomGeometry(pose, MechaPose.GLOW, (last, buffer) -> {
			for (int i = 0; i < SPHERE.length; i += 3) vertex(buffer, last, SPHERE[i] * r, SPHERE[i + 1] * r, SPHERE[i + 2] * r, argb);
		});
	}

	/** Raios tortos em volta da bola; a forma troca a cada semente nova. */
	private static void bolts(PoseStack pose, SubmitNodeCollector c, Vec3 eye, float r, int color, int count, int seed, float alpha) {
		int argb = ARGB.color(Mth.clamp((int) (alpha * 235), 0, 255), ARGB.srgbLerp(0.7f, 0xFF000000 | color, 0xFFFFFFFF));
		if (ARGB.alpha(argb) < 8) return;
		c.submitCustomGeometry(pose, MechaPose.GLOW, (last, buffer) -> {
			RandomSource rnd = RandomSource.create(seed);
			for (int b = 0; b < count; b++) {
				Vec3 a = new Vec3(rnd.nextGaussian(), rnd.nextGaussian(), rnd.nextGaussian()).normalize(), axis = a.cross(new Vec3(rnd.nextGaussian(), rnd.nextGaussian(), rnd.nextGaussian())).normalize();
				Vec3 p = a.scale(r * 0.5);
				for (int i = 1; i <= 5; i++) {
					double t = i * 0.32; // anda em arco ao redor do centro
					Vec3 q = a.scale(Math.cos(t)).add(axis.scale(Math.sin(t))).scale(r * (0.65 + 0.45 * rnd.nextFloat()));
					strip(buffer, last, p, q, eye, r * 0.05f * (1.3f - i * 0.2f), r * 0.05f * (1.1f - i * 0.2f), argb, argb);
					p = q;
				}
			}
		});
	}

	/** Fita virada pra câmera, fina e apagada no começo da lista e cheia no fim. */
	static void ribbon(List<Vec3> pts, PoseStack pose, SubmitNodeCollector c, Vec3 eye, float width, int rgb, float alpha) {
		int n = pts.size();
		if (n < 2) return;
		List<Vec3> copy = List.copyOf(pts);
		c.submitCustomGeometry(pose, MechaPose.GLOW, (last, buffer) -> {
			for (int i = 1; i < n; i++) {
				float a = (i - 1f) / (n - 1), b = (float) i / (n - 1);
				strip(buffer, last, copy.get(i - 1), copy.get(i), eye, width * a, width * b, ARGB.color((int) (255 * alpha * a * a), rgb), ARGB.color((int) (255 * alpha * b * b), rgb));
			}
		});
	}

	private static void strip(VertexConsumer buffer, PoseStack.Pose last, Vec3 p, Vec3 q, Vec3 eye, float wp, float wq, int cp, int cq) {
		Vec3 side = q.subtract(p).cross(eye.subtract(p));
		if (side.lengthSqr() < 1e-9) return;
		side = side.normalize();
		quad(buffer, last, p.add(side.scale(wp)), p.subtract(side.scale(wp)), q.subtract(side.scale(wq)), q.add(side.scale(wq)), cp, cp, cq, cq);
	}

	/** Face vista dos dois lados (o shader esconde o verso). */
	static void quad(VertexConsumer buffer, PoseStack.Pose last, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int ca, int cb, int cc, int cd) {
		vertex(buffer, last, a.x, a.y, a.z, ca);
		vertex(buffer, last, b.x, b.y, b.z, cb);
		vertex(buffer, last, c.x, c.y, c.z, cc);
		vertex(buffer, last, d.x, d.y, d.z, cd);
		vertex(buffer, last, d.x, d.y, d.z, cd);
		vertex(buffer, last, c.x, c.y, c.z, cc);
		vertex(buffer, last, b.x, b.y, b.z, cb);
		vertex(buffer, last, a.x, a.y, a.z, ca);
	}

	static void vertex(VertexConsumer buffer, PoseStack.Pose last, double x, double y, double z, int argb) {
		buffer.addVertex(last, (float) x, (float) y, (float) z).setColor(argb).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(last, 0, 1, 0);
	}

	private static float[] sphere(int rings, int parts) {
		float[] v = new float[rings * parts * 12];
		int o = 0;
		for (int i = 0; i < rings; i++) for (int j = 0; j < parts; j++) for (int k = 0; k < 4; k++) {
			double a = Math.PI * (i + (k == 1 || k == 2 ? 1 : 0)) / rings, b = 2 * Math.PI * (j + k / 2) / parts;
			v[o++] = (float) (Math.sin(a) * Math.cos(b));
			v[o++] = (float) Math.cos(a);
			v[o++] = (float) (Math.sin(a) * Math.sin(b));
		}
		return v;
	}
}

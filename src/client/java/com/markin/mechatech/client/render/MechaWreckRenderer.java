package com.markin.mechatech.client.render;

import com.markin.mechatech.entity.MechaWreck;
import com.markin.mechatech.mecha.MechaData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.state.level.CameraRenderState;

/** Carcaça: o mecha caído de costas, só com as peças que ainda não foram tiradas. */
public class MechaWreckRenderer extends EntityRenderer<MechaWreck, MechaWreckRenderer.State> {
	private final ItemModelResolver items;

	public static class State extends EntityRenderState {
		MechaPose.Parts parts = new MechaPose.Parts();
		float yaw;
		final MechaPose.Anim anim = new MechaPose.Anim();
		MechaWreck wreck;
		float pull;
		Vec3 puller;
	}

	public MechaWreckRenderer(EntityRendererProvider.Context context) {
		super(context);
		this.items = context.getItemModelResolver();
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(MechaWreck e, State s, float pt) {
		super.extractRenderState(e, s, pt);
		MechaData d = e.data();
		s.parts = MechaPose.parts(items, d, e.level());
		s.yaw = e.getYRot();
		s.anim.wreck = true;
		s.wreck = e;
		s.anim.marks = e.marks;
		s.anim.target = e.target;
		s.anim.age = e.tickCount + pt;
		s.anim.pulled = e.pulled();
		s.pull = Mth.lerp(pt, e.pullO, e.pull());
		s.puller = e.puller() == null ? null : e.puller().getEyePosition(pt).subtract(0, 0.5, 0);
	}

	@Override
	public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		s.anim.cam = camera.pos;
		Vec3 mark = s.anim.pulled >= 0 ? s.wreck.marks[s.anim.pulled] : null;
		s.anim.pull = Vec3.ZERO;
		if (mark != null && s.puller != null) {
			// Estica na direção de quem puxa, tremendo cada vez mais, com cabos segurando até arrebentar
			Vec3 joint = mark.subtract(s.wreck.lastPull), to = s.puller.subtract(joint).normalize();
			double j = 0.05 * s.pull;
			s.anim.pull = to.scale(s.pull * 0.9 * s.parts.layout.torso).add(Mth.sin(s.anim.age * 7.3f) * j, s.pull * 0.75 * s.parts.layout.torso + Mth.sin(s.anim.age * 9.1f) * j, Mth.sin(s.anim.age * 8.3f) * j);
			cables(s, pose, collector, joint, joint.add(s.anim.pull), camera.pos);
		}
		s.wreck.lastPull = s.anim.pull;
		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(180f - s.yaw));
		// Bípede cai de costas; os outros desabam no lugar
		var l = s.parts.layout;
		switch (l.frame) {
			case HUMANOID, RAPTOR -> {
				pose.translate(0, l.torso * 0.3f, l.torsoTop * 0.6f);
				pose.mulPose(Axis.XP.rotationDegrees(-86f));
				pose.mulPose(Axis.ZP.rotationDegrees(5f));
			}
			case DRONE -> {
				pose.translate(0, -l.hipY * 0.6f, 0);
				pose.mulPose(Axis.ZP.rotationDegrees(28f));
			}
			case TANK -> pose.mulPose(Axis.ZP.rotationDegrees(19f));
			default -> pose.mulPose(Axis.ZP.rotationDegrees(7f));
		}
		s.anim.view = PartMesh.View.of(camera);
		MechaPose.submit(s.parts, pose, collector, s.lightCoords, s.anim, 6, -1, 0);
		pose.popPose();
		super.submit(s, pose, collector, camera);
	}

	/** Três cabos entre a carcaça e a peça; cada um arrebenta num ponto do puxão. */
	private static void cables(State s, PoseStack pose, SubmitNodeCollector c, Vec3 from, Vec3 to, Vec3 cam) {
		Vec3 o = cam.add(pose.last().pose().getTranslation(new org.joml.Vector3f()).x, pose.last().pose().m31(), pose.last().pose().m32());
		Vec3 along = to.subtract(from), side = along.cross(from.subtract(cam)).normalize(), up = side.cross(along).normalize();
		if (along.lengthSqr() < 1e-4) return;
		int whole = 3 - (int) (s.pull * 3.2f);
		c.submitCustomGeometry(pose, MechaPose.WHITE, (last, buffer) -> {
			for (int i = 0; i < whole; i++) {
				Vec3 off = side.scale((i - 1) * 0.16).add(up.scale(i == 1 ? 0.12 : -0.05)), prev = from.add(off).subtract(o);
				for (int k = 1; k <= 6; k++) {
					double t = k / 6.0, sag = Math.sin(t * Math.PI) * 0.16 * (1 - s.pull);
					Vec3 next = from.add(off).add(along.scale(t)).subtract(0, sag, 0).subtract(o), w = side.scale(0.028);
					int color = i == 1 ? 0xFFB5452A : 0xFF1A1C22;
					PlasmaRenderer.quad(buffer, last, prev.add(w), prev.subtract(w), next.subtract(w), next.add(w), color, color, color, color);
					prev = next;
				}
			}
		});
	}
}

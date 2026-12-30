package com.markin.mechatech.client.render;

import com.markin.mechatech.entity.MechaWreck;
import com.markin.mechatech.mecha.MechaData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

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
	}

	@Override
	public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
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
		MechaPose.submit(s.parts, pose, collector, s.lightCoords, s.anim, 6, -1, 0);
		pose.popPose();
		super.submit(s, pose, collector, camera);
	}
}

package com.markin.mechatech.client.render;

import java.util.List;

import com.markin.mechatech.entity.MissileEntity;
import com.markin.mechatech.items.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;

public class MissileRenderer extends EntityRenderer<MissileEntity, MissileRenderer.State> {
	private final ItemModelResolver items;
	private ItemStack stack; // criado no 1º uso: no registro do renderizador os itens ainda não estão prontos

	public static class State extends EntityRenderState {
		final ItemStackRenderState item = new ItemStackRenderState();
		float yaw, pitch;
	}

	public MissileRenderer(EntityRendererProvider.Context context) {
		super(context);
		items = context.getItemModelResolver();
	}

	@Override
	public State createRenderState() { return new State(); }

	@Override
	public void extractRenderState(MissileEntity e, State s, float pt) {
		super.extractRenderState(e, s, pt);
		s.yaw = Mth.rotLerp(pt, e.yRotO, e.getYRot());
		s.pitch = Mth.lerp(pt, e.xRotO, e.getXRot());
		if (stack == null) {
			stack = new ItemStack(ModItems.MECHA_ARM);
			stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of("missile_arm_rocket"), List.of()));
		}
		items.updateForTopItem(s.item, stack, ItemDisplayContext.NONE, e.level(), null, 0);
	}

	@Override
	public void submit(State s, PoseStack pose, SubmitNodeCollector c, CameraRenderState camera) {
		pose.pushPose();
		pose.translate(0, 0.15, 0);
		pose.mulPose(Axis.YP.rotationDegrees(s.yaw + 180f)); // projétil usa yaw invertido: atan2(x, z)
		pose.mulPose(Axis.XP.rotationDegrees(s.pitch));
		s.item.submit(pose, c, s.lightCoords, OverlayTexture.NO_OVERLAY, 0);
		pose.popPose();
		super.submit(s, pose, c, camera);
	}
}

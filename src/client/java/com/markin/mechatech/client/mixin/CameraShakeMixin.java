package com.markin.mechatech.client.mixin;

import com.markin.mechatech.client.fx.HitFx;

import com.markin.mechatech.client.ColossalClient;
import com.markin.mechatech.colossal.ColossalEntity;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tremor só na imagem (a mira do jogador não muda) e as câmeras do colossal. */
@Mixin(Camera.class)
public abstract class CameraShakeMixin {
	@Shadow private float xRot;
	@Shadow private float yRot;

	@Shadow private Entity entity;
	@Shadow @Final private Quaternionf rotation;
	@Shadow @Final private Minecraft minecraft;

	@Shadow protected abstract void setRotation(float yRot, float xRot);
	@Shadow protected abstract void setPosition(Vec3 at);

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void mechatech$shake(float partialTicks, CallbackInfo ci) {
		if (entity != null && entity.getVehicle() instanceof ColossalEntity c) {
			setRotation(entity.getViewYRot(partialTicks), entity.getViewXRot(partialTicks)); // a 3ª câmera não é espelhada
			setPosition(ColossalClient.camera(c, minecraft, yRot, xRot, partialTicks));
			float sx = HitFx.cameraOffset(0, partialTicks), sy = HitFx.cameraOffset(1, partialTicks);
			setRotation(yRot + sy, xRot + sx);
			rotation.rotateZ(ColossalClient.roll() * Mth.DEG_TO_RAD);
			return;
		}
		float x = HitFx.cameraOffset(0, partialTicks), y = HitFx.cameraOffset(1, partialTicks);
		if (x != 0 || y != 0) setRotation(yRot + y, xRot + x);
	}
}

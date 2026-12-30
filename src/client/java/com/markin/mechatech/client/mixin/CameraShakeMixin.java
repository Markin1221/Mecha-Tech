package com.markin.mechatech.client.mixin;

import com.markin.mechatech.client.fx.HitFx;

import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tremor só na imagem: a mira do jogador não muda. */
@Mixin(Camera.class)
public abstract class CameraShakeMixin {
	@Shadow private float xRot;
	@Shadow private float yRot;

	@Shadow protected abstract void setRotation(float yRot, float xRot);

	@Inject(method = "alignWithEntity", at = @At("TAIL"))
	private void mechatech$shake(float partialTicks, CallbackInfo ci) {
		float x = HitFx.cameraOffset(0, partialTicks), y = HitFx.cameraOffset(1, partialTicks);
		if (x != 0 || y != 0) setRotation(yRot + y, xRot + x);
	}
}

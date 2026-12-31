package com.markin.mechatech.client.mixin;

import com.markin.mechatech.colossal.ColossalEntity;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Piloto do colossal desenhado na pose deste quadro: o braço anda blocos por tick e a posição do tick ficaria pra trás. */
@Mixin(EntityRenderer.class)
public class ColossalPilotMixin {
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void mechatech$seat(Entity e, EntityRenderState s, float pt, CallbackInfo ci) {
		if (!(e.getVehicle() instanceof ColossalEntity c) || c.seatOf(e) < 0) return;
		Vec3 at = c.eye(c.seatOf(e), pt);
		s.x = at.x;
		s.y = at.y - e.getEyeHeight();
		s.z = at.z;
	}
}

package com.markin.mechatech.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.markin.mechatech.client.MechaHud;
import com.markin.mechatech.network.MechaActionPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

/** Botão direito dentro do mecha = 1ª habilidade (pega até o clique mais rápido). */
@Mixin(Minecraft.class)
public class MechaTechClientMixin {
	@Inject(at = @At("HEAD"), method = "startUseItem")
	private void mechatech$useAbility(CallbackInfo info) {
		if (MechaHud.mecha() != null) ClientPlayNetworking.send(new MechaActionPayload(0));
	}
}

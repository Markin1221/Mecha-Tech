package com.markin.mechatech.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.markin.mechatech.client.ColossalClient;
import com.markin.mechatech.client.ColossalHud;
import com.markin.mechatech.client.DismantleClient;
import com.markin.mechatech.client.MechaHud;
import com.markin.mechatech.client.MechaTechClient;

import net.minecraft.client.Minecraft;

/** Botão direito dentro do mecha = 1ª habilidade (pega até o clique mais rápido). */
@Mixin(Minecraft.class)
public class MechaTechClientMixin {
	/** No colossal o botão esquerdo é o golpe da parte pilotada, não bater nem minerar. */
	@Inject(at = @At("HEAD"), method = "startAttack", cancellable = true)
	private void mechatech$punch(CallbackInfoReturnable<Boolean> info) {
		if (ColossalClient.press(0)) info.setReturnValue(false);
	}

	@Inject(at = @At("HEAD"), method = "continueAttack", cancellable = true)
	private void mechatech$noMining(boolean down, CallbackInfo info) {
		if (ColossalHud.colossal() != null) info.cancel();
	}

	@Inject(at = @At("HEAD"), method = "startUseItem", cancellable = true)
	private void mechatech$useAbility(CallbackInfo info) {
		if (ColossalClient.press(1) || DismantleClient.working()) info.cancel();
		if (MechaHud.mecha() != null) MechaTechClient.ability(0);
	}
}

package com.markin.mechatech.client;

import com.markin.mechatech.exo.ExoArmorHandler;
import com.markin.mechatech.exo.ExoArmorItem;
import com.markin.mechatech.exo.ExoModule;
import com.markin.mechatech.network.MechaActionPayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Partes da exo-armadura que rodam no cliente: pulo duplo, mini-jato e o painel de energia. */
final class ExoClient {
	private static final int JET_TICKS = 50;
	private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	private static boolean wasJump, jumped;
	private static int jet;

	private ExoClient() { }

	static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		if (p == null) return;
		boolean jump = mc.options.keyJump.isDown() && mc.screen == null;
		if (p.onGround() || p.isPassenger() || p.isInWater() || p.getAbilities().flying) {
			jumped = false;
			jet = JET_TICKS;
		} else if (jump) {
			Vec3 v = p.getDeltaMovement();
			if (!wasJump && !jumped && ExoArmorHandler.hasModule(p, ExoModule.DOUBLE_JUMP)) {
				jumped = true;
				p.setDeltaMovement(v.x * 1.15, 0.55, v.z * 1.15);
				ClientPlayNetworking.send(new MechaActionPayload(MechaActionPayload.DOUBLE_JUMP));
			} else if (jet > 0 && v.y < 0.25 && ExoArmorHandler.hasModule(p, ExoModule.MINI_JET)) {
				p.setDeltaMovement(v.x * 1.02, Math.min(v.y + 0.14, 0.3), v.z * 1.02);
				if (jet-- % 5 == 0) ClientPlayNetworking.send(new MechaActionPayload(MechaActionPayload.JET));
			}
		}
		wasJump = jump;
	}

	static void renderHud(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer p = mc.player;
		if (p == null || mc.options.hideGui || p.isPassenger() || !ExoArmorHandler.hasModule(p, ExoModule.ENERGY_HUD)) return;
		int x = 6, y = g.guiHeight() - 4 - 4 * 17;
		for (EquipmentSlot slot : SLOTS) {
			ItemStack s = p.getItemBySlot(slot);
			if (ExoArmorItem.isExo(s)) {
				float f = (float) ExoArmorItem.getEnergy(s) / ExoArmorItem.MAX_ENERGY;
				g.fakeItem(s, x, y);
				g.fill(x + 19, y + 6, x + 61, y + 11, 0xB00A1418);
				g.fill(x + 20, y + 7, x + 20 + Math.round(40 * f), y + 10, f > 0.2f ? 0xFF7DF9E8 : 0xFFFF5A5A);
				g.text(mc.font, Math.round(f * 100) + "%", x + 65, y + 5, 0xFFE8EEF5, true);
			}
			y += 17;
		}
	}
}

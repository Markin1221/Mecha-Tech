package com.markin.mechatech.client;

import com.markin.mechatech.colossal.ColossalEntity;
import com.markin.mechatech.colossal.ColossalLimb;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Painel de quem está num posto: vida de cada parte, quem pilota o quê, energia, carga do golpe e a mira (que o jogo só desenha em 1ª pessoa). */
public final class ColossalHud {
	/** x, y, largura, altura de cada parte no boneco (cabeça, torso, braço D, braço E, perna D, perna E; ele olha pra longe de você). */
	private static final int[][] BODY = {{14, 0, 8, 7}, {10, 8, 16, 16}, {27, 8, 6, 20}, {3, 8, 6, 20}, {19, 25, 7, 20}, {10, 25, 7, 20}};

	private ColossalHud() { }

	public static ColossalEntity colossal() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && mc.player.getVehicle() instanceof ColossalEntity c ? c : null;
	}

	private static Component part(int part) { return Component.translatable("hud.mechatech.colossal." + ColossalEntity.RIG.parts.get(part)); }

	/** Tecla R (ou a que o jogador trocou): escolhe a parte na cabeça, conserta nos outros postos. */
	private static final Component REPAIR = Component.keybind("key.mechatech.second_ability");

	static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
		ColossalEntity c = colossal();
		Minecraft mc = Minecraft.getInstance();
		if (c == null || mc.options.hideGui) return;
		int seat = Math.max(0, c.seatOf(mc.player)), rows = BODY.length * 10, h = 24 + rows + 14, w = 196, x = 6, y = (g.guiWidth() - 182) / 2 < w + 10 ? 6 : g.guiHeight() - h - 6; // tela estreita: sobe pra não cobrir a barra de itens
		g.fill(x, y, x + w, y + h, 0xB00A1418);
		g.fill(x, y, x + w, y + 1, 0xFF7DF9E8);
		g.text(mc.font, Component.translatable("entity.mechatech.colossal"), x + 6, y + 5, 0xFF7DF9E8, true);
		Component here = part(ColossalEntity.RIG.seats.get(seat).part());
		g.text(mc.font, here, x + w - 6 - mc.font.width(here), y + 5, 0xFF8FA3B8, false);
		for (int i = 0; i < BODY.length; i++) {
			int[] b = BODY[i];
			float hp = c.partHealth(i) / ColossalEntity.RIG.health.get(i);
			int color = c.broken(i) ? (c.tickCount / 6 % 2 == 0 ? 0xFF8A2A2A : 0xFF2A0E0E) : 0xFF000000 | net.minecraft.util.Mth.hsvToRgb(hp * 0.36f, 0.65f, 0.95f);
			if (c.flash[i] > 0) color = 0xFFFFFFFF;
			g.fill(x + 6 + b[0], y + 26 + b[1], x + 6 + b[0] + b[2], y + 26 + b[1] + b[3], color);
			int by = y + 20 + i * 10;
			g.text(mc.font, part(i), x + 48, by, 0xFFE8EEF5, false);
			g.fill(x + 100, by + 2, x + 138, by + 6, 0xFF1A2A30);
			g.fill(x + 100, by + 2, x + 100 + Math.round(38 * hp), by + 6, color);
			for (int k = 0; k < ColossalEntity.RIG.seats.size(); k++) if (ColossalEntity.RIG.seats.get(k).part() == i) {
				var p = c.pilot(k);
				String name = mc.font.plainSubstrByWidth(p == null ? Component.translatable("hud.mechatech.colossal.free").getString() : p.getName().getString(), 50);
				g.text(mc.font, name, x + 143, by, c.repairing(k) ? 0xFFFFB050 : p == null ? 0xFF6A7682 : p == mc.player ? 0xFF7DF9E8 : 0xFFE8EEF5, false);
			}
		}
		float en = c.energy() / ColossalEntity.MAX_ENERGY;
		g.text(mc.font, Component.translatable("hud.mechatech.energy"), x + 6, y + h - 12, 0xFFE8EEF5, false);
		g.fill(x + 48, y + h - 10, x + w - 6, y + h - 6, 0xFF1A2A30);
		g.fill(x + 48, y + h - 10, x + 48 + Math.round((w - 54) * en), y + h - 6, en < 0.2f ? 0xFFFFB050 : 0xFF58E6FF);
		int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
		if (!mc.options.getCameraType().isFirstPerson()) {
			g.fill(cx - 4, cy, cx + 5, cy + 1, 0xE0FFFFFF);
			g.fill(cx, cy - 4, cx + 1, cy + 5, 0xE0FFFFFF);
		}
		// Embaixo da mira: carga do golpe, recarga da função e, na cabeça, a parte vaga que ela comanda
		ColossalLimb mine = null;
		Component label = Component.empty();
		if (seat > 0) for (ColossalLimb l : c.limbs) if (l.seat == seat) mine = l;
		if (seat == 0) for (int i : c.group()) {
			label = mine == null ? part(c.limbs[i].part) : label.copy().append(" + ").append(part(c.limbs[i].part));
			mine = c.limbs[i];
		}
		if (mine == null) return;
		if (c.broken(mine.part)) label = Component.translatable("hud.mechatech.colossal.broken", REPAIR);
		else if (seat == 0) label = Component.literal("[").append(REPAIR).append("] ").append(label);
		g.text(mc.font, label, cx - mc.font.width(label) / 2, cy + 26, c.broken(mine.part) ? 0xFFFF6060 : 0xFFB8C6D2, true);
		float load = mine.charge(delta.getGameTimeDeltaPartialTick(true));
		if (load > 0 || mine.busy()) bar(g, cx, cy + 13, mine.busy() ? 1 : load, mine.busy() ? 0xFF5A6670 : load >= 1 ? 0xFFFFFFFF : 0xFF58E6FF);
		int cd = c.cooldown(mine);
		if (cd > 0) bar(g, cx, cy + 19, Math.min(1, cd / 100f), 0xFFFFB050);
	}

	private static void bar(GuiGraphicsExtractor g, int cx, int y, float f, int color) {
		g.fill(cx - 21, y - 1, cx + 21, y + 3, 0xB00A1418);
		g.fill(cx - 20, y, cx - 20 + Math.round(40 * f), y + 2, color);
	}
}

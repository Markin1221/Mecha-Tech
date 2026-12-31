package com.markin.mechatech.client;

import com.markin.mechatech.ModSounds;
import com.markin.mechatech.client.fx.HitFx;
import com.markin.mechatech.entity.MechaWreck;
import com.markin.mechatech.items.ModItems;
import com.markin.mechatech.network.DismantlePayload;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * Desmonte com a mão na massa: mire numa peça da carcaça, segure o botão direito pra girar a chave e solte na faixa verde
 * (cada parafuso salta fora); com todos soltos, segure e ande pra trás: a peça estica, os cabos arrebentam e ela vem.
 */
public final class DismantleClient {
	private static final String[] KEYS = {"head", "torso", "arm_left", "arm_right", "legs", "backpack"};
	private static MechaWreck wreck;
	private static int part = -1, wait, held, message;
	private static float gauge, gaugeO, zone = 0.7f, pull, pullO, start;
	private static boolean turning, pulling, slipped;

	private DismantleClient() { }

	/** Com a chave na mão e olhando pra uma peça, o botão direito é da chave. */
	public static boolean working() { return wreck != null; }

	private static float width() { return wreck.tier() > 2 ? 0.2f : 0.26f; }

	static void tick(Minecraft mc) {
		LocalPlayer p = mc.player;
		gaugeO = gauge;
		pullO = pull;
		if (wait > 0) wait--;
		if (message > 0) message--;
		if (p == null || mc.level == null || mc.screen != null || p.isSpectator() || p.isPassenger() || !p.isHolding(ModItems.DISMANTLE_KEY)) {
			drop();
			return;
		}
		if (!turning && !pulling) look(mc, p);
		if (wreck == null) return;
		if (wreck.isRemoved() || !wreck.removable(part) || wreck.marks[part] == null || p.getEyePosition().distanceTo(wreck.marks[part]) > 7.5) {
			drop();
			return;
		}
		boolean down = mc.options.keyUse.isDown();
		if (wreck.bolts(part) < wreck.needed()) bolt(p, down);
		else pull(mc, p, down);
	}

	/** Peça mais perto do centro da tela entre as carcaças em volta. */
	private static void look(Minecraft mc, LocalPlayer p) {
		MechaWreck best = null;
		int bestPart = -1;
		double score = 0.42;
		Vec3 eye = p.getEyePosition(), dir = p.getLookAngle();
		for (MechaWreck w : mc.level.getEntitiesOfClass(MechaWreck.class, p.getBoundingBox().inflate(9))) for (int i = 0; i < 6; i++) {
			if (!w.removable(i) || w.marks[i] == null) continue;
			Vec3 to = w.marks[i].subtract(eye);
			double along = to.dot(dir), off = to.subtract(dir.scale(along)).length() / (0.6 + w.data().scale() / 100.0);
			if (along < 0 || along > 6.5 || off >= score) continue;
			score = off;
			best = w;
			bestPart = i;
		}
		if (best == wreck && bestPart == part) return;
		drop();
		wreck = best;
		part = bestPart;
		if (best != null) best.target = bestPart;
		newZone();
	}

	private static void newZone() { zone = 0.5f + (float) Math.random() * (0.9f - 0.5f - (wreck == null ? 0.2f : width())); }

	private static void drop() {
		if (pulling) send(DismantlePayload.LET_GO, 0);
		if (wreck != null) wreck.target = -1;
		wreck = null;
		part = -1;
		turning = pulling = false;
		gauge = pull = 0;
	}

	private static void bolt(LocalPlayer p, boolean down) {
		if (!turning) {
			if (down && wait == 0) {
				turning = true;
				slipped = false;
				gauge = gaugeO = 0;
			}
			return;
		}
		Vec3 at = wreck.marks[part];
		if (down) {
			gauge += 0.042f + 0.007f * wreck.tier();
			// catraca: cada vez mais aguda conforme aperta
			if (++held % 3 == 0) sound(at, SoundEvents.CHAIN_STEP, 0.6f, 0.8f + gauge * 0.9f);
			if (held % 2 == 0) p.level().addParticle(ParticleTypes.CRIT, at.x, at.y, at.z, (Math.random() - 0.5) * 0.6, 0.3, (Math.random() - 0.5) * 0.6);
			if (gauge < 1) return;
		}
		boolean ok = gauge >= zone && gauge <= zone + width();
		turning = false;
		held = 0;
		wait = 6;
		if (!down && gauge < 0.12f) { // só encostou: não conta
			gauge = 0;
			return;
		}
		slipped = !ok;
		message = 25;
		send(ok ? DismantlePayload.BOLT : DismantlePayload.SLIP, 0);
		sound(at, ok ? ModSounds.HIT_IMPACT : ModSounds.HIT_SLASH, 0.5f, ok ? 1.7f : 0.8f);
		HitFx.jolt(ok ? 0.12f : 0.4f);
		gauge = 0;
		newZone();
	}

	private static void pull(Minecraft mc, LocalPlayer p, boolean down) {
		Vec3 at = wreck.marks[part].subtract(wreck.lastPull);
		float dist = (float) p.position().distanceTo(at);
		if (!down) {
			if (pulling) send(DismantlePayload.LET_GO, 0);
			pulling = false;
			pull = Math.max(0, pull - 0.2f);
			return;
		}
		if (!pulling) {
			if (wait > 0) return;
			pulling = true;
			start = dist;
			held = 0;
			pull = 0;
		}
		start = Math.min(start, dist); // chegou mais perto: a corda folga
		int before = (int) (pull * 3.2f);
		// Andando pra trás vem rápido; encostado na parede, na força do braço, demora
		float want = Math.min(1, (dist - start) / 1.5f + ++held / 110f);
		pull += Math.min(0.07f, Math.max(0, want - pull));
		if (held % 5 == 0) sound(at, ModSounds.CLAW, 0.25f + 0.4f * pull, 0.5f + pull * 0.5f);
		if ((int) (pull * 3.2f) > before) { // um cabo arrebentou
			sound(at, SoundEvents.CHAIN_BREAK, 1.2f, 0.8f + pull * 0.4f);
			sound(at, ModSounds.LASER, 0.3f, 1.8f);
			for (int i = 0; i < 12; i++) p.level().addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, (Math.random() - 0.5) * 2, Math.random() * 1.5, (Math.random() - 0.5) * 2);
			HitFx.jolt(0.25f);
		}
		if (pull < 1 && held % 2 == 0) send(DismantlePayload.PULL, Math.min(0.99f, pull));
		if (pull < 1 || held < 12) return;
		send(DismantlePayload.PULL, 1);
		HitFx.jolt(0.55f);
		pulling = false;
		wait = 14;
		pull = 0;
	}

	private static void send(int action, float value) { ClientPlayNetworking.send(new DismantlePayload(wreck.getId(), part, action, value)); }

	private static void sound(Vec3 p, net.minecraft.sounds.SoundEvent s, float volume, float pitch) {
		Minecraft.getInstance().level.playLocalSound(p.x, p.y, p.z, s, SoundSource.PLAYERS, volume, pitch, false);
	}

	static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (wreck == null || mc.options.hideGui) return;
		int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2, need = wreck.needed(), done = wreck.bolts(part);
		float pt = delta.getGameTimeDeltaPartialTick(true);
		boolean loose = done >= need;
		center(g, mc, Component.translatable("gui.mechatech.slot." + KEYS[part]), cy - 48, 0xFF7DF9E8);
		center(g, mc, Component.translatable(loose ? "hud.mechatech.dismantle.pull" : "hud.mechatech.dismantle.bolt"), cy + 40, loose ? 0xFFFFB050 : 0xFFE8EEF5);
		if (message > 0 && slipped) center(g, mc, Component.translatable("hud.mechatech.dismantle.slip"), cy + 52, 0xFFFF6060);
		// Anel em volta da mira: chave girando com a faixa verde, ou quanto a peça já saiu
		float v = loose ? net.minecraft.util.Mth.lerp(pt, pullO, pull) : net.minecraft.util.Mth.lerp(pt, gaugeO, gauge);
		for (int i = 0; i < 72; i++) {
			float f = i / 72f;
			double a = f * Math.PI * 2 - Math.PI / 2;
			int x = (int) Math.round(cx + Math.cos(a) * 24), y = (int) Math.round(cy + Math.sin(a) * 24);
			boolean green = !loose && f >= zone && f <= zone + width();
			g.fill(x - 1, y - 1, x + 2, y + 2, f <= v && v > 0.01f ? (green ? 0xFFFFFFFF : loose ? 0xFFFFB050 : 0xFF58E6FF) : green ? 0xFF40D060 : 0x90141A20);
		}
		for (int i = 0; i < need; i++) hex(g, cx + (i * 2 - need + 1) * 9, cy - 34, i < done ? 0 : i == done && turning ? v * 9 : 0, i < done);
	}

	private static void center(GuiGraphicsExtractor g, Minecraft mc, Component c, int y, int color) { g.text(mc.font, c, (g.guiWidth() - mc.font.width(c)) / 2, y, color, true); }

	/** Parafuso sextavado que gira junto com a chave; solto, fica só o furo. */
	private static void hex(GuiGraphicsExtractor g, int cx, int cy, float turn, boolean out) {
		for (int y = -6; y <= 6; y++) for (int x = -6; x <= 6; x++) {
			double a = Math.atan2(y, x) + turn, r = Math.sqrt(x * x + y * y), edge = 5.6 * Math.cos(Math.PI / 6) / Math.cos((a % (Math.PI / 3) + Math.PI / 3) % (Math.PI / 3) - Math.PI / 6);
			if (r > edge) continue;
			boolean slot = Math.abs(Math.sin(a) * r) < 0.9 && r < 4;
			g.fill(cx + x, cy + y, cx + x + 1, cy + y + 1, out ? r > edge - 1.4 ? 0xFF3A4152 : 0xFF0A0D12 : slot ? 0xFF20252F : r > edge - 1.3 ? 0xFF6E7790 : 0xFFB6BFD2);
		}
	}
}

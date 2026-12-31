package com.markin.mechatech.client;

import com.markin.mechatech.client.fx.FxConfig;
import com.markin.mechatech.colossal.ColossalActionPayload;
import com.markin.mechatech.colossal.ColossalEntity;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Controles e câmera de quem está num posto do colossal. F5: 1ª pessoa, perto do piloto, mecha inteiro. */
public final class ColossalClient {
	/** Botões segurados: golpe, função e conserto. */
	private static final boolean[] HELD = new boolean[3];
	private static int far = -1, seat = -1;
	/** Olho suavizado (relativo ao mecha) e inclinação da câmera. */
	private static Vec3 soft, lastEye;
	private static float roll;
	private static long time;

	private ColossalClient() { }

	/** Botão esquerdo (0, golpe) ou direito (1, função): devolve true se foi usado pelo colossal. */
	public static boolean press(int button) {
		if (ColossalHud.colossal() == null) return false;
		if (!HELD[button]) send(ColossalActionPayload.PRESS + button);
		HELD[button] = true;
		return true;
	}

	static void tick(Minecraft mc, KeyMapping next, KeyMapping second) {
		ColossalEntity c = ColossalHud.colossal();
		while (next.consumeClick()) if (c != null) send(ColossalActionPayload.SEAT);
		if (c != null) while (second.consumeClick()) { // R: a cabeça escolhe a parte; nos outros postos conserta
			if (c.seatOf(mc.player) == 0) send(ColossalActionPayload.GROUP);
			else if (!HELD[2]) {
				HELD[2] = true;
				send(ColossalActionPayload.REPAIR);
			}
		}
		KeyMapping[] keys = {mc.options.keyAttack, mc.options.keyUse, second};
		for (int i = 0; i < 3; i++) {
			if (!HELD[i] || c != null && mc.screen == null && keys[i].isDown()) continue;
			HELD[i] = false;
			if (c != null) send(i == 2 ? ColossalActionPayload.REPAIR_END : ColossalActionPayload.RELEASE + i);
		}
		int now = c == null ? -1 : mc.options.getCameraType() == CameraType.THIRD_PERSON_FRONT ? 1 : 0, s = c == null ? -1 : c.seatOf(mc.player);
		if (now >= 0 && (now != far || s != seat)) send(now == 1 ? ColossalActionPayload.VIEW_FAR : ColossalActionPayload.VIEW_NEAR);
		if (s != seat) soft = null;
		far = now;
		seat = s;
	}

	private static void send(int action) { ClientPlayNetworking.send(new ColossalActionPayload(action)); }

	/** Posição da câmera neste quadro. */
	public static Vec3 camera(ColossalEntity c, Minecraft mc, float yaw, float pitch, float pt) {
		Vec3 body = c.getPosition(pt), look = Vec3.directionFromRotation(pitch, yaw);
		int s = Math.max(0, c.seatOf(mc.getCameraEntity()));
		CameraType type = mc.options.getCameraType();
		if (type == CameraType.THIRD_PERSON_FRONT) {
			roll = 0;
			return clip(c, body.add(0, 19, 0), look.scale(-40));
		}
		Vec3 eye = c.eye(s, pt).subtract(body);
		long now = System.nanoTime();
		float dt = Mth.clamp((now - time) / 1e9f, 0, 0.2f), m = FxConfig.INSTANCE.camera / 100f;
		time = now;
		if (soft == null) soft = lastEye = eye;
		soft = soft.lerp(eye, 1 - Math.exp(-dt / 0.35f));
		// Inclina pro lado do movimento; com o centro da tela parado, a mira não sai do lugar
		Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
		float side = dt > 0 ? (float) (eye.subtract(lastEye).dot(right) / dt) : 0;
		lastEye = eye;
		roll += (Mth.clamp(side * 0.35f, -7, 7) * m - roll) * (1 - (float) Math.exp(-dt / 0.09f));
		if (FxConfig.INSTANCE.horizon) roll = 0;
		Vec3 at = body.add(soft.lerp(eye, m));
		return type.isFirstPerson() ? at : clip(c, at, s == 0 ? look.scale(-3.6).add(right.scale(0.9)).add(0, 0.6, 0) : look.scale(-4).add(right.scale(ColossalEntity.RIG.seats.get(s).eye().x > 0 ? 2.4 : -2.4)).add(0, 0.9, 0));
	}

	public static float roll() { return roll; }

	private static Vec3 clip(ColossalEntity c, Vec3 from, Vec3 back) {
		HitResult wall = c.level().clip(new ClipContext(from, from.add(back), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, c));
		return wall.getType() == HitResult.Type.MISS ? from.add(back) : wall.getLocation().subtract(back.normalize().scale(0.4));
	}
}

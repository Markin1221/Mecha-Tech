package com.markin.mechatech.client.render;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.markin.mechatech.block.entity.PartForgeBlockEntity;
import com.markin.mechatech.mecha.MechaData;
import com.markin.mechatech.mecha.MechaLayout;
import com.markin.mechatech.mecha.MechaPartData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.Level;

/**
 * Monta e anima o mecha com os modelos 3D das peças. Origem = chão, frente = -Z.
 * Índices: 0 cabeça, 1 torso, 2 braço E, 3 braço D, 4 pernas, 5 mochila. O corpo muda conforme {@link MechaLayout.Frame}.
 */
public final class MechaPose {
	/** Ordem em que a Montadora encaixa as peças. */
	public static final int[] BUILD_ORDER = {4, 1, 2, 3, 0, 5};
	private static final float PX = 1 / 16f;

	/** Modelos prontos de um mecha. Compartilhado por todos os mechas iguais. */
	public static final class Parts {
		final ItemStackRenderState head = new ItemStackRenderState(), torso = new ItemStackRenderState(), pack = new ItemStackRenderState(), hip = new ItemStackRenderState();
		/** Segmentos: [lado 0 esquerdo / 1 direito][0 braço, 1 antebraço, 2 coxa, 3 canela, 4 canela de trás]. */
		final ItemStackRenderState[][] limb = new ItemStackRenderState[2][5];
		final String[] arm = {"", ""};
		boolean[] present = new boolean[6];
		public MechaLayout layout = new MechaLayout(MechaData.EMPTY);
	}

	/** Parâmetros de animação (todos já interpolados). */
	public static final class Anim {
		public float walkPos, walkSpeed, air, land, age, attack, action, headYaw, headPitch;
		public boolean hideHead, shield, wreck;
	}

	private static final Map<MechaData, Parts> CACHE = new HashMap<>();
	private static long cacheTime;

	private MechaPose() { }

	/** Pega os modelos do mecha (montar os ~14 modelos todo quadro pesava). */
	public static Parts parts(ItemModelResolver resolver, MechaData data, Level level) {
		// Renova a cada 5 s: solta mechas que sumiram e modelos antigos depois de recarregar texturas
		long now = System.currentTimeMillis();
		if (now - cacheTime > 5000) {
			CACHE.clear();
			cacheTime = now;
		}
		return CACHE.computeIfAbsent(data.withEnergy(0), d -> build(resolver, d, level));
	}

	private static Parts build(ItemModelResolver r, MechaData data, Level level) {
		Parts p = new Parts();
		p.layout = new MechaLayout(data);
		List<MechaPartData> list = data.parts();
		for (int i = 0; i < 6; i++) p.present[i] = MechaData.present(list.get(i));
		load(r, p.head, data.head(), "", data, level);
		load(r, p.torso, data.torso(), "", data, level);
		load(r, p.pack, data.backpack(), "", data, level);
		load(r, p.hip, data.legs(), "_hip", data, level);
		for (int side = 0; side < 2; side++) {
			String m = side == 0 ? "m" : ""; // o lado esquerdo é espelhado
			MechaPartData a = list.get(2 + side);
			p.arm[side] = a.variant();
			for (int k = 0; k < 5; k++) p.limb[side][k] = new ItemStackRenderState();
			load(r, p.limb[side][0], a, "_up" + m, data, level);
			load(r, p.limb[side][1], a, "_low" + m, data, level);
			if (p.layout.legs().length == 0) continue;
			String s = p.layout.frame == MechaLayout.Frame.SPIDER ? "" : m;
			load(r, p.limb[side][2], data.legs(), "_up" + s, data, level);
			load(r, p.limb[side][3], data.legs(), "_low" + s, data, level);
			if (p.layout.frame == MechaLayout.Frame.BEAST) load(r, p.limb[side][4], data.legs(), "_low2" + s, data, level);
		}
		return p;
	}

	private static void load(ItemModelResolver r, ItemStackRenderState state, MechaPartData part, String segment, MechaData data, Level level) {
		if (!MechaData.present(part)) return;
		ItemStack s = PartForgeBlockEntity.createPart(part.def(), part, data.extra());
		if (!segment.isEmpty()) s.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(part.variant() + segment),
			s.get(DataComponents.CUSTOM_MODEL_DATA).colors()));
		r.updateForTopItem(state, s, ItemDisplayContext.NONE, level, null, 0);
	}

	/**
	 * @param shown      quantas peças (na ordem de montagem) já estão encaixadas; 6 = todas
	 * @param installing progresso (0..1) da peça sendo encaixada agora (-1 = nenhuma)
	 * @param drop       altura de onde a peça desce durante a montagem
	 */
	public static void submit(Parts p, PoseStack pose, SubmitNodeCollector c, int light, Anim a, int shown, float installing, float drop) {
		MechaLayout l = p.layout;
		MechaLayout.Frame f = l.frame;
		MechaLayout.Leg[] legs = l.legs();
		float ph = a.walkPos, sp = Math.min(1f, a.walkSpeed);

		// ===== Passo: ângulos de cada perna; o quadril fica na altura da perna mais esticada (o pé sempre encosta no chão) =====
		float[] thigh = new float[legs.length], knee = new float[legs.length], yaw = new float[legs.length];
		float hip = legs.length == 0 ? l.hipY : 0;
		for (int i = 0; i < legs.length; i++) {
			MechaLayout.Leg g = legs[i];
			float s = Mth.sin(ph + g.phase()), lift = Math.max(0, Mth.cos(ph + g.phase())) * sp, bend = Math.signum(g.knee());
			if (f == MechaLayout.Frame.SPIDER) {
				yaw[i] = g.yaw() - Math.signum(g.yaw()) * s * 16 * sp;
				thigh[i] = g.thigh() + lift * 16 + a.air * 12 - a.land * 10;
				knee[i] = g.knee() - lift * 8 - a.air * 14 - a.land * 8;
				if (a.wreck) { thigh[i] = 100 + i * 3; knee[i] = -24 - i * 5; }
			} else {
				yaw[i] = g.yaw();
				float stride = f == MechaLayout.Frame.BEAST ? 30 : 28;
				thigh[i] = g.thigh() + s * stride * sp - bend * (a.land * 24 + a.air * (g.phase() == 0 ? 26 : 8));
				knee[i] = g.knee() + bend * (lift * 46 + a.land * 46 + a.air * 34);
				if (a.wreck && f == MechaLayout.Frame.BEAST) { thigh[i] = -bend * 85; knee[i] = bend * 160; }
			}
			hip = Math.max(hip, l.reach(thigh[i], knee[i]));
		}
		float breathe = Mth.sin(a.age * 0.07f) * 0.012f * l.torso;
		if (f == MechaLayout.Frame.DRONE) breathe = Mth.sin(a.age * 0.12f) * 0.08f;
		if (f == MechaLayout.Frame.TANK) breathe += Mth.sin(a.age * 0.9f) * 0.006f * l.legs * (1 + sp);
		boolean twoLegs = f == MechaLayout.Frame.HUMANOID || f == MechaLayout.Frame.RAPTOR;
		float roll = twoLegs ? Mth.sin(ph) * 3f * sp : f == MechaLayout.Frame.SPIDER ? Mth.sin(ph * 2) * 1.5f * sp : 0;
		float bodyPitch = f == MechaLayout.Frame.BEAST ? Mth.sin(ph * 2) * 3f * sp + a.air * 8f : 0;
		float twist = twoLegs ? Mth.sin(ph) * 7f * sp : 0;
		float lean = f.pitch + (twoLegs ? 7f * sp : f == MechaLayout.Frame.DRONE ? 14f * sp : 0) + a.air * 4f;

		for (int k = 0; k < 6; k++) {
			int i = BUILD_ORDER[k];
			if (!p.present[i]) continue;
			float t;
			if (k < shown) t = 1f;
			else if (k == shown && installing >= 0) t = installing;
			else continue;
			if (i == 0 && a.hideHead) continue;
			float e = 1f - (1f - t) * (1f - t) * (1f - t), grow = 0.6f + 0.4f * e;

			pose.pushPose();
			pose.translate(0, (1f - e) * drop + hip, 0);
			if (t < 1f) pose.mulPose(Axis.YP.rotationDegrees((1f - e) * 270f));
			pose.mulPose(Axis.ZP.rotationDegrees(roll));
			pose.mulPose(Axis.XP.rotationDegrees(bodyPitch));

			if (i == 4) {
				part(p.hip, pose, c, light, l.legs * grow);
				float u = l.legs * PX;
				for (int n = 0; n < legs.length; n++) {
					MechaLayout.Leg g = legs[n];
					ItemStackRenderState[] seg = p.limb[g.x() < 0 ? 0 : 1];
					pose.pushPose();
					pose.translate(g.x() * u, g.y() * u, g.z() * u);
					pose.mulPose(Axis.YP.rotationDegrees(yaw[n]));
					pose.mulPose(Axis.XP.rotationDegrees(thigh[n]));
					part(seg[2], pose, c, light, l.legs * grow);
					pose.translate(0, -f.thigh * u, 0);
					pose.mulPose(Axis.XP.rotationDegrees(knee[n]));
					part(seg[g.shin().equals("_low2") ? 4 : 3], pose, c, light, l.legs * grow);
					pose.popPose();
				}
				pose.popPose();
				continue;
			}
			// ===== corpo: tudo que vem depois está preso no torso =====
			pose.translate(0, l.torsoBottom - l.hipY + breathe, l.torsoZ);
			pose.mulPose(Axis.YP.rotationDegrees(twist));
			pose.mulPose(Axis.XP.rotationDegrees(-lean));
			float u = l.torso * PX;
			switch (i) {
				case 1 -> part(p.torso, pose, c, light, l.torso * grow);
				case 0 -> {
					pose.translate(0, 13 * u, 0);
					pose.mulPose(Axis.XP.rotationDegrees(lean - bodyPitch));
					pose.translate(0, f.headUp * u, -f.headOut * u);
					pose.mulPose(Axis.YP.rotationDegrees(-a.headYaw - twist));
					pose.mulPose(Axis.XP.rotationDegrees(-a.headPitch));
					part(p.head, pose, c, light, l.head * grow);
				}
				case 5 -> {
					pose.translate(0, 8.5f * u, 4.2f * u);
					part(p.pack, pose, c, light, l.pack * grow);
				}
				default -> arm(p, pose, c, light, a, i - 2, ph, sp, lean - f.pitch * 0.15f, grow);
			}
			pose.popPose();
		}
	}

	private static void arm(Parts p, PoseStack pose, SubmitNodeCollector c, int light, Anim a, int side, float ph, float sp, float lean, float grow) {
		MechaLayout l = p.layout;
		boolean left = side == 0;
		String v = p.arm[side];
		float size = left ? l.armL : l.armR, u = l.torso * PX;
		boolean gun = v.equals("cannon_arm") || v.equals("railgun_arm") || v.equals("plasma_arm");
		// braço balança ao contrário da perna do mesmo lado
		float swing = (left ? -1 : 1) * Mth.sin(ph) * 24f * sp, out = 5f + a.air * 14f;
		float shoulder = lean + l.frame.shoulder + swing + Mth.sin(a.age * 0.06f + side) * 1.5f;
		float elbow = switch (v) {
			case "fist_arm" -> 16;
			case "drill_arm", "saw_arm" -> 40;
			case "shield_arm" -> 28;
			default -> 26;
		} + sp * 14;
		float act = isActive(v) ? Mth.sin(a.action * Mth.PI) : 0;
		if (gun) {
			// Antebraço sempre apontado pra mira, com coice ao atirar
			shoulder = lean - 14 + swing * 0.2f - act * 12;
			elbow = 90 - a.headPitch - shoulder + lean + act * 10;
		} else {
			if (!left) {
				float hit = Mth.sin(Mth.sqrt(a.attack) * Mth.PI);
				shoulder += hit * 78;
				elbow -= hit * elbow * 0.7f;
			}
			shoulder += act * 72;
			elbow -= act * 12;
			if (v.equals("shield_arm") && a.shield) {
				shoulder = lean + 62;
				elbow = 34;
				out = -12;
			}
		}
		if (a.wreck) { shoulder = lean + 20; elbow = 12; out = 38; }
		pose.translate((left ? -8.2f : 8.2f) * u, 11 * u, 0);
		pose.mulPose(Axis.XP.rotationDegrees(shoulder));
		pose.mulPose(Axis.ZP.rotationDegrees(left ? -out : out));
		part(p.limb[side][0], pose, c, light, size * grow);
		pose.translate((left ? -0.3f : 0.3f) * PX * size, -7 * PX * size, 0);
		pose.mulPose(Axis.XP.rotationDegrees(elbow));
		if (v.equals("drill_arm") && (a.attack > 0 || a.action > 0)) pose.mulPose(Axis.YP.rotationDegrees(a.age * 40));
		part(p.limb[side][1], pose, c, light, size * grow);
	}

	private static boolean isActive(String v) {
		return !v.equals("drill_arm") && !v.equals("saw_arm");
	}

	private static void part(ItemStackRenderState st, PoseStack pose, SubmitNodeCollector c, int light, float s) {
		if (st == null || st.isEmpty()) return;
		pose.pushPose();
		pose.scale(s, s, s);
		st.submit(pose, c, light, OverlayTexture.NO_OVERLAY, 0);
		pose.popPose();
	}
}

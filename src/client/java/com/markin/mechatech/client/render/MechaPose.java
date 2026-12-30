package com.markin.mechatech.client.render;

import com.markin.mechatech.client.mixin.ItemStackRenderStateAccessor;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.markin.mechatech.MechaTech;
import org.joml.Vector3fc;

import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.model.geometry.BakedQuad;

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
		/** Dor: quanto o golpe joga o corpo pra trás (+) e pro lado. */
		public float painPitch, painRoll;
		/** Flash de dano (NO_OVERLAY = sem flash). */
		public int overlay = OverlayTexture.NO_OVERLAY;
		/** Preparo do golpe (0..1) e se o movimento de agora é o golpe que saiu dele. */
		public float charge;
		public boolean release;
		/** Desenha só a silhueta nesta cor ARGB (afterimage); 0 = mecha normal. */
		public int ghost;
		/** Camadas de energia por cima, em ARGB (0 = sem): rachaduras de luz e casca de aura. */
		public int cracks, aura;
		/** 1 = inteiro, 0 = dissolvido. */
		public float dissolve = 1;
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
		float lean = f.pitch + (twoLegs ? 7f * sp : f == MechaLayout.Frame.DRONE ? 14f * sp : 0) + a.air * 4f - a.charge * 10f + (a.release ? Mth.sin(a.action * Mth.PI) * 16f : 0); // puxa pra trás e joga o corpo no golpe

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
			pose.mulPose(Axis.ZP.rotationDegrees(roll + a.painRoll * 5f));
			pose.mulPose(Axis.XP.rotationDegrees(bodyPitch + a.painPitch * 5f));

			if (i == 4) {
				part(p.hip, pose, c, a, light, l.legs * grow);
				float u = l.legs * PX;
				for (int n = 0; n < legs.length; n++) {
					MechaLayout.Leg g = legs[n];
					ItemStackRenderState[] seg = p.limb[g.x() < 0 ? 0 : 1];
					pose.pushPose();
					pose.translate(g.x() * u, g.y() * u, g.z() * u);
					pose.mulPose(Axis.YP.rotationDegrees(yaw[n]));
					pose.mulPose(Axis.XP.rotationDegrees(thigh[n]));
					part(seg[2], pose, c, a, light, l.legs * grow);
					pose.translate(0, -f.thigh * u, 0);
					pose.mulPose(Axis.XP.rotationDegrees(knee[n]));
					part(seg[g.shin().equals("_low2") ? 4 : 3], pose, c, a, light, l.legs * grow);
					pose.popPose();
				}
				pose.popPose();
				continue;
			}
			// ===== corpo: tudo que vem depois está preso no torso =====
			pose.translate(0, l.torsoBottom - l.hipY + breathe, l.torsoZ);
			pose.mulPose(Axis.YP.rotationDegrees(twist));
			pose.mulPose(Axis.ZP.rotationDegrees(a.painRoll * 9f));
			pose.mulPose(Axis.XP.rotationDegrees(-lean + a.painPitch * 13f));
			float u = l.torso * PX;
			switch (i) {
				case 1 -> part(p.torso, pose, c, a, light, l.torso * grow);
				case 0 -> {
					pose.translate(0, 13 * u, 0);
					pose.mulPose(Axis.XP.rotationDegrees(lean - bodyPitch));
					pose.translate(0, f.headUp * u, -f.headOut * u);
					pose.mulPose(Axis.YP.rotationDegrees(-a.headYaw - twist));
					pose.mulPose(Axis.XP.rotationDegrees(-a.headPitch + a.painPitch * 16f));
					part(p.head, pose, c, a, light, l.head * grow);
				}
				case 5 -> {
					pose.translate(0, 8.5f * u, 4.2f * u);
					part(p.pack, pose, c, a, light, l.pack * grow);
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
		boolean gun = v.equals("cannon_arm") || v.equals("railgun_arm") || v.equals("plasma_arm") || v.equals("missile_arm");
		// braço balança ao contrário da perna do mesmo lado
		float swing = (left ? -1 : 1) * Mth.sin(ph) * 24f * sp, out = 5f + a.air * 14f;
		float shoulder = lean + l.frame.shoulder + swing + Mth.sin(a.age * 0.06f + side) * 1.5f;
		float elbow = switch (v) {
			case "fist_arm" -> 16;
			case "drill_arm", "saw_arm" -> 40;
			case "blade_arm" -> 58;
			case "shield_arm" -> 28;
			default -> 26;
		} + sp * 14;
		// Golpe preparado já parte de cima; sem preparo o braço sobe e desce
		float act = a.release ? a.action * a.action : isActive(v) ? Mth.sin(a.action * Mth.PI) : 0;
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
			// a lâmina sobe até o alto e desce cortando; os outros só avançam
			boolean blade = v.equals("blade_arm");
			act = Math.max(act, a.charge);
			shoulder += act * (blade ? 150 : 95) - (a.release ? Mth.sin(a.action * Mth.PI) * 40f : 0);
			elbow -= act * 12;
			if (blade) out += act * 25;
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
		part(p.limb[side][0], pose, c, a, light, size * grow);
		pose.translate((left ? -0.3f : 0.3f) * PX * size, -7 * PX * size, 0);
		pose.mulPose(Axis.XP.rotationDegrees(elbow));
		if (v.equals("drill_arm") && (a.attack > 0 || a.action > 0)) pose.mulPose(Axis.YP.rotationDegrees(a.age * 40));
		part(p.limb[side][1], pose, c, a, light, size * grow);
	}

	private static boolean isActive(String v) {
		return !v.equals("drill_arm") && !v.equals("saw_arm");
	}

	private static final int FULL_BRIGHT = 0xF000F0;
	private static final Identifier WHITE = MechaTech.id("textures/entity/fx/white.png"), CRACKS = MechaTech.id("textures/entity/fx/energy_cracks.png"),
		NOISE = MechaTech.id("textures/entity/fx/dissolve_noise.png");

	private static void part(ItemStackRenderState st, PoseStack pose, SubmitNodeCollector c, Anim a, int light, float s) {
		if (st == null || st.isEmpty()) return;
		pose.pushPose();
		pose.scale(s, s, s);
		if (a.ghost != 0) {
			energy(st, pose, c, WHITE, a.ghost);
		} else {
			if (a.dissolve < 1 || a.overlay != OverlayTexture.NO_OVERLAY) entity(st, pose, c, light, a.overlay, a.dissolve);
			else st.submit(pose, c, light, OverlayTexture.NO_OVERLAY, 0);
			if (a.cracks != 0) energy(st, pose, c, CRACKS, a.cracks);
			if (a.aura != 0) {
				pose.scale(1.07f, 1.07f, 1.07f);
				energy(st, pose, c, WHITE, a.aura);
			}
		}
		pose.popPose();
	}

	private interface QuadDrawer {
		void draw(PoseStack.Pose last, VertexConsumer buffer, List<BakedQuad> quads, int[] tints);
	}

	/** Redesenha as faces da peça com outro shader. type null = textura da própria peça. */
	private static void redraw(ItemStackRenderState st, PoseStack pose, SubmitNodeCollector c, java.util.function.Function<Identifier, RenderType> type, QuadDrawer drawer) {
		ItemStackRenderStateAccessor acc = (ItemStackRenderStateAccessor) st;
		pose.pushPose();
		pose.translate(-0.5f, -0.5f, -0.5f); // o item é centralizado pelo jogo na hora de desenhar
		for (int i = 0; i < acc.mechatech$count(); i++) {
			ItemStackRenderState.LayerRenderState layer = acc.mechatech$layers()[i];
			List<BakedQuad> quads = layer.prepareQuadList();
			if (quads.isEmpty()) continue;
			int[] tints = layer.tintLayers().toIntArray();
			c.submitCustomGeometry(pose, type.apply(quads.getFirst().materialInfo().sprite().atlasLocation()), (last, buffer) -> drawer.draw(last, buffer, quads, tints));
		}
		pose.popPose();
	}

	/** Mesma peça com o shader de entidade: aceita flash de dano e dissolve (o de item ignora os dois). */
	private static void entity(ItemStackRenderState st, PoseStack pose, SubmitNodeCollector c, int light, int overlay, float dissolve) {
		int alpha = ARGB.color((int) (Mth.clamp(dissolve, 0, 1) * 255), 0xFFFFFF);
		redraw(st, pose, c, atlas -> dissolve < 1 ? RenderTypes.entityCutoutDissolve(atlas, NOISE) : RenderTypes.entityCutout(atlas), (last, buffer, quads, tints) -> {
			QuadInstance q = new QuadInstance();
			q.setLightCoords(light);
			q.setOverlayCoords(overlay);
			for (BakedQuad quad : quads) {
				int t = quad.materialInfo().tintIndex();
				q.setColor((t >= 0 && t < tints.length ? tints[t] : -1) & alpha);
				buffer.putBakedQuad(last, quad, q);
			}
		});
	}

	/** Camada acesa e transparente por cima das faces; a textura é projetada pela posição, não pelo atlas. */
	private static void energy(ItemStackRenderState st, PoseStack pose, SubmitNodeCollector c, Identifier texture, int argb) {
		redraw(st, pose, c, atlas -> RenderTypes.entityTranslucentEmissive(texture), (last, buffer, quads, tints) -> {
			for (BakedQuad quad : quads) {
				Direction d = quad.direction();
				for (int v = 0; v < 4; v++) {
					Vector3fc p = quad.position(v);
					// o modelo vai de -1 a 2 blocos: cabe inteiro em 0..1 da textura
					float u = (d.getAxis() == Direction.Axis.X ? p.z() : p.x()) / 3f + 1 / 3f, w = (d.getAxis() == Direction.Axis.Y ? p.z() : p.y()) / 3f + 1 / 3f;
					buffer.addVertex(last, p.x(), p.y(), p.z()).setColor(argb).setUv(u, w).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT)
						.setNormal(last, d.getStepX(), d.getStepY(), d.getStepZ());
				}
			}
		});
	}
}

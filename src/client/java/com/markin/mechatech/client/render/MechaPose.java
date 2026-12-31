package com.markin.mechatech.client.render;

import com.markin.mechatech.MechaTech;

import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

import net.minecraft.client.renderer.rendertype.RenderTypes;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.markin.mechatech.block.entity.PartForgeBlockEntity;
import com.markin.mechatech.entity.MechaAnim;
import com.markin.mechatech.entity.MechaRig;
import com.markin.mechatech.mecha.MechaData;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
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

	private static final MechaLayout NO_LAYOUT = new MechaLayout(MechaData.EMPTY);

	/** Modelos prontos de um mecha. Compartilhado por todos os mechas iguais. */
	public static final class Parts {
		PartMesh[] head, torso, pack, hip;
		/** Segmentos: [lado 0 esquerdo / 1 direito][0 braço, 1 antebraço, 2 coxa, 3 canela, 4 canela de trás]. */
		final PartMesh[][][] limb = new PartMesh[2][5][];
		final String[] arm = {"", ""};
		boolean[] present = new boolean[6];
		/** Mechas com esqueleto: malha e escala de cada bone. */
		final Map<String, Seg> rig = new HashMap<>();
		public MechaLayout layout = NO_LAYOUT;
		private long used;
	}

	record Seg(PartMesh[] mesh, float scale) { }

	/** Parâmetros de animação (todos já interpolados). */
	public static final class Anim {
		public float walkPos, walkSpeed, air, land, age, attack, action, headYaw, headPitch;
		public boolean hideHead, shield, wreck;
		/** Desmonte: peça na mira, peça sendo puxada (deslocada no mundo) e onde guardar o centro de cada uma. */
		int target = -1, pulled = -1;
		Vec3 pull = Vec3.ZERO;
		Vec3[] marks;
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
		PartMesh.View view = PartMesh.View.NONE;
		/** Coice do plasma e o braço dele; sink recebe a ponta do cano no mundo. */
		float recoil, plasma;
		int plasmaSide;
		MechaAnim sink;
		Vec3 cam = Vec3.ZERO;
	}

	private static final Map<MechaData, Parts> CACHE = new HashMap<>();
	private static long cacheTime;

	private MechaPose() { }

	/** Pega os modelos do mecha (montar os ~14 modelos todo quadro pesava). */
	public static Parts parts(ItemModelResolver resolver, MechaData data, Level level) {
		long now = System.currentTimeMillis();
		if (now - cacheTime > 5000) { // solta só os mechas que sumiram
			CACHE.values().removeIf(p -> now - p.used > 5000);
			cacheTime = now;
		}
		Parts p = CACHE.computeIfAbsent(data.withEnergy(0), d -> build(resolver, d, level));
		p.used = now;
		return p;
	}

	/** Texturas recarregadas: os modelos guardados não valem mais. */
	static void clear() { CACHE.clear(); }

	private static Parts build(ItemModelResolver r, MechaData data, Level level) {
		Parts p = new Parts();
		p.layout = new MechaLayout(data);
		List<MechaPartData> list = data.parts();
		for (int i = 0; i < 6; i++) p.present[i] = MechaData.present(list.get(i));
		p.head = load(r, data.head(), "", data, level);
		p.torso = load(r, data.torso(), "", data, level);
		p.pack = load(r, data.backpack(), "", data, level);
		p.hip = load(r, data.legs(), "_hip", data, level);
		for (int side = 0; side < 2; side++) {
			String m = side == 0 ? "m" : ""; // o lado esquerdo é espelhado
			MechaPartData a = list.get(2 + side);
			p.arm[side] = a.variant();
			p.limb[side][0] = load(r, a, "_up" + m, data, level);
			p.limb[side][1] = load(r, a, "_low" + m, data, level);
			if (p.layout.legs().length == 0) continue;
			String s = p.layout.frame == MechaLayout.Frame.SPIDER ? "" : m;
			p.limb[side][2] = load(r, data.legs(), "_up" + s, data, level);
			p.limb[side][3] = load(r, data.legs(), "_low" + s, data, level);
			if (p.layout.frame == MechaLayout.Frame.BEAST) p.limb[side][4] = load(r, data.legs(), "_low2" + s, data, level);
		}
		rig(r, p, data, level);
		return p;
	}

	/** Pendura as peças nos bones do esqueleto (lado esquerdo = malha espelhada). */
	private static void rig(ItemModelResolver r, Parts p, MechaData d, Level level) {
		MechaLayout l = p.layout;
		MechaLayout.Frame f = l.frame;
		boolean four = f == MechaLayout.Frame.BEAST, spider = f == MechaLayout.Frame.SPIDER;
		p.rig.put("body", new Seg(four || spider ? load(r, d.legs(), "_body", d, level) : p.hip, l.legs));
		if (four || spider) for (int i = 0; i < 4; i++) p.rig.put("tail" + i, new Seg(load(r, d.legs(), "_tail" + i, d, level), l.legs));
		p.rig.put("torso", new Seg(p.torso, l.torso));
		p.rig.put("pack", new Seg(p.pack, l.pack));
		boolean beast = d.head().variant().equals("beast_head");
		p.rig.put("head", new Seg(beast ? load(r, d.head(), "_skull", d, level) : p.head, l.head));
		if (beast) p.rig.put("jaw", new Seg(load(r, d.head(), "_jaw", d, level), l.head));
		for (int side = 0; side < 2; side++) {
			String m = side == 0 ? "m" : "", s = side == 0 ? "L" : "R";
			MechaPartData a = side == 0 ? d.armLeft() : d.armRight();
			float size = side == 0 ? l.armL : l.armR;
			p.rig.put("arm" + s + "_up", new Seg(p.limb[side][0], size));
			PartMesh[] low = p.limb[side][1], finger = null, prong = null;
			if (List.of("cannon_arm", "railgun_arm", "drill_arm", "saw_arm").contains(a.variant())) {
				boolean spins = a.variant().equals("drill_arm") || a.variant().equals("saw_arm");
				low = load(r, a, "_stock" + m, d, level);
				p.rig.put((spins ? "bit" : "barrel") + s, new Seg(load(r, a, (spins ? "_bit" : "_barrel") + m, d, level), size));
			}
			if (a.variant().equals("claw_arm")) {
				low = load(r, a, "_palm" + m, d, level);
				finger = load(r, a, "_finger" + m, d, level);
			} else if (a.variant().equals("plasma_arm")) {
				low = load(r, a, "_stock" + m, d, level);
				prong = load(r, a, "_prong" + m, d, level);
				p.rig.put("barrel" + s, new Seg(load(r, a, "_barrel" + m, d, level), size));
			}
			p.rig.put("arm" + s + "_low", new Seg(low, size));
			for (int i = 0; i < 3; i++) {
				if (finger != null) p.rig.put("finger" + s + i, new Seg(finger, size));
				if (prong != null) p.rig.put("prong" + s + i, new Seg(prong, size));
			}
			if (l.legs().length == 0) continue;
			if (!four) {
				PartMesh[] shin = spider ? p.limb[side][3] : load(r, d.legs(), "_shin" + m, d, level);
				for (String k : spider ? new String[] {"F", "M", "B"} : new String[] {"F"}) {
					p.rig.put(k + s + "_up", new Seg(p.limb[side][2], l.legs));
					p.rig.put(k + s + "_low", new Seg(shin, l.legs));
				}
				if (!spider) p.rig.put("F" + s + "_foot", new Seg(load(r, d.legs(), "_foot" + m, d, level), l.legs));
				continue;
			}
			PartMesh[] paw = load(r, d.legs(), "_paw" + m, d, level);
			for (String k : new String[] {"F", "B"}) {
				p.rig.put(k + s + "_up", new Seg(p.limb[side][2], l.legs));
				p.rig.put(k + s + "_low", new Seg(load(r, d.legs(), (k.equals("F") ? "_shin" : "_shin2") + m, d, level), l.legs));
				p.rig.put(k + s + "_paw", new Seg(paw, l.legs));
			}
		}
	}

	private static PartMesh[] load(ItemModelResolver r, MechaPartData part, String segment, MechaData data, Level level) {
		if (!MechaData.present(part)) return null;
		ItemStack s = PartForgeBlockEntity.createPart(part.def(), part, data.extra());
		if (!segment.isEmpty()) s.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(part.variant() + segment),
			s.get(DataComponents.CUSTOM_MODEL_DATA).colors()));
		ItemStackRenderState state = new ItemStackRenderState();
		r.updateForTopItem(state, s, ItemDisplayContext.NONE, level, null, 0);
		return PartMesh.of(state);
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
		float lean = f.pitch + (twoLegs ? 7f * sp : f == MechaLayout.Frame.DRONE ? 14f * sp : 0) + a.air * 4f - a.recoil * 6f - a.charge * 10f + (a.release ? Mth.sin(a.action * Mth.PI) * 16f : 0); // puxa pra trás e joga o corpo no golpe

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
			if (i == a.pulled) pose.last().pose().translateLocal((float) a.pull.x, (float) a.pull.y, (float) a.pull.z);
			if (a.marks != null) a.aura = i == a.target ? 0x005CF6E8 | (int) (90 + 60 * Mth.sin(a.age * 0.35f)) << 24 : 0;
			pose.translate(0, (1f - e) * drop + hip, 0);
			if (t < 1f) pose.mulPose(Axis.YP.rotationDegrees((1f - e) * 270f));
			pose.mulPose(Axis.ZP.rotationDegrees(roll + a.painRoll * 5f));
			pose.mulPose(Axis.XP.rotationDegrees(bodyPitch + a.painPitch * 5f));

			if (i == 4) {
				mark(a, pose, i, 0, 0);
				part(p.hip, pose, c, a, light, l.legs * grow);
				float u = l.legs * PX;
				for (int n = 0; n < legs.length; n++) {
					MechaLayout.Leg g = legs[n];
					PartMesh[][] seg = p.limb[g.x() < 0 ? 0 : 1];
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
				case 1 -> {
					mark(a, pose, i, 8 * u, 0);
					part(p.torso, pose, c, a, light, l.torso * grow);
				}
				case 0 -> {
					pose.translate(0, 13 * u, 0);
					pose.mulPose(Axis.XP.rotationDegrees(lean - bodyPitch));
					pose.translate(0, f.headUp * u, -f.headOut * u);
					pose.mulPose(Axis.YP.rotationDegrees(-a.headYaw - twist));
					pose.mulPose(Axis.XP.rotationDegrees(-a.headPitch + a.painPitch * 16f));
					mark(a, pose, i, 3 * PX * l.head, 0);
					part(p.head, pose, c, a, light, l.head * grow);
				}
				case 5 -> {
					pose.translate(0, 8.5f * u, 4.2f * u);
					mark(a, pose, i, 0, 2 * PX * l.pack);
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
			if (side == a.plasmaSide && v.equals("plasma_arm")) { // carga treme, tiro joga o braço pra trás
				float shake = a.plasma * a.plasma * 1.6f * Mth.sin(a.age * 4.1f);
				shoulder += shake - a.recoil * 16f;
				elbow += -shake + a.recoil * 34f;
			}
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
		if (a.wreck) { shoulder = lean + (l.frame == MechaLayout.Frame.BEAST ? 74 : 20); elbow = 12; out = 38; } // fera cai de barriga: braços pra frente, não dentro do chão
		pose.translate((left ? -8.2f : 8.2f) * u, 11 * u, 0);
		pose.mulPose(Axis.XP.rotationDegrees(shoulder));
		pose.mulPose(Axis.ZP.rotationDegrees(left ? -out : out));
		part(p.limb[side][0], pose, c, a, light, size * grow);
		pose.translate((left ? -0.3f : 0.3f) * PX * size, -7 * PX * size, 0);
		mark(a, pose, 2 + side, 0, 0);
		pose.mulPose(Axis.XP.rotationDegrees(elbow));
		if (v.equals("drill_arm") && (a.attack > 0 || a.action > 0)) pose.mulPose(Axis.YP.rotationDegrees(a.age * 40));
		part(p.limb[side][1], pose, c, a, light, size * grow);
	}

	private static void mark(Anim a, PoseStack pose, int part, float y, float z) {
		if (a.marks == null) return;
		Vector3f v = pose.last().pose().transformPosition(new Vector3f(0, y, z));
		a.marks[part] = a.cam.add(v.x, v.y, v.z);
	}

	/** Guarda onde a ponta do cano ficou no mundo; y = distância do ponto atual até ela, ao longo do braço. */
	static void muzzle(PoseStack pose, Anim a, float y) {
		Vector3f at = pose.last().pose().transformPosition(new Vector3f(0, y, 0)), from = pose.last().pose().transformPosition(new Vector3f());
		a.sink.tip(a.cam.add(at.x, at.y, at.z), new Vec3(at.sub(from).normalize()));
	}

	private static boolean isActive(String v) {
		return !v.equals("drill_arm") && !v.equals("saw_arm");
	}

	private static final Identifier NOISE = MechaTech.id("textures/entity/fx/dissolve_noise.png");
	static final RenderType WHITE = energyType("white"), CRACKS = energyType("energy_cracks");

	/** Luz pura: não escurece conforme o lado da face (plasma e rastros). */
	static final RenderType GLOW = RenderType.create("mechatech_glow", RenderSetup.builder(RenderPipelines.EYES).withTexture("Sampler0", MechaTech.id("textures/entity/fx/white.png")).createRenderSetup());

	/** Igual ao entityTranslucentEmissive, mas sem ordenar as faces a cada quadro: a camada é de uma cor só, a ordem não muda nada. */
	private static RenderType energyType(String texture) {
		return RenderType.create("mechatech_" + texture, RenderSetup.builder(RenderPipelines.ENTITY_TRANSLUCENT_EMISSIVE)
			.withTexture("Sampler0", MechaTech.id("textures/entity/fx/" + texture + ".png")).useOverlay().createRenderSetup());
	}

	static void part(PartMesh[] part, PoseStack pose, SubmitNodeCollector c, Anim a, int light, float s) {
		if (part == null) return;
		pose.pushPose();
		pose.scale(s, s, s);
		pose.translate(-0.5f, -0.5f, -0.5f); // o item é centralizado pelo jogo na hora de desenhar
		for (PartMesh m : part) {
			if (a.ghost != 0) {
				// só o lado da frente, com a opacidade que os dois lados somados dariam
				int alpha = ARGB.alpha(a.ghost), both = a.view.cull() ? alpha * 2 - alpha * alpha / 255 : alpha;
				m.energy(pose, c, WHITE, both << 24 | a.ghost & 0xFFFFFF, a.view);
				continue;
			}
			// O shader de item ignora flash de dano e dissolve; o de entidade aceita os dois
			if (a.dissolve < 1) {
				m.submit(pose, c, RenderTypes.entityCutoutDissolve(m.atlas, NOISE), light, a.overlay, ARGB.color((int) (Mth.clamp(a.dissolve, 0, 1) * 255), 0xFFFFFF), PartMesh.View.NONE);
			} else {
				m.submit(pose, c, a.overlay != OverlayTexture.NO_OVERLAY ? RenderTypes.entityCutout(m.atlas) : m.type, light, a.overlay, -1, a.view);
			}
			if (a.cracks != 0) m.energy(pose, c, CRACKS, a.cracks, a.view);
			if (a.aura != 0) {
				pose.pushPose();
				pose.translate(0.5f, 0.5f, 0.5f);
				pose.scale(1.07f, 1.07f, 1.07f);
				pose.translate(-0.5f, -0.5f, -0.5f);
				m.energy(pose, c, WHITE, a.aura, PartMesh.View.NONE);
				pose.popPose();
			}
		}
		pose.popPose();
	}
}

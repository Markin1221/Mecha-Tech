package com.markin.mechatech.client.render;

import com.markin.mechatech.MechaTech;
import com.markin.mechatech.colossal.ColossalEntity;
import com.markin.mechatech.colossal.ColossalLimb;
import com.markin.mechatech.items.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Desenha cada peça do colossal no osso dela, com a pose calculada em {@link com.markin.mechatech.colossal.ColossalRig}. */
public class ColossalRenderer extends EntityRenderer<ColossalEntity, ColossalRenderer.State> {
	/** Armadura, detalhe e luz: inteiro, desligado e parte destruída. */
	private static final List<Integer> ON = List.of(0xFF35506F, 0xFFE8A33A, 0xFF58E6FF), OFF = List.of(0xFF35506F, 0xFFE8A33A, 0xFF1C2A30), BROKEN = List.of(0xFF23262B, 0xFF3A2E22, 0xFF120C0A);

	public static class State extends EntityRenderState {
		Matrix4f[] bones = new Matrix4f[0];
		PartMesh[][] mesh = new PartMesh[ColossalEntity.RIG.bones.size()][];
		int[] overlay = new int[ColossalEntity.RIG.bones.size()];
		float yaw;
		/** Cabeça escondida pra quem está dentro dela com a câmera perto. */
		boolean inside;
		PartMesh[] pod;
		Vec3[] seat = new Vec3[ColossalEntity.RIG.seats.size()];
		float[] seatYaw = new float[seat.length];
		/** Por membro: brilho da carga, escudo e rastro. */
		final float[] glow = new float[4], shield = new float[4];
		final List<List<Trail>> trail = new java.util.ArrayList<>();
		float age;
		final MechaPose.Anim anim = new MechaPose.Anim();
	}

	private record Trail(float age, Vec3 a, Vec3 b) { }

	private final ItemModelResolver items;
	private final Map<String, PartMesh[]> meshes = new HashMap<>();
	/** De que parte (vida) é cada osso. */
	private final int[] owner = new int[ColossalEntity.RIG.bones.size()];
	/** De que membro é cada osso que brilha carregando (-1 = nenhum). */
	private final int[] limb = ColossalEntity.RIG.bones.stream().mapToInt(b -> !b.matches("(hand|arm_low|foot|leg_low).") ? -1 : (b.matches("hand.|arm.*") ? 0 : 2) + (b.endsWith("R") ? 0 : 1)).toArray();

	public ColossalRenderer(EntityRendererProvider.Context context) {
		super(context);
		items = context.getItemModelResolver();
		shadowRadius = 5;
		ColossalEntity.RIG.hits.forEach(h -> owner[h.bone()] = h.part());
	}

	@Override public State createRenderState() { return new State(); }
	@Override protected AABB getBoundingBoxForCulling(ColossalEntity e) { return AABB.ofSize(e.position().add(0, 16, 0), 26, 36, 26); }

	@Override
	public void extractRenderState(ColossalEntity e, State s, float pt) {
		super.extractRenderState(e, s, pt);
		Minecraft mc = Minecraft.getInstance();
		s.bones = e.bones(pt);
		s.yaw = e.bodyRot(pt);
		s.inside = mc.options.getCameraType() != net.minecraft.client.CameraType.THIRD_PERSON_FRONT && mc.getCameraEntity() != null && mc.getCameraEntity().getVehicle() == e && e.seatOf(mc.getCameraEntity()) == 0;
		for (int i = 0; i < s.mesh.length; i++) {
			int part = owner[i];
			s.mesh[i] = mesh(ColossalEntity.RIG.bones.get(i), e.broken(part) ? BROKEN : e.isVehicle() ? ON : OFF, e.level());
			s.overlay[i] = e.flash[part] > 2 ? OverlayTexture.pack(OverlayTexture.u(0.7f), OverlayTexture.v(false)) : OverlayTexture.NO_OVERLAY;
		}
		s.pod = mesh("pod", ON, e.level());
		Vec3 at = new Vec3(s.x, s.y, s.z);
		for (int i = 0; i < s.seat.length; i++) {
			var p = e.pilot(i);
			s.seat[i] = e.eye(i, pt).subtract(at);
			s.seatYaw[i] = p == null ? s.yaw : p.getViewYRot(pt);
		}
		s.age = e.tickCount + pt;
		s.trail.clear();
		for (ColossalLimb l : e.limbs) {
			s.glow[l.index] = l.charge(pt);
			s.shield[l.index] = l.shield(pt);
			s.trail.add(trail(e, l, s.age, pt));
		}
	}

	/** Rastro do punho ou do pé durante o golpe. */
	private static List<Trail> trail(ColossalEntity e, ColossalLimb l, float age, float pt) {
		var t = l.trail;
		if (l.striking()) {
			Vec3 up = new Vec3(0, l.leg ? 1 : 1.5, 0), f = e.tip(l, pt);
			t.addLast(new Trail(age, f.add(up), f.subtract(up)));
		}
		while (t.peekFirst() instanceof Trail x && (age - x.age > 6 || age < x.age || t.size() > 80)) t.removeFirst();
		return t.stream().map(x -> (Trail) x).toList();
	}

	private PartMesh[] mesh(String bone, List<Integer> colors, Level level) {
		return meshes.computeIfAbsent(bone + colors.get(2), k -> {
			ItemStack stack = new ItemStack(ModItems.COLOSSAL_BEACON);
			stack.set(DataComponents.ITEM_MODEL, MechaTech.id("colossal_part"));
			stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(bone), colors));
			ItemStackRenderState state = new ItemStackRenderState();
			items.updateForTopItem(state, stack, ItemDisplayContext.NONE, level, null, 0);
			return PartMesh.of(state);
		});
	}

	/** Escudo de energia na frente do antebraço: placas hexagonais que abrem do centro, com a borda mais forte. */
	private static void shield(State s, int l, PoseStack pose, SubmitNodeCollector c) {
		float open = s.shield[l], u = ColossalEntity.RIG.unit;
		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(180 - s.yaw));
		org.joml.Vector3f at = s.bones[ColossalEntity.RIG.bone("arm_low" + (l == 0 ? "R" : "L"))].transformPosition(new org.joml.Vector3f(0, -6, 0)).mul(u);
		pose.translate(at.x, at.y, at.z - 3.4f);
		c.submitCustomGeometry(pose, MechaPose.GLOW, (last, buffer) -> {
			int blue = com.markin.mechatech.client.fx.ColossalFx.BLUE;
			for (int q = -2; q <= 2; q++) for (int r = Math.max(-2, -q - 2); r <= Math.min(2, -q + 2); r++) {
				double x = 2.3 * (q * 1.5), y = 2.3 * Math.sqrt(3) * (r + q / 2.0), far = Math.sqrt(x * x + y * y) / 8, size = 2.1 * Math.clamp(open * 2.2 - far, 0, 1), bend = far * far * 1.8;
				if (size <= 0.05) continue;
				int fill = (int) (46 + 30 * Math.sin(s.age * 0.3 + q * 1.3 + r)) << 24 | blue, edge = 0xD0000000 | blue;
				Vec3 m = new Vec3(x, y, bend);
				for (int k = 0; k < 6; k++) {
					double a = Math.PI / 3 * k, b = a + Math.PI / 3;
					Vec3 p = m.add(Math.cos(a) * size, Math.sin(a) * size, 0), n = m.add(Math.cos(b) * size, Math.sin(b) * size, 0);
					PlasmaRenderer.quad(buffer, last, m, p, n, m, fill, fill, fill, fill);
					PlasmaRenderer.quad(buffer, last, p, m.lerp(p, 0.9), m.lerp(n, 0.9), n, edge, blue, blue, edge);
				}
			}
		});
		pose.popPose();
	}

	private static int fade(float age) { return (int) (Math.clamp(1 - age / 6, 0, 1) * 170) << 24 | com.markin.mechatech.client.fx.ColossalFx.BLUE; }

	@Override
	public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
		s.anim.view = PartMesh.View.of(camera);
		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(180 - s.yaw));
		float u = ColossalEntity.RIG.unit;
		pose.scale(u, u, u);
		for (int i = 0; i < s.bones.length; i++) {
			if (s.inside && ColossalEntity.RIG.bones.get(i).equals("head")) continue; // o piloto está dentro dela
			pose.pushPose();
			pose.mulPose(s.bones[i]);
			s.anim.overlay = s.overlay[i];
			float glow = limb[i] < 0 ? 0 : s.glow[limb[i]];
			s.anim.cracks = glow > 0 ? (int) (200 * glow) << 24 | com.markin.mechatech.client.fx.ColossalFx.BLUE : 0;
			MechaPose.part(s.mesh[i], pose, collector, s.anim, s.lightCoords, 16);
			pose.popPose();
		}
		pose.popPose();
		s.anim.overlay = OverlayTexture.NO_OVERLAY;
		s.anim.cracks = 0;
		for (int i = 0; i < s.seat.length; i++) {
			if (i == 0 && !s.inside) continue; // o da cabeça fica dentro dela
			pose.pushPose();
			pose.translate(s.seat[i].x, s.seat[i].y, s.seat[i].z);
			pose.mulPose(Axis.YP.rotationDegrees(180 - s.seatYaw[i]));
			pose.translate(0, -0.25f, 0);
			MechaPose.part(s.pod, pose, collector, s.anim, s.lightCoords, 1);
			pose.popPose();
		}
		Vec3 o = new Vec3(s.x, s.y, s.z);
		for (int i = 0; i < 4; i++) if (s.shield[i] > 0.02f) shield(s, i, pose, collector);
		for (List<Trail> trail : s.trail) {
			if (trail.size() < 2) continue;
			collector.submitCustomGeometry(pose, MechaPose.GLOW, (last, buffer) -> {
				for (int i = 1; i < trail.size(); i++) {
					Trail p = trail.get(i - 1), q = trail.get(i);
					if (q.age - p.age > 3) continue;
					int cp = fade(s.age - p.age), cq = fade(s.age - q.age);
					PlasmaRenderer.quad(buffer, last, p.a.subtract(o), p.b.subtract(o), q.b.subtract(o), q.a.subtract(o), cp, cp & 0xFFFFFF, cq & 0xFFFFFF, cq);
					PlasmaRenderer.quad(buffer, last, p.b.subtract(o), p.a.subtract(o), q.a.subtract(o), q.b.subtract(o), cp, cp & 0xFFFFFF, cq & 0xFFFFFF, cq);
				}
			});
		}
		super.submit(s, pose, collector, camera);
	}
}

package com.markin.mechatech.client.render;

import com.markin.mechatech.client.mixin.ItemStackRenderStateAccessor;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Faces de uma peça já mastigadas em arrays. Um mecha tem 2 a 3 mil faces: aqui as que estão de costas pra câmera
 * e as menores que um pixel são puladas antes de gastar CPU (a placa de vídeo ia jogar fora de qualquer jeito).
 */
final class PartMesh {
	/** Folga (blocos) no teste de costas: o balanço da câmera ao andar desloca o olho um pouco. */
	private static final float MARGIN = 0.15f;
	/** Com shaders a sombra é desenhada de outro ponto de vista: aí não dá pra pular faces pela câmera. */
	private static final boolean SHADERS = FabricLoader.getInstance().isModLoaded("iris");
	private static final Direction[] DIRS = Direction.values();

	/** De onde se está olhando. NONE = tela de menu, sem perspectiva: desenha tudo. */
	record View(boolean cull, float pixel) {
		static final View NONE = new View(false, 0);

		static View of(CameraRenderState camera) {
			if (!camera.initialized || SHADERS) return NONE;
			// tamanho de 3/4 de pixel a 1 bloco de distância (acompanha zoom e resolução)
			return new View(true, 1.5f / (Math.abs(camera.projectionMatrix.m11()) * Minecraft.getInstance().getWindow().getHeight()));
		}
	}

	final RenderType type;
	final Identifier atlas;
	private final int count;
	/** Por face: normal real + distância do plano, lado (atraso) e tamanho. Ordenado da maior pra menor. */
	private final float[] plane, size;
	private final byte[] dir, emission;
	private final int[] color;
	/** Por vértice: x y z u v + u v da textura de energia (projetada pela posição). */
	private final float[] vert;

	private PartMesh(RenderType type, List<BakedQuad> source, int[] tints) {
		List<BakedQuad> quads = new ArrayList<>(source);
		quads.sort((a, b) -> Float.compare(size(b), size(a)));
		this.type = type;
		this.atlas = quads.getFirst().materialInfo().sprite().atlasLocation();
		count = quads.size();
		plane = new float[count * 4];
		size = new float[count];
		dir = new byte[count];
		emission = new byte[count];
		color = new int[count];
		vert = new float[count * 28];
		for (int i = 0; i < count; i++) {
			BakedQuad q = quads.get(i);
			Vector3f n = normal(q).normalize();
			plane[i * 4] = n.x; plane[i * 4 + 1] = n.y; plane[i * 4 + 2] = n.z;
			plane[i * 4 + 3] = n.dot(q.position(0));
			size[i] = size(q);
			Direction d = q.direction();
			dir[i] = (byte) d.ordinal();
			emission[i] = (byte) q.materialInfo().lightEmission();
			int t = q.materialInfo().tintIndex();
			color[i] = t >= 0 && t < tints.length ? tints[t] : -1;
			for (int v = 0; v < 4; v++) {
				Vector3fc p = q.position(v);
				int o = i * 28 + v * 7;
				vert[o] = p.x(); vert[o + 1] = p.y(); vert[o + 2] = p.z();
				vert[o + 3] = UVPair.unpackU(q.packedUV(v)); vert[o + 4] = UVPair.unpackV(q.packedUV(v));
				// o modelo vai de -1 a 2 blocos: cabe inteiro em 0..1 da textura
				vert[o + 5] = (d.getAxis() == Direction.Axis.X ? p.z() : p.x()) / 3f + 1 / 3f;
				vert[o + 6] = (d.getAxis() == Direction.Axis.Y ? p.z() : p.y()) / 3f + 1 / 3f;
			}
		}
	}

	/** Uma malha por shader usado no item (as nossas peças usam um só). */
	static PartMesh[] of(ItemStackRenderState state) {
		ItemStackRenderStateAccessor acc = (ItemStackRenderStateAccessor) state;
		List<PartMesh> out = new ArrayList<>();
		for (int i = 0; i < acc.mechatech$count(); i++) {
			ItemStackRenderState.LayerRenderState layer = acc.mechatech$layers()[i];
			Map<RenderType, List<BakedQuad>> types = new LinkedHashMap<>();
			for (BakedQuad q : layer.prepareQuadList()) types.computeIfAbsent(q.materialInfo().itemRenderType(), k -> new ArrayList<>()).add(q);
			types.forEach((type, quads) -> out.add(new PartMesh(type, quads, layer.tintLayers().toIntArray())));
		}
		return out.toArray(PartMesh[]::new);
	}

	private static Vector3f normal(BakedQuad q) {
		Vector3f a = new Vector3f(q.position(2)).sub(q.position(0)), b = new Vector3f(q.position(3)).sub(q.position(1));
		return a.cross(b);
	}

	/** Raiz da área. */
	private static float size(BakedQuad q) {
		return (float) Math.sqrt(normal(q).length() / 2);
	}

	/** Peça normal, na cor dela. {@code alpha} é a máscara de cor (branco opaco = sem mudança). */
	void submit(PoseStack pose, SubmitNodeCollector c, RenderType type, int light, int overlay, int alpha, View view) {
		c.submitCustomGeometry(pose, type, (last, buffer) -> draw(last, buffer, light, overlay, alpha, 0, view));
	}

	/** Camada de energia por cima das faces, toda na mesma cor. */
	void energy(PoseStack pose, SubmitNodeCollector c, RenderType type, int argb, View view) {
		c.submitCustomGeometry(pose, type, (last, buffer) -> draw(last, buffer, LightCoordsUtil.FULL_BRIGHT, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, -1, argb, view));
	}

	private void draw(PoseStack.Pose last, VertexConsumer buffer, int light, int overlay, int mask, int energy, View view) {
		Matrix4f m = last.pose();
		float[] nx = new float[6], ny = new float[6], nz = new float[6];
		Vector3f n = new Vector3f();
		for (int i = 0; i < 6; i++) {
			last.transformNormal(DIRS[i].getUnitVec3f(), n);
			nx[i] = n.x; ny[i] = n.y; nz[i] = n.z;
		}
		// Câmera (a origem) no espaço da peça: dali o teste de cada face é uma conta só
		Vector3f cam = m.invertAffine(new Matrix4f()).getTranslation(new Vector3f());
		float scale = (float) Math.sqrt(m.m00() * m.m00() + m.m01() * m.m01() + m.m02() * m.m02());
		float margin = view.cull ? -MARGIN / scale : Float.NEGATIVE_INFINITY, min = cam.length() * view.pixel;
		float a = m.m00(), b = m.m10(), c = m.m20(), d = m.m30(), e = m.m01(), f = m.m11(), g = m.m21(), h = m.m31(), i0 = m.m02(), j = m.m12(), k = m.m22(), l = m.m32();
		int uv = energy != 0 ? 5 : 3;
		for (int i = 0; i < count; i++) {
			if (size[i] < min) break; // daqui pra frente são todas menores
			int p = i * 4;
			if (plane[p] * cam.x + plane[p + 1] * cam.y + plane[p + 2] * cam.z - plane[p + 3] < margin) continue;
			int s = dir[i], col = energy != 0 ? energy : color[i] & mask, lit = emission[i] == 0 ? light : LightCoordsUtil.lightCoordsWithEmission(light, emission[i]);
			for (int o = i * 28, end = o + 28; o < end; o += 7) {
				float x = vert[o], y = vert[o + 1], z = vert[o + 2];
				buffer.addVertex(a * x + b * y + c * z + d, e * x + f * y + g * z + h, i0 * x + j * y + k * z + l, col, vert[o + uv], vert[o + uv + 1], overlay, lit, nx[s], ny[s], nz[s]);
			}
		}
	}
}

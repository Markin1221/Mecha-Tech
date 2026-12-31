package com.markin.mechatech.colossal;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Esqueleto e curvas de animação de um colossal, lidos do JSON. Servidor (assento, hitbox, dano) e cliente (desenho, câmera)
 * fazem a mesma conta. Medidas em unidades do modelo ({@link #unit} blocos cada), frente = -Z, direita = +X.
 * shortcut: lido de dentro do mod, não do datapack; trocar por registro sincronizado quando houver mais de um colossal.
 */
public final class ColossalRig {
	public static final ColossalRig BALUARTE = load("baluarte");

	/** Formato do arquivo. */
	private static final class File {
		float unit, stride;
		Step[] steps;
		SeatDef[] seats;
		float[] fist, sole;
		String[] lower;
		BoneDef[] bones;
		Map<String, Float> health;
		HitDef[] hits;
		Map<String, AnimDef> anims;
	}
	/** Pé encostando no chão: lado (L ou R), fase do ciclo e quanto à frente. */
	public static final class Step { public String side; public float at, z; }
	private static final class SeatDef { String part, bone, skill; float[] eye; }
	private static final class BoneDef { String name, parent; float[] pivot; }
	private static final class HitDef { String part, bone; float[] size, center; }
	private static final class AnimDef { float length; boolean loop; Map<String, TrackDef> bones; }
	private static final class TrackDef { float[][] r, p; }

	/** Caixa de acerto presa a um osso; várias podem ser da mesma parte (a vida é da parte). */
	public record Hit(int part, int bone, Vector3f half, Vector3f center) { }

	/** Posto de um piloto: a parte que ele comanda, o osso que leva ele, onde fica o olho e a função do botão direito. */
	public record Seat(int part, int bone, Vector3f eye, String skill) { }

	private record Anim(float length, boolean loop, float[][][] rot, float[][][] pos) { }

	public final float unit, stride;
	public final Step[] steps;
	public final List<Seat> seats = new ArrayList<>();
	/** Centro do punho (a partir do osso da mão) e da sola (a partir do pé). */
	public final Vector3f fist, sole;
	/** Ossos da cintura pra baixo. */
	private final boolean[] lower;
	public final List<String> bones = new ArrayList<>(), parts = new ArrayList<>();
	public final List<Float> health = new ArrayList<>();
	public final List<Hit> hits = new ArrayList<>();
	private final int[] parent;
	private final Vector3f[] pivot;
	private final Map<String, Anim> anims = new HashMap<>();

	private ColossalRig(File f) {
		unit = f.unit;
		stride = f.stride;
		steps = f.steps;
		fist = new Vector3f(f.fist);
		sole = new Vector3f(f.sole);
		lower = new boolean[f.bones.length];
		parent = new int[f.bones.length];
		pivot = new Vector3f[f.bones.length];
		for (int i = 0; i < f.bones.length; i++) {
			parent[i] = bones.indexOf(f.bones[i].parent); // o pai sempre vem antes
			pivot[i] = new Vector3f(f.bones[i].pivot);
			bones.add(f.bones[i].name);
		}
		f.health.forEach((name, hp) -> {
			parts.add(name);
			health.add(hp);
		});
		for (String b : f.lower) lower[bones.indexOf(b)] = true;
		for (SeatDef s : f.seats) seats.add(new Seat(parts.indexOf(s.part), bones.indexOf(s.bone), new Vector3f(s.eye), s.skill));
		for (HitDef h : f.hits) hits.add(new Hit(parts.indexOf(h.part), bones.indexOf(h.bone), new Vector3f(h.size).mul(0.5f), new Vector3f(h.center)));
		f.anims.forEach((name, a) -> {
			float[][][] r = new float[parent.length][][], p = new float[parent.length][][];
			a.bones.forEach((bone, t) -> {
				r[bones.indexOf(bone)] = t.r;
				p[bones.indexOf(bone)] = t.p;
			});
			anims.put(name, new Anim(a.length, a.loop, r, p));
		});
	}

	private static ColossalRig load(String name) {
		try (InputStreamReader in = new InputStreamReader(ColossalRig.class.getResourceAsStream("/data/mechatech/colossal/" + name + ".json"), StandardCharsets.UTF_8)) {
			return new ColossalRig(new Gson().fromJson(in, File.class));
		} catch (IOException e) {
			throw new JsonParseException("colossal " + name, e);
		}
	}

	public int bone(String name) { return bones.indexOf(name); }
	public int part(String name) { return parts.indexOf(name); }
	public float length(String anim) { return anims.get(anim).length; }

	/** Ângulos (graus) e deslocamento de cada osso; dá pra misturar várias animações. */
	public final class Pose {
		private final float[] rot = new float[parent.length * 3], pos = new float[parent.length * 3];

		/** Leva a pose até a animação no segundo t: peso 0 = não muda, 1 = vira ela. */
		private final float[] scale = new float[parent.length];

		{ scope(1, 1, 1, 1); }

		/** Quanto as próximas misturas valem em cada região: um golpe não rouba o que os outros pilotos estão fazendo. */
		public Pose scope(float legs, float armR, float armL, float torso) {
			for (int i = 0; i < scale.length; i++) {
				String b = bones.get(i);
				scale[i] = lower[i] ? legs : !b.startsWith("arm") && !b.startsWith("hand") ? torso : b.endsWith("R") ? armR : armL;
			}
			return this;
		}

		public Pose blend(String anim, double t, float weight) {
			if (weight <= 0) return this;
			Anim a = anims.get(anim);
			float s = a.loop ? (float) (t - Math.floor(t / a.length) * a.length) : (float) Math.clamp(t, 0, a.length);
			for (int b = 0; b < parent.length; b++) {
				float w = Math.clamp(weight * scale[b], 0, 1);
				mix(rot, b, a.rot[b], s, w);
				mix(pos, b, a.pos[b], s, w);
			}
			return this;
		}

		public Pose turn(int bone, float x, float y, float z) {
			rot[bone * 3] += x;
			rot[bone * 3 + 1] += y;
			rot[bone * 3 + 2] += z;
			return this;
		}

		/** Matriz de cada osso no espaço do modelo. */
		public Matrix4f[] matrices() {
			Matrix4f[] m = new Matrix4f[parent.length];
			for (int i = 0; i < m.length; i++) {
				int p = parent[i], k = i * 3;
				m[i] = p < 0 ? new Matrix4f() : new Matrix4f(m[p]);
				Vector3f o = new Vector3f(pivot[i]);
				if (p >= 0) o.sub(pivot[p]);
				m[i].translate(o.x + pos[k], o.y + pos[k + 1], o.z + pos[k + 2])
					.rotateZYX((float) Math.toRadians(rot[k + 2]), (float) Math.toRadians(rot[k + 1]), (float) Math.toRadians(rot[k]));
			}
			return m;
		}
	}

	/** Quadros: {segundo, x, y, z}, em ordem. */
	private static void mix(float[] out, int bone, float[][] keys, float t, float w) {
		int i = 1;
		if (keys != null) while (i < keys.length - 1 && keys[i][0] < t) i++;
		for (int c = 0; c < 3; c++) {
			float v = 0;
			if (keys != null) {
				float[] a = keys[i - 1], b = keys[Math.min(i, keys.length - 1)];
				float f = b[0] > a[0] ? Math.clamp((t - a[0]) / (b[0] - a[0]), 0, 1) : 0;
				v = a[c + 1] + (b[c + 1] - a[c + 1]) * f;
			}
			out[bone * 3 + c] += (v - out[bone * 3 + c]) * w;
		}
	}
}

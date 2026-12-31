package com.markin.mechatech.client.fx;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Partícula de impacto sempre acesa. Cada estilo muda como ela se orienta e cresce. */
public class FxParticle extends SingleQuadParticle {
	/** SPARK cai girando; STREAK é um risco alinhado com o voo; BURST estoura de frente pra câmera; RING é uma onda num plano;
	 * SLASH é o arco do corte (5 quadros); GROUND racha o chão; SCORCH é o queimado que fica um tempo; CHARGE corre reto e MOTE sobe devagar. */
	public enum Style { SPARK, STREAK, BURST, RING, SLASH, GROUND, SCORCH, CHARGE, MOTE }

	private final Style style;
	private final float size;
	private final Quaternionf plane = new Quaternionf();
	private SpriteSet frames;

	FxParticle(ClientLevel level, Vec3 pos, Vec3 motion, TextureAtlasSprite sprite, Style style, float size, int life, int rgb) {
		super(level, pos.x, pos.y, pos.z, sprite);
		this.style = style;
		this.size = size;
		this.lifetime = life;
		this.hasPhysics = false;
		this.friction = style == Style.STREAK ? 0.72f : 0.86f;
		if (style == Style.CHARGE || style == Style.MOTE) this.friction = 0.98f;
		this.gravity = style == Style.SPARK ? 0.55f : 0;
		setColor((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f);
		if (style == Style.RING || style == Style.GROUND || style == Style.SCORCH) plane.rotationTo(new Vector3f(0, 0, 1), motion.toVector3f().normalize()); // motion = normal do plano
		else setParticleSpeed(motion.x, motion.y, motion.z);
		oRoll = roll = style != Style.SPARK && style != Style.BURST && style != Style.MOTE ? 0 : random.nextFloat() * Mth.TWO_PI;
	}

	/** Arco do corte: forward = meio do golpe, normal = inclinação do plano. */
	static FxParticle slash(ClientLevel level, Vec3 pos, Vec3 forward, Vec3 normal, SpriteSet frames, float size, int life, int rgb) {
		FxParticle p = new FxParticle(level, pos, Vec3.ZERO, frames.get(0, life), Style.SLASH, size, life, rgb);
		p.frames = frames;
		Vector3f z = normal.toVector3f().normalize(), x = forward.toVector3f().cross(z).normalize();
		p.plane.setFromNormalized(new Matrix3f(x, new Vector3f(z).cross(x), z));
		return p;
	}

	@Override
	public void tick() {
		super.tick();
		oRoll = roll;
		if (style == Style.SPARK) roll += 0.35f;
		if (frames != null && !removed) setSpriteFromAge(frames);
	}

	@Override
	public float getQuadSize(float pt) {
		float t = Math.min(1, (age + pt) / lifetime);
		return size * switch (style) {
			case SPARK, MOTE -> 1 - t * t;
			case CHARGE -> 1 - t * 0.6f;
			case SLASH -> 0.85f + 0.15f * t;
			case GROUND, SCORCH -> Math.min(1, 0.4f + t * 12);
			case STREAK -> 1 - t * 0.5f;
			case BURST -> 0.55f + 0.45f * Mth.sqrt(t);
			case RING -> 0.15f + 0.85f * (1 - (1 - t) * (1 - t) * (1 - t));
		};
	}

	@Override
	public void extract(QuadParticleRenderState state, Camera camera, float pt) {
		float t = Math.min(1, (age + pt) / lifetime);
		setAlpha(style == Style.SPARK || style == Style.MOTE ? 1 : style == Style.SLASH ? 0.85f * (1 - t * t * t) : style == Style.SCORCH ? Math.min(1, (1 - t) * 2.5f) : 1 - t * t);
		if (style == Style.STREAK) {
			Vector3f v = new Vector3f((float) xd, (float) yd, (float) zd);
			if (v.lengthSquared() < 1e-6f) return;
			v.normalize();
			Vector3f y = camera.position().subtract(x, y(), z).toVector3f().cross(v);
			if (y.lengthSquared() < 1e-6f) return; // vindo reto pra câmera: não tem comprimento pra ver
			y.normalize();
			extractRotatedQuad(state, camera, new Quaternionf().setFromNormalized(new Matrix3f(v, y, new Vector3f(v).cross(y))), pt);
		} else if (style == Style.RING || style == Style.SLASH || style == Style.GROUND || style == Style.SCORCH) {
			extractRotatedQuad(state, camera, plane, pt);
			extractRotatedQuad(state, camera, new Quaternionf(plane).rotateY(Mth.PI), pt); // verso
		} else {
			super.extract(state, camera, pt);
		}
	}

	private double y() { return y; }

	@Override
	protected int getLightCoords(float pt) { return 0xF000F0; }

	@Override
	protected Layer getLayer() { return Layer.TRANSLUCENT; }
}

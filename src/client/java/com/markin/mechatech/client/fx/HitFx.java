package com.markin.mechatech.client.fx;

import java.util.EnumMap;
import java.util.Map;

import com.markin.mechatech.ModParticles;
import com.markin.mechatech.ModSounds;
import com.markin.mechatech.client.fx.FxParticle.Style;
import com.markin.mechatech.entity.HostileMecha;
import com.markin.mechatech.network.HitFxPayload;
import com.mojang.brigadier.arguments.IntegerArgumentType;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** Lado do cliente do impacto: flash, hit stop, partículas, tremor e som. Não mexe em nada do servidor. */
public final class HitFx {
	private static final Map<Style, SpriteSet> SPRITES = new EnumMap<>(Style.class);
	/** Teto de partículas por tick: vários golpes juntos não derrubam o FPS. */
	private static final int MAX_PER_TICK = 150;
	private static int budget;
	private static float trauma, traumaO;

	private HitFx() { }

	public static void register() {
		particle(ModParticles.HIT_BURST, Style.BURST, 0.8f, 5);
		particle(ModParticles.HIT_STREAK, Style.STREAK, 0.7f, 6);
		particle(ModParticles.HIT_SPARK, Style.SPARK, 0.14f, 14);
		particle(ModParticles.HIT_RING, Style.RING, 2f, 9);
		particle(ModParticles.SLASH, Style.SLASH, 2f, 6);
		particle(ModParticles.GROUND_CRACK, Style.GROUND, 2f, 60);
		particle(ModParticles.SCORCH, Style.SCORCH, 1.5f, 120);
		MobFx.register();
		PlasmaFx.register();
		ColossalFx.register();
		ClientPlayNetworking.registerGlobalReceiver(HitFxPayload.TYPE, (msg, ctx) -> play(msg));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			budget = MAX_PER_TICK * FxConfig.INSTANCE.particles / 100;
			traumaO = trauma;
			trauma = Math.max(0, trauma * 0.8f - 0.02f);
		});
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) -> dispatcher.register(ClientCommands.literal("mechafx")
			.then(option("shake", v -> FxConfig.INSTANCE.shake = v))
			.then(option("flash", v -> FxConfig.INSTANCE.flash = v))
			.then(option("particles", v -> FxConfig.INSTANCE.particles = v))
			.then(option("camera", v -> FxConfig.INSTANCE.camera = v))
			.then(option("horizon", v -> FxConfig.INSTANCE.horizon = v > 0))));
	}

	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<FabricClientCommandSource> option(String name, java.util.function.IntConsumer set) {
		return ClientCommands.literal(name).then(ClientCommands.argument("percent", IntegerArgumentType.integer(0, 200)).executes(c -> {
			int v = IntegerArgumentType.getInteger(c, "percent");
			set.accept(v);
			FxConfig.INSTANCE.save();
			c.getSource().sendFeedback(Component.translatable("command.mechatech.fx", name, v));
			return v;
		}));
	}

	private static void particle(SimpleParticleType type, Style style, float size, int life) {
		ParticleProviderRegistry.getInstance().register(type, sprites -> {
			SPRITES.put(style, sprites);
			return (o, level, x, y, z, vx, vy, vz, random) -> new FxParticle(level, new Vec3(x, y, z),
				(style == Style.RING || style == Style.GROUND || style == Style.SCORCH) && vx == 0 && vy == 0 && vz == 0 ? new Vec3(0, 1, 0) : new Vec3(vx, vy, vz), sprites.get(random), style, size, life, 0xFFFFFF);
		});
	}

	// ===== Golpe =====
	private static void play(HitFxPayload msg) {
		Minecraft mc = Minecraft.getInstance();
		ClientLevel level = mc.level;
		if (level == null || mc.player == null) return;
		RandomSource r = level.getRandom();
		int combo = Math.min(msg.combo(), 10);
		// Cresce 9% por golpe do combo; crítico é bem maior
		float power = (1 + (combo - 1) * 0.09f) * (msg.crit() ? 1.6f : 1);
		int color = 0xFFB040;
		float body = 1;
		if (level.getEntity(msg.target()) instanceof HostileMecha m) {
			m.anim().hit(m, msg.dir(), msg.crit());
			color = MobFx.color(m);
			body = Mth.clamp(m.getBbWidth() * 0.55f, 0.7f, 2f);
			if (msg.crit()) ring(level, m.position().add(0, 0.08, 0), new Vec3(0, 1, 0), 2.2f * body * power, 11, color);
		}
		double dist = mc.gameRenderer.getMainCamera().position().distanceTo(msg.point());
		if (dist < 64) particles(level, r, msg, power, body, color, combo);

		float shake = (msg.crit() ? 0.95f : 0.42f) + combo * 0.025f;
		if (msg.attacker() == mc.player.getId()) shake(shake);
		else if (dist < 10) shake(shake * 0.4f * (1 - (float) dist / 10));

		// Camadas: corte agudo + impacto grave (+ estouro no crítico); o combo sobe o tom do corte
		Vec3 p = msg.point();
		level.playLocalSound(p.x, p.y, p.z, ModSounds.HIT_SLASH, SoundSource.PLAYERS, 0.8f, 0.9f + r.nextFloat() * 0.2f + combo * 0.035f, false);
		level.playLocalSound(p.x, p.y, p.z, ModSounds.HIT_IMPACT, SoundSource.PLAYERS, msg.crit() ? 1.3f : 0.9f, (msg.crit() ? 0.7f : 0.9f) + r.nextFloat() * 0.18f, false);
		if (msg.crit()) level.playLocalSound(p.x, p.y, p.z, ModSounds.HIT_CRIT, SoundSource.PLAYERS, 1.1f, 0.9f + r.nextFloat() * 0.2f, false);
	}

	private static void particles(ClientLevel level, RandomSource r, HitFxPayload msg, float power, float body, int color, int combo) {
		Vec3 dir = msg.dir(), at = msg.point().subtract(dir.scale(0.15));
		int hot = ARGB.srgbLerp(0.6f, 0xFF000000 | color, 0xFFFFFFFF);
		// Estrela: colorida atrás, branca menor na frente
		add(level, at, Vec3.ZERO, Style.BURST, 0.75f * body * power, msg.crit() ? 6 : 4, color);
		add(level, at.subtract(dir.scale(0.12)), Vec3.ZERO, Style.BURST, 0.42f * body * power, msg.crit() ? 5 : 3, 0xFFFFFF);
		// Linhas de impacto: a maioria segue o golpe, o resto abre em volta
		int lines = scaled(r, (msg.crit() ? 12 : 5) + combo);
		for (int i = 0; i < lines; i++) {
			Vec3 side = new Vec3(r.nextGaussian(), r.nextGaussian(), r.nextGaussian()).normalize();
			Vec3 v = (i % 5 < 3 ? dir.add(side.scale(0.55)) : side.subtract(dir.scale(side.dot(dir))).add(dir.scale(0.15))).normalize();
			add(level, at.add(v.scale(0.25 * body)), v.scale((0.45 + r.nextFloat() * 0.45) * Math.sqrt(power * body)), Style.STREAK,
				(0.45f + r.nextFloat() * 0.45f) * body * Mth.sqrt(power), 4 + r.nextInt(4), i % 3 == 0 ? 0xFFFFFF : i % 3 == 1 ? color : hot);
		}
		int sparks = scaled(r, (msg.crit() ? 16 : 6) + combo * 2);
		for (int i = 0; i < sparks; i++) {
			Vec3 v = dir.scale(0.22).add(r.nextGaussian() * 0.13, 0.1 + r.nextFloat() * 0.2, r.nextGaussian() * 0.13);
			add(level, at, v, Style.SPARK, (0.07f + r.nextFloat() * 0.08f) * Mth.sqrt(body), 9 + r.nextInt(10), i % 2 == 0 ? hot : color);
		}
		if (msg.crit()) {
			ring(level, at, dir, 1.7f * body * power, 8, 0xFFFFFF);
			ring(level, at.add(dir.scale(0.3)), dir, 1.1f * body * power, 10, color);
		}
	}

	static int scaled(RandomSource r, int n) {
		float f = n * FxConfig.INSTANCE.particles / 100f;
		return (int) f + (r.nextFloat() < f - (int) f ? 1 : 0);
	}

	private static void ring(ClientLevel level, Vec3 at, Vec3 normal, float size, int life, int color) {
		add(level, at, normal, Style.RING, size, life, color);
	}

	static void add(ClientLevel level, Vec3 at, Vec3 motion, Style style, float size, int life, int color) {
		SpriteSet s = SPRITES.get(style == Style.CHARGE || style == Style.MOTE ? Style.SPARK : style);
		if (s == null || budget-- <= 0) return;
		Minecraft.getInstance().particleEngine.add(new FxParticle(level, at, motion, s.get(level.getRandom()), style, size, life, color));
	}

	static void slash(ClientLevel level, Vec3 at, Vec3 forward, Vec3 normal, float size, int life, int color) {
		SpriteSet s = SPRITES.get(Style.SLASH);
		if (s == null || budget-- <= 0) return;
		Minecraft.getInstance().particleEngine.add(FxParticle.slash(level, at, forward, normal, s, size, life, color));
	}

	// ===== Tremor de câmera =====
	/** Solavanco pequeno na mão (desmonte). */
	public static void jolt(float amount) { shake(amount); }

	static void shake(float amount) {
		trauma = Math.min(1.2f, Math.max(trauma, amount));
	}

	/** Desvio da câmera em graus (eixo 0 = pra cima/baixo, 1 = pros lados). */
	public static float cameraOffset(int axis, float pt) {
		float t = Mth.lerp(pt, traumaO, trauma);
		if (t <= 0 || Minecraft.getInstance().level == null) return 0;
		float time = Minecraft.getInstance().level.getGameTime() % 1000 + pt;
		return t * t * 3.2f * FxConfig.INSTANCE.shake / 100f * Mth.sin(time * (axis == 0 ? 2.7f : 2.1f) + axis * 1.7f);
	}
}

package com.markin.mechatech.entity;

import com.markin.mechatech.items.ModItems;
import com.markin.mechatech.network.DismantlePayload;
import java.util.List;

import com.markin.mechatech.exo.ExoArmorHandler;
import com.markin.mechatech.exo.ExoModule;
import com.markin.mechatech.mecha.MechaPartData;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.minecraft.world.level.gamerules.GameRules;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import com.markin.mechatech.MechaTech;
import com.markin.mechatech.ModSounds;
import com.markin.mechatech.mecha.MechaData;
import com.markin.mechatech.mecha.MechaLayout;
import com.markin.mechatech.network.MechaActionPayload;
import com.markin.mechatech.network.MobFxPayload;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Habilidades das peças do mecha.
 * Passivas: alcance, força, broca (minera 3x3), serra (derruba a árvore), cabeça (visão noturna / térmica / radar).
 * Ativas (botão direito): canhão, garra, escudo, punho (impacto no chão).
 */
public final class MechaAbilities {
	private static final Identifier REACH = MechaTech.id("mecha_reach"), REACH_B = MechaTech.id("mecha_reach_block"),
		DAMAGE = MechaTech.id("mecha_damage"), KNOCK = MechaTech.id("mecha_knockback"), MINE = MechaTech.id("mecha_mining");
	/** Mechas podem destruir o mundo (tiros, fogo, pisada)? Minerar e serrar não contam: é o jogador quebrando bloco. */
	private static final GameRule<Boolean> GRIEFING = GameRuleBuilder.forBoolean(true).category(GameRuleCategory.MISC).buildAndRegister(MechaTech.id("mecha_griefing"));
	private static boolean breaking;

	static boolean griefs(ServerLevel level) {
		return level.getGameRules().get(GRIEFING) && level.getGameRules().get(GameRules.MOB_GRIEFING);
	}

	private MechaAbilities() { }

	public static void register() {
		PayloadTypeRegistry.serverboundPlay().register(MechaActionPayload.TYPE, MechaActionPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(MechaActionPayload.TYPE, (payload, ctx) ->
			ctx.server().execute(() -> {
				int a = payload.action();
				if (a == MechaActionPayload.DOUBLE_JUMP) ExoArmorHandler.boost(ctx.player(), ExoModule.DOUBLE_JUMP, 40);
				else if (a == MechaActionPayload.JET) ExoArmorHandler.boost(ctx.player(), ExoModule.MINI_JET, 15);
				else if (a == MechaActionPayload.OVERDRIVE && ctx.player().getVehicle() instanceof MechaEntity m) m.startOverdrive(ctx.player());
				else if ((a == MechaActionPayload.RELEASE || a == MechaActionPayload.RELEASE + 1) && ctx.player().getVehicle() instanceof MechaEntity m) m.releasePlasma(a - MechaActionPayload.RELEASE);
				else if ((a == 0 || a == 1) && ctx.player().getVehicle() instanceof MechaEntity m) useActive(ctx.player(), m, a);
			}));
		PayloadTypeRegistry.serverboundPlay().register(DismantlePayload.TYPE, DismantlePayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(DismantlePayload.TYPE, (msg, ctx) -> ctx.server().execute(() -> {
			ServerPlayer p = ctx.player();
			if (p.isAlive() && !p.isSpectator() && p.isHolding(ModItems.DISMANTLE_KEY) && p.level().getEntity(msg.wreck()) instanceof MechaWreck w && w.distanceTo(p) < 9 + w.data().scale() / 50f)
				w.work(p, msg.part(), msg.action(), msg.value());
		}));
		// Quem está dentro do mecha não se machuca: o dano vai pro mecha
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, source, amount) -> {
			if (!(e.getVehicle() instanceof MechaEntity m) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
			if (!source.is(DamageTypeTags.IS_FIRE) && !source.is(DamageTypes.IN_WALL)) m.hurtServer((ServerLevel) m.level(), source, amount);
			return false;
		});
		// Bater enche a barra do Overdrive (apanhar também: ver MechaEntity.hurtServer)
		ServerLivingEntityEvents.AFTER_DAMAGE.register((e, source, base, taken, blocked) -> {
			if (e instanceof Enemy && source.getEntity() instanceof Player p && p.getVehicle() instanceof MechaEntity m) m.addCharge(taken * 3);
		});
		PlayerBlockBreakEvents.BEFORE.register(MechaAbilities::beforeBreak);
	}

	// ===== Passivas no piloto =====
	public static void applyPilot(ServerPlayer p, MechaEntity m) {
		MechaData d = m.data();
		double reach = d.height() * 0.8;
		boolean fist = d.has("fist_arm");
		boolean drill = d.has("drill_arm"), saw = d.has("saw_arm");
		mod(p, Attributes.ENTITY_INTERACTION_RANGE, REACH, reach, AttributeModifier.Operation.ADD_VALUE);
		mod(p, Attributes.BLOCK_INTERACTION_RANGE, REACH_B, reach, AttributeModifier.Operation.ADD_VALUE);
		mod(p, Attributes.ATTACK_DAMAGE, DAMAGE, (d.power() * 0.5 + (fist ? 4 : 0) + (d.has("blade_arm") ? 3 : 0)) * (m.overdrive() ? 1.6 : 1), AttributeModifier.Operation.ADD_VALUE);
		mod(p, Attributes.ATTACK_KNOCKBACK, KNOCK, fist ? 1.5 : 0.5, AttributeModifier.Operation.ADD_VALUE);
		mod(p, Attributes.BLOCK_BREAK_SPEED, MINE, drill ? 14 : saw ? 9 : 1.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
	}

	public static void clearPilot(ServerPlayer p) {
		for (var e : new Object[][]{{Attributes.ENTITY_INTERACTION_RANGE, REACH}, {Attributes.BLOCK_INTERACTION_RANGE, REACH_B},
			{Attributes.ATTACK_DAMAGE, DAMAGE}, {Attributes.ATTACK_KNOCKBACK, KNOCK}, {Attributes.BLOCK_BREAK_SPEED, MINE}}) {
			@SuppressWarnings("unchecked") AttributeInstance inst = p.getAttribute((Holder<Attribute>) e[0]);
			if (inst != null) inst.removeModifier((Identifier) e[1]);
		}
	}

	private static void mod(ServerPlayer p, Holder<Attribute> attr, Identifier id, double v, AttributeModifier.Operation op) {
		AttributeInstance inst = p.getAttribute(attr);
		if (inst != null) inst.addOrUpdateTransientModifier(new AttributeModifier(id, v, op));
	}

	// ===== Cabeça (a cada 1 s) =====
	public static void headScan(ServerPlayer p, MechaEntity m, ServerLevel level) {
		MechaData d = m.data();
		if (d.has("sensor_head") || d.has("beast_head") || d.has("reaper_head") || d.has("colossus_head")) {
			p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, true, false, false));
		}
		if (d.has("thermal_head") || d.has("radar_head") || d.has("colossus_head")) {
			boolean radar = !d.has("thermal_head"); // radar e cabeça do Colosso: longe, só inimigos
			double r = radar ? 48 : 24;
			if (!m.useEnergy(radar ? 30 : 20)) return;
			for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, m.getBoundingBox().inflate(r),
				e -> e != m && e != p && (!radar || e instanceof Enemy))) {
				e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, true, false, false));
			}
		}
	}

	// ===== Ativas (1ª: botão direito, 2ª: tecla R) =====
	private static final List<String> ACTIVE = List.of("cannon_arm", "claw_arm", "shield_arm", "fist_arm", "railgun_arm", "plasma_arm", "builder_arm", "blade_arm", "missile_arm");

	/** Habilidade do slot 0 ou 1 ("" = nenhuma). Dois braços ativos = duas habilidades. */
	public static String active(MechaData d, int slot) {
		for (MechaPartData p : List.of(d.armLeft(), d.armRight())) {
			if (ACTIVE.contains(p.variant()) && !p.broken() && slot-- == 0) return p.variant();
		}
		return "";
	}

	private static void useActive(ServerPlayer p, MechaEntity m, int slot) {
		if (m.cooldown(slot) > 0) return;
		ServerLevel level = (ServerLevel) m.level();
		MechaData d = m.data();
		MechaLayout l = m.layout();
		float s = d.scale() / 100f, boost = m.overdrive() ? 1.6f : 1f;
		Vec3 look = p.getLookAngle();
		switch (active(d, slot)) {
			case "cannon_arm" -> {
				if (!m.useEnergy(600)) return;
				Vec3 from = muzzle(level, m, side(d, slot), look), shot = aim(p, m).subtract(from).normalize();
				int blast = s >= 1.1f ? 2 : 1;
				LargeFireball fb = new LargeFireball(level, p, shot.scale(1.6), blast) {
					@Override
					protected void onHit(HitResult hit) {
						if (griefs(level)) {
							super.onHit(hit);
							return;
						}
						if (hit instanceof EntityHitResult e) onHitEntity(e);
						level.explode(this, getX(), getY(), getZ(), blast, false, Level.ExplosionInteraction.NONE);
						discard();
					}
				};
				fb.setPos(from);
				level.addFreshEntity(fb);
				level.playSound(null, m.blockPosition(), ModSounds.CANNON, SoundSource.PLAYERS, 2f, 1f);
				m.setCooldown(slot, 30);
			}
			case "claw_arm" -> {
				if (!m.useEnergy(120)) return;
				Vec3 c = m.position().add(0, l.torsoBottom, 0);
				for (var e : level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, m.getBoundingBox().inflate(14),
					e -> e instanceof ItemEntity || e instanceof ExperienceOrb)) {
					e.setDeltaMovement(c.subtract(e.position()).normalize().scale(0.9));
				}
				for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, m.getBoundingBox().inflate(8), e -> e != m && e != p)) {
					e.setDeltaMovement(c.subtract(e.position()).normalize().scale(0.8).add(0, 0.25, 0));
					e.hurtMarked = true;
				}
				level.playSound(null, m.blockPosition(), ModSounds.CLAW, SoundSource.PLAYERS, 1.2f, 1f);
				MobFxPayload.send(m, MobFxPayload.ANIM, 2, MechaRig.GRAB, MobFxPayload.side(side(d, slot)));
				m.setCooldown(slot, 25);
			}
			case "shield_arm" -> {
				if (!m.useEnergy(300)) return;
				m.setShield(80);
				level.playSound(null, m.blockPosition(), ModSounds.SHIELD, SoundSource.PLAYERS, 1f, 1f);
				m.setCooldown(slot, 160);
			}
			case "fist_arm" -> {
				if (!m.useEnergy(350)) return;
				double r = 3.5 * s;
				for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, m.getBoundingBox().inflate(r, 1, r), e -> e != m && e != p)) {
					e.hurtServer(level, level.damageSources().playerAttack(p), 6 + d.power() * 0.6f);
					Vec3 push = e.position().subtract(m.position()).normalize().scale(1.4);
					e.setDeltaMovement(push.x, 0.6, push.z);
					e.hurtMarked = true;
				}
				level.sendParticles(ParticleTypes.EXPLOSION, m.getX(), m.getY() + 0.2, m.getZ(), 6, r * 0.5, 0.1, r * 0.5, 0);
				level.playSound(null, m.blockPosition(), SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.PLAYERS, 1.2f, 0.8f);
				m.setCooldown(slot, 50);
			}
			case "railgun_arm" -> {
				if (!m.useEnergy(2500)) return;
				Vec3 from = muzzle(level, m, side(d, slot), look);
				rail(level, p, from, aim(p, m).subtract(from).normalize(), (26 + d.power()) * boost);
				m.setCooldown(slot, 60);
			}
			case "plasma_arm" -> {
				// Só começa a carregar; o tiro sai quando soltar o botão
				if (m.energy() >= 450 || m.overdrive() || p.isCreative()) m.startPlasma(slot);
				return;
			}
			case "blade_arm" -> {
				if (!m.useEnergy(300)) return;
				Overdrive.push(m, new Vec3(look.x * 2.6, 0.25, look.z * 2.6));
				MobFxPayload.send(m, MobFxPayload.DASH, 6, 0, look);
				Overdrive.slash(level, p, m, look, 6.5 + 3 * s, (8 + d.power() * 0.7f) * boost);
				m.setCooldown(slot, 24);
			}
			case "missile_arm" -> {
				if (!m.useEnergy(900)) return;
				missiles(level, p, m, look, 6, (5 + d.power() * 0.15f) * boost, targets(level, p, 48, 0.55));
				m.setCooldown(slot, 90);
			}
			case "builder_arm" -> {
				if (!build(level, p, m)) return;
				m.setCooldown(slot, 10);
			}
			default -> { return; }
		}
		String arm = active(d, slot);
		if (!arm.equals("claw_arm")) MobFxPayload.send(m, MobFxPayload.ANIM, 2, MechaRig.gun(arm) ? MechaRig.SHOT : MechaRig.SKILL, MobFxPayload.side(side(d, slot)));
		m.playAction();
	}

	/** Dano que ignora o intervalo de invencibilidade (golpes em sequência contam todos). */
	static void hit(ServerLevel level, LivingEntity by, LivingEntity e, float damage) {
		e.invulnerableTime = 0;
		e.hurtServer(level, by instanceof Player pl ? level.damageSources().playerAttack(pl) : level.damageSources().mobAttack(by), damage);
	}

	/** Inimigos na mira, do mais perto pro mais longe. cone = cosseno mínimo com o olhar (-1 = em volta). */
	static List<LivingEntity> targets(ServerLevel level, LivingEntity p, double range, double cone) {
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		List<LivingEntity> t = new java.util.ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range), e -> e instanceof Enemy && e.isAlive()
			&& e.distanceTo(p) <= range && e.getBoundingBox().getCenter().subtract(eye).normalize().dot(look) >= cone && p.hasLineOfSight(e)));
		t.sort(java.util.Comparator.comparingDouble(p::distanceToSqr));
		return t;
	}

	/** Salva de mísseis abrindo em leque pra cima; cada um persegue um alvo da lista. */
	static void missiles(ServerLevel level, LivingEntity shooter, LivingEntity body, Vec3 dir, int count, float damage, List<? extends LivingEntity> targets) {
		MechaData d0 = body instanceof MechaLike k ? k.data() : MechaData.EMPTY;
		boolean left = d0.armLeft().variant().equals("missile_arm"), right = d0.armRight().variant().equals("missile_arm");
		Vec3 top = body.position().add(0, body.getBbHeight() * 0.85, 0);
		for (int i = 0; i < count; i++) {
			Vec3 d = dir.add((level.getRandom().nextDouble() - 0.5) * 1.1, 0.45 + level.getRandom().nextDouble() * 0.6, (level.getRandom().nextDouble() - 0.5) * 1.1);
			MissileEntity.launch(level, shooter, targets.isEmpty() ? null : targets.get(i % targets.size()), left || right ? MechaRig.muzzle(body, ((MechaLike) body).layout(), left && (!right || i % 2 == 0) ? 0 : 1, dir) : top.add(d.normalize().scale(body.getBbWidth() * 0.5)), d, damage); // com casulo, saem dele
		}
	}

	/** Canhão eletromagnético: raio instantâneo que atravessa tudo até bater num bloco. */
	public static void rail(ServerLevel level, LivingEntity shooter, Vec3 from, Vec3 dir, float damage) {
		rail(level, shooter, from, dir, damage, ModSounds.RAILGUN);
	}

	static void rail(ServerLevel level, LivingEntity shooter, Vec3 from, Vec3 dir, float damage, SoundEvent sound) {
		Vec3 end = level.clip(new ClipContext(from, from.add(dir.scale(64)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter)).getLocation();
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, end).inflate(1.5),
			e -> e != shooter && e != shooter.getVehicle() && e.getVehicle() != shooter && e.getBoundingBox().inflate(0.4).clip(from, end).isPresent())) {
			e.hurtServer(level, shooter instanceof Player pl ? level.damageSources().playerAttack(pl) : level.damageSources().mobAttack(shooter), damage);
		}
		for (double t = 1; t < from.distanceTo(end); t += 0.6) {
			Vec3 q = from.add(dir.scale(t));
			level.sendParticles(ParticleTypes.END_ROD, true, true, q.x, q.y, q.z, 1, 0, 0, 0, 0);
		}
		level.sendParticles(ParticleTypes.EXPLOSION, end.x, end.y, end.z, 2, 0.2, 0.2, 0.2, 0);
		level.playSound(null, BlockPos.containing(from), sound, shooter.getSoundSource(), 2f, 1f);
	}

	/** Braço da habilidade do slot: 0 esquerdo, 1 direito. */
	static int side(MechaData d, int slot) {
		return ACTIVE.contains(d.armLeft().variant()) && !d.armLeft().broken() && slot == 0 ? 0 : 1;
	}

	/** Piloto soltou o botão. Tiro normal: 450 EM. Carregado: até 1500 EM e recarga mais longa. */
	static void firePlasma(ServerLevel level, ServerPlayer p, MechaEntity m, int slot, float charge) {
		if (charge > 0 && !m.overdrive() && !p.isCreative()) charge = Math.min(charge, (m.energy() - 450) / 1050f);
		if (charge < 0.4f) charge = 0; // sem energia pro carregado sai o normal
		if (!m.useEnergy(450 + Math.round(1050 * charge))) {
			MobFxPayload.send(m, MobFxPayload.ANIM, 1, MechaRig.NONE, Vec3.ZERO);
			return;
		}
		plasma(level, p, m, side(m.data(), slot), aim(p, m), charge);
		m.setCooldown(slot, 18 + Math.round(22 * charge));
		m.playAction();
	}

	/** Ponto onde a mira do piloto bate. */
	private static Vec3 aim(ServerPlayer p, MechaEntity m) {
		Vec3 eye = p.getEyePosition(), far = eye.add(p.getLookAngle().scale(64));
		HitResult hit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(p, eye, far, new AABB(eye, far).inflate(1), e -> e != m && e.isPickable() && !e.isSpectator(), 64 * 64);
		BlockHitResult wall = p.level().clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		if (hit == null || wall.getLocation().distanceToSqr(eye) < hit.getLocation().distanceToSqr(eye)) hit = wall;
		return hit.getLocation();
	}

	/** Ponta do cano; encostado na parede, recua pra o tiro não nascer do outro lado. */
	static <T extends LivingEntity & MechaLike> Vec3 muzzle(ServerLevel level, T body, int side, Vec3 look) {
		Vec3 from = MechaRig.muzzle(body, body.layout(), side, look);
		return level.clip(new ClipContext(new Vec3(body.getX(), from.y, body.getZ()), from, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, body)).getLocation();
	}

	/**
	 * Tiro de plasma saindo da ponta do cano. charge 0 = 3 bolas em leque (dano 5 cada, igual sempre foi);
	 * 0,4 a 1 = uma bola grande: dano 9,6 a 24, explosão de 1,6 a 4 blocos com até metade do dano.
	 */
	static <T extends LivingEntity & MechaLike> void plasma(ServerLevel level, LivingEntity shooter, T body, int side, Vec3 target, float charge) {
		Vec3 look = target.subtract(shooter.getEyePosition()).normalize(), from = muzzle(level, body, side, look);
		Vec3 dir = target.distanceTo(from) < 1.5 ? look : target.subtract(from).normalize();
		int color = body instanceof HostileMecha h && h.overdrive() ? h.kind().rage : body.data().extra().light();
		if (color < 0) color = 0x6FF0E0;
		float size = 0.13f + 0.09f * body.data().scale() / 100f;
		double speed = shooter instanceof Player ? 1.4 : 0.85;
		if (charge > 0) PlasmaEntity.launch(level, shooter, from, dir.scale(speed * 1.25), color, size * (1.4f + 1.3f * charge), 24 * charge, 4 * charge);
		else for (int i = -1; i <= 1; i++) PlasmaEntity.launch(level, shooter, from, dir.yRot(i * 0.12f).scale(speed), color, size, 5, 0);
		MobFxPayload.send(body, MobFxPayload.PLASMA, side, charge, dir);
	}

	public static void fireball(ServerLevel level, LivingEntity shooter, Vec3 from, Vec3 dir) {
		SmallFireball f = new SmallFireball(level, shooter, dir) {
			@Override
			protected void onHitBlock(BlockHitResult hit) {
				if (griefs(level)) super.onHitBlock(hit); // é aqui que o jogo põe fogo no bloco
			}
		};
		f.setPos(from);
		level.addFreshEntity(f);
	}

	/** Construtor: põe uma parede/piso 3x3 com o bloco da mão. */
	private static boolean build(ServerLevel level, ServerPlayer p, MechaEntity m) {
		ItemStack held = p.getMainHandItem();
		if (!(held.getItem() instanceof BlockItem item) || !(p.pick(p.blockInteractionRange(), 1f, false) instanceof BlockHitResult hit)
			|| hit.getType() != HitResult.Type.BLOCK) {
			p.sendOverlayMessage(Component.translatable("message.mechatech.builder_hint"));
			return false;
		}
		BlockPos c = hit.getBlockPos().relative(hit.getDirection());
		BlockState state = item.getBlock().defaultBlockState();
		boolean any = false;
		for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) {
			BlockPos q = switch (hit.getDirection().getAxis()) {
				case X -> c.offset(0, a, b);
				case Y -> c.offset(a, 0, b);
				default -> c.offset(a, b, 0);
			};
			if (held.isEmpty() || !level.getBlockState(q).canBeReplaced() || !state.canSurvive(level, q) || !p.mayInteract(level, q)
				|| !level.isUnobstructed(state, q, CollisionContext.empty()) || !m.useEnergy(20)) continue;
			level.setBlock(q, state, 3);
			held.consume(1, p);
			any = true;
		}
		if (any) level.playSound(null, c, state.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1f, 0.8f);
		return any;
	}

	/** Onda de choque no chão (pisada de mecha grande e do Colosso). */
	public static void shockwave(ServerLevel level, LivingEntity from, double radius, float damage) {
		shockwave(level, from, radius, damage, e -> true);
	}

	static void shockwave(ServerLevel level, LivingEntity from, double radius, float damage, java.util.function.Predicate<LivingEntity> who) {
		LivingEntity pilot = from.getControllingPassenger();
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, from.getBoundingBox().inflate(radius, 1, radius), e -> e != from && e != pilot && e.getVehicle() != from && who.test(e))) {
			e.hurtServer(level, pilot instanceof Player pl ? level.damageSources().playerAttack(pl) : level.damageSources().mobAttack(from), damage);
			Vec3 push = e.position().subtract(from.position()).normalize();
			e.setDeltaMovement(push.x, 0.5, push.z);
			e.hurtMarked = true;
		}
		level.sendParticles(ParticleTypes.EXPLOSION, from.getX(), from.getY() + 0.2, from.getZ(), 10, radius * 0.4, 0.1, radius * 0.4, 0);
		level.playSound(null, from.blockPosition(), SoundEvents.MACE_SMASH_GROUND_HEAVY, from.getSoundSource(), 1.2f, 0.7f);
	}

	/** Mecha grande andando amassa folhas e plantas (desliga com a gamerule mechatech:mecha_griefing). */
	public static void trample(ServerLevel level, LivingEntity e) {
		if (!griefs(level)) return;
		AABB box = e.getBoundingBox().inflate(0.4, 0, 0.4);
		for (BlockPos q : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY + 0.1, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
			BlockState s = level.getBlockState(q);
			if (s.is(BlockTags.LEAVES) || !s.isAir() && s.getFluidState().isEmpty() && s.canBeReplaced()) level.destroyBlock(q, false, e);
		}
	}

	// ===== Broca 3x3 / serra derruba árvore =====
	private static boolean beforeBreak(Level level, Player player, BlockPos pos, BlockState state, BlockEntity be) {
		if (breaking || !(level instanceof ServerLevel sl) || !(player.getVehicle() instanceof MechaEntity m)) return true;
		MechaData d = m.data();
		boolean drill = d.has("drill_arm"), saw = d.has("saw_arm");
		if (saw && state.is(BlockTags.LOGS)) {
			fellTree(sl, player, m, pos, state);
			return false;
		}
		if (drill && (state.is(BlockTags.MINEABLE_WITH_PICKAXE) || state.is(BlockTags.MINEABLE_WITH_SHOVEL))) {
			boolean shovel = !state.is(BlockTags.MINEABLE_WITH_PICKAXE);
			ItemStack tool = new ItemStack(shovel ? Items.DIAMOND_SHOVEL : Items.DIAMOND_PICKAXE);
			Direction.Axis axis = lookAxis(player.getLookAngle());
			float hardness = state.getDestroySpeed(level, pos);
			breaking = true;
			try {
				for (int a = -1; a <= 1; a++) {
					for (int b = -1; b <= 1; b++) {
						BlockPos q = switch (axis) {
							case X -> pos.offset(0, a, b);
							case Y -> pos.offset(a, 0, b);
							default -> pos.offset(a, b, 0);
						};
						BlockState qs = level.getBlockState(q);
						float h = qs.getDestroySpeed(level, q);
						if (qs.isAir() || h < 0 || h > hardness + 3) continue;
						if (!(qs.is(BlockTags.MINEABLE_WITH_PICKAXE) || qs.is(BlockTags.MINEABLE_WITH_SHOVEL))) continue;
						if (!q.equals(pos) && (level.getBlockEntity(q) != null || !m.useEnergy(25))) continue;
						breakWith(sl, player, q, qs, tool);
					}
				}
			} finally {
				breaking = false;
			}
			level.playSound(null, pos, ModSounds.DRILL, SoundSource.PLAYERS, 0.7f, 0.9f + level.getRandom().nextFloat() * 0.2f);
			return false;
		}
		return true;
	}

	private static Direction.Axis lookAxis(Vec3 v) {
		double x = Math.abs(v.x), y = Math.abs(v.y), z = Math.abs(v.z);
		return y > x && y > z ? Direction.Axis.Y : x > z ? Direction.Axis.X : Direction.Axis.Z;
	}

	private static void breakWith(ServerLevel level, Player player, BlockPos pos, BlockState state, ItemStack tool) {
		BlockEntity be = level.getBlockEntity(pos);
		if (!player.isCreative()) Block.dropResources(state, level, pos, be, player, tool);
		level.destroyBlock(pos, false, player);
	}

	private static void fellTree(ServerLevel level, Player player, MechaEntity m, BlockPos start, BlockState state) {
		ItemStack axe = new ItemStack(Items.DIAMOND_AXE);
		ArrayDeque<BlockPos> queue = new ArrayDeque<>();
		Set<BlockPos> seen = new HashSet<>();
		queue.add(start);
		seen.add(start);
		int count = 0;
		breaking = true;
		try {
			while (!queue.isEmpty() && count < 128) {
				BlockPos p = queue.poll();
				BlockState s = level.getBlockState(p);
				if (!s.is(BlockTags.LOGS)) continue;
				if (count > 0 && !m.useEnergy(15)) break;
				breakWith(level, player, p, s, axe);
				count++;
				for (int dx = -1; dx <= 1; dx++) for (int dy = 0; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
					BlockPos n = p.offset(dx, dy, dz);
					if (seen.add(n) && level.getBlockState(n).is(BlockTags.LOGS)) queue.add(n);
				}
			}
		} finally {
			breaking = false;
		}
		if (count > 1) level.playSound(null, start, ModSounds.SAW, SoundSource.PLAYERS, 1f, 1f);
	}
}

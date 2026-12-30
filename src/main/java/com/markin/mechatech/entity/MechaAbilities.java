package com.markin.mechatech.entity;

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
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

import com.markin.mechatech.MechaTech;
import com.markin.mechatech.mecha.MechaData;
import com.markin.mechatech.mecha.MechaLayout;
import com.markin.mechatech.network.MechaActionPayload;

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
	private static boolean breaking;

	private MechaAbilities() { }

	public static void register() {
		PayloadTypeRegistry.serverboundPlay().register(MechaActionPayload.TYPE, MechaActionPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(MechaActionPayload.TYPE, (payload, ctx) ->
			ctx.server().execute(() -> {
				int a = payload.action();
				if (a == MechaActionPayload.DOUBLE_JUMP) ExoArmorHandler.boost(ctx.player(), ExoModule.DOUBLE_JUMP, 40);
				else if (a == MechaActionPayload.JET) ExoArmorHandler.boost(ctx.player(), ExoModule.MINI_JET, 15);
				else if ((a == 0 || a == 1) && ctx.player().getVehicle() instanceof MechaEntity m) useActive(ctx.player(), m, a);
			}));
		// Quem está dentro do mecha não se machuca: o dano vai pro mecha
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, source, amount) -> {
			if (!(e.getVehicle() instanceof MechaEntity m) || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
			if (!source.is(DamageTypeTags.IS_FIRE) && !source.is(DamageTypes.IN_WALL)) m.hurtServer((ServerLevel) m.level(), source, amount);
			return false;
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
		mod(p, Attributes.ATTACK_DAMAGE, DAMAGE, d.power() * 0.5 + (fist ? 4 : 0), AttributeModifier.Operation.ADD_VALUE);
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
		if (d.has("sensor_head") || d.has("beast_head") || d.has("colossus_head")) {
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
	private static final List<String> ACTIVE = List.of("cannon_arm", "claw_arm", "shield_arm", "fist_arm", "railgun_arm", "plasma_arm", "builder_arm");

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
		float s = d.scale() / 100f;
		Vec3 look = p.getLookAngle();
		switch (active(d, slot)) {
			case "cannon_arm" -> {
				if (!m.useEnergy(600)) return;
				Vec3 from = m.position().add(0, l.armY_L, 0).add(look.scale(m.getBbWidth() * 0.7 + 1.2));
				LargeFireball fb = new LargeFireball(level, p, look.scale(1.6), s >= 1.1f ? 2 : 1);
				fb.setPos(from);
				level.addFreshEntity(fb);
				level.playSound(null, m.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.8f, 1.6f);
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
				level.playSound(null, m.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 1.2f, 0.6f);
				m.setCooldown(slot, 25);
			}
			case "shield_arm" -> {
				if (!m.useEnergy(300)) return;
				m.setShield(80);
				level.playSound(null, m.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1f, 1.4f);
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
				rail(level, p, p.getEyePosition().add(look.scale(m.getBbWidth() * 0.6)), look, 26 + d.power());
				m.setCooldown(slot, 60);
			}
			case "plasma_arm" -> {
				if (!m.useEnergy(450)) return;
				plasma(level, p, p.getEyePosition().add(look.scale(m.getBbWidth() * 0.7 + 1)), look);
				m.setCooldown(slot, 18);
			}
			case "builder_arm" -> {
				if (!build(level, p, m)) return;
				m.setCooldown(slot, 10);
			}
			default -> { return; }
		}
		m.playAction();
	}

	/** Canhão eletromagnético: raio instantâneo que atravessa tudo até bater num bloco. */
	public static void rail(ServerLevel level, LivingEntity shooter, Vec3 from, Vec3 dir, float damage) {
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
		level.playSound(null, BlockPos.containing(from), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.8f, 1.8f);
	}

	/** Plasma: 3 bolas de fogo em leque. */
	public static void plasma(ServerLevel level, LivingEntity shooter, Vec3 from, Vec3 dir) {
		for (int i = -1; i <= 1; i++) {
			SmallFireball f = new SmallFireball(level, shooter, dir.yRot(i * 0.12f).scale(1.4));
			f.setPos(from);
			level.addFreshEntity(f);
		}
		level.playSound(null, BlockPos.containing(from), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1f, 0.7f);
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
		LivingEntity pilot = from.getControllingPassenger();
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, from.getBoundingBox().inflate(radius, 1, radius), e -> e != from && e != pilot && e.getVehicle() != from)) {
			e.hurtServer(level, pilot instanceof Player pl ? level.damageSources().playerAttack(pl) : level.damageSources().mobAttack(from), damage);
			Vec3 push = e.position().subtract(from.position()).normalize();
			e.setDeltaMovement(push.x, 0.5, push.z);
			e.hurtMarked = true;
		}
		level.sendParticles(ParticleTypes.EXPLOSION, from.getX(), from.getY() + 0.2, from.getZ(), 10, radius * 0.4, 0.1, radius * 0.4, 0);
		level.playSound(null, from.blockPosition(), SoundEvents.MACE_SMASH_GROUND_HEAVY, from.getSoundSource(), 1.2f, 0.7f);
	}

	/** Mecha grande andando amassa folhas e plantas (desliga com a gamerule mob_griefing). */
	public static void trample(ServerLevel level, LivingEntity e) {
		if (!level.getGameRules().get(GameRules.MOB_GRIEFING)) return;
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
		if (count > 1) level.playSound(null, start, SoundEvents.AXE_STRIP, SoundSource.PLAYERS, 1f, 0.6f);
	}
}

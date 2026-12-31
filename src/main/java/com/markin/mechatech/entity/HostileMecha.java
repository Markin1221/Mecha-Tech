package com.markin.mechatech.entity;

import com.geckolib.animatable.instance.AnimatableInstanceCache;
import com.geckolib.animatable.manager.AnimatableManager;
import com.geckolib.util.GeckoLibUtil;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.markin.mechatech.mecha.MechaData;
import com.markin.mechatech.mecha.MechaExtra;
import com.markin.mechatech.mecha.MechaLayout;
import com.markin.mechatech.mecha.MechaPartData;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import com.markin.mechatech.ModSounds;
import com.markin.mechatech.network.MobFxPayload;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Mechas inimigos: usam as mesmas peças do jogador. Derrotados, viram uma carcaça desmontável. */
public class HostileMecha extends Monster implements MechaLike {
	private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(HostileMecha.class, EntityDataSerializers.INT);

	private static final EntityDataAccessor<Boolean> RAGE = SynchedEntityData.defineId(HostileMecha.class, EntityDataSerializers.BOOLEAN);

	public enum Kind {
		SCRAP_DRONE(1, 45, 18, 4, 0.5, 50, "sensor_head", "light_torso", "claw_arm", "fist_arm", "", "jet_backpack", 0x9A6A45, 0x5A5048, 0xFF4A30),
		PATROL_MECHA(2, 100, 70, 9, 0.23, 60, "radar_head", "standard_torso", "cannon_arm", "saw_arm", "jumper_legs", "", 0x5F6B4A, 0x2E3328, 0xFF3A2A),
		INFERNAL_MECHA(3, 150, 160, 14, 0.25, 45, "beast_head", "armored_torso", "plasma_arm", "claw_arm", "beast_legs", "battery_backpack", 0x7A1F1A, 0x2A1412, 0xFFA020),
		ETHER_COLOSSUS(4, 280, 600, 22, 0.26, 70, "colossus_head", "titan_torso", "railgun_arm", "claw_arm", "quad_legs", "ether_backpack", 0x4A3A78, 0xD8D0F0, 0xFF5CF0),
		/** Corre até o jogador e explode. */
		BOMB_CRAWLER(1, 42, 14, 3, 0.36, 40, "radar_head", "light_torso", "fist_arm", "fist_arm", "quad_legs", "storage_backpack", 0xC8901E, 0x26262A, 0xFF4020),
		/** Artilharia: salvas de mísseis de longe. */
		SIEGE_TANK(3, 160, 130, 12, 0.16, 90, "radar_head", "armored_torso", "missile_arm", "missile_arm", "tread_legs", "battery_backpack", 0x8A7A52, 0x3A3326, 0xFFB020),
		/** Voa em círculo e atira laser. */
		ETHER_WASP(2, 60, 34, 5, 0.6, 35, "thermal_head", "light_torso", "plasma_arm", "plasma_arm", "", "jet_backpack", 0x2C2440, 0xE8C040, 0xC060FF),
		/** Chefe da invasão: duelo de lâminas; na metade da vida entra em Overdrive. */
		REAPER(4, 170, 340, 17, 0.33, 60, "reaper_head", "armored_torso", "blade_arm", "blade_arm", "biped_legs", "jet_backpack", 0x1C1C24, 0x9A1420, 0xFF2838);

		public final int tier, scale;
		public final boolean flies;
		final double health, damage, speed;
		final int shotDelay;
		/** Cor da 2ª fase (0 = não se transforma). */
		public int rage;
		/** O mesmo mecha com as cores da 2ª fase. */
		public MechaData rageData;

		static {
			PATROL_MECHA.rage = 0xFF8A20;
			INFERNAL_MECHA.rage = 0x38C8FF; // fogo azul
			ETHER_COLOSSUS.rage = 0xFF4060;
			SIEGE_TANK.rage = 0xFF3818;
			ETHER_WASP.rage = 0x50FFB0;
			REAPER.rage = 0xB048FF;
			for (Kind k : values()) k.rageData = k.data.withExtra(k.data.extra().paint(2, k.rage).paint(1, net.minecraft.util.ARGB.srgbLerp(0.55f, 0xFF000000 | k.rage, 0xFF101014) & 0xFFFFFF));
		}
		public final MechaData data;
		public final MechaLayout layout;

		Kind(int tier, int scale, double health, double damage, double speed, int shotDelay, String head, String torso, String armL, String armR,
			 String legs, String pack, int primary, int accent, int light) {
			this.tier = tier;
			this.scale = scale;
			this.flies = head.equals("sensor_head") && legs.isEmpty() || name().equals("ETHER_WASP");
			this.health = health;
			this.damage = damage;
			this.speed = speed;
			this.shotDelay = shotDelay;
			this.data = new MechaData(p(head), p(torso), p(armL), p(armR), p(legs), p(pack), 0, new MechaExtra(0, primary, accent, light, "", 100));
			this.layout = new MechaLayout(data);
		}

		private MechaPartData p(String id) {
			return new MechaPartData(id, scale);
		}

		AttributeSupplier.Builder attributes() {
			return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.ATTACK_DAMAGE, damage)
				.add(Attributes.MOVEMENT_SPEED, speed).add(Attributes.FLYING_SPEED, speed).add(Attributes.ARMOR, tier * 4)
				.add(Attributes.FOLLOW_RANGE, 20 + tier * 10).add(Attributes.KNOCKBACK_RESISTANCE, Math.min(1, tier * 0.3))
				.add(Attributes.ATTACK_KNOCKBACK, tier * 0.5).add(Attributes.STEP_HEIGHT, Math.max(1.1, scale / 80.0));
		}
	}

	/** Preenchido no registro: o tipo da entidade decide o modelo e os atributos. */
	static final Map<EntityType<?>, Kind> KINDS = new HashMap<>();

	private final MechaAnim anim = new MechaAnim();
	private final AnimatableInstanceCache geo = GeckoLibUtil.createInstanceCache(this);
	private final ServerBossEvent bar;
	/** Morte: pausa, luz rachando o corpo, explosão (DEATH_BLAST) e dissolve até virar carcaça (DEATH_END). */
	public static final int DEATH_BLAST = 28, DEATH_END = 42;
	private static final net.minecraft.resources.Identifier RAGE_SPEED = com.markin.mechatech.MechaTech.id("rage_speed");

	private enum Attack { MELEE, SHOT, DASH, SLAM }

	private int shot, summon = 300, fuse, dash = 60, slam = 100, swing = 40;
	/** Ataque sendo preparado e quantos ticks faltam pra sair. */
	private Attack pending;
	private int windup, cut, transform, combo, lastMelee;

	public HostileMecha(EntityType<? extends HostileMecha> type, Level level) {
		super(type, level);
		this.xpReward = kind().tier * kind().tier * 10;
		this.shot = kind().shotDelay;
		if (kind().flies) this.moveControl = new FlyingMoveControl(this, 20, true);
		this.bar = kind() == Kind.ETHER_COLOSSUS || kind() == Kind.REAPER
			? new ServerBossEvent(UUID.randomUUID(), getDisplayName(), kind() == Kind.REAPER ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10) : null;
		if (bar != null) setPersistenceRequired();
	}

	public Kind kind() { return KINDS.get(getType()); }
	@Override public MechaData data() { return kind().data; }
	@Override public MechaAnim anim() { return anim; }
	@Override public MechaLayout layout() { return kind().layout; }
	@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return geo; }
	@Override public void registerControllers(AnimatableManager.ControllerRegistrar c) { MechaRig.register(c); }
	@Override public boolean overdrive() { return entityData.get(RAGE); }

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(ACTION, 0);
		builder.define(RAGE, false);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		if (kind() != Kind.ETHER_WASP) goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true) {
			@Override
			protected void checkAndPerformAttack(LivingEntity target) {
				if (canPerformAttack(target) && kind() != Kind.BOMB_CRAWLER) { // em vez de bater na hora, prepara o golpe
					resetAttackCooldown();
					prepare(Attack.MELEE, 7 + kind().tier * 2);
				}
			}
		});
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
		goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12f));
		goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this, HostileMecha.class).setAlertOthers());
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	protected PathNavigation createNavigation(Level level) {
		if (kind().flies) return new FlyingPathNavigation(this, level);
		return new GroundPathNavigation(this, level) {
			private int last;
			private boolean unreachable;
			private Vec3 seen = Vec3.ZERO;

			/** Corpo grande = rota cara (testa o corpo todo em cada passo): perseguindo de longe, segue a rota atual por até 1 s. */
			@Override
			public boolean moveTo(Entity target, double speed) {
				if (path != null && !path.isDone() && tickCount - last < (distanceToSqr(target) < 64 ? 8 : 20)) {
					setSpeedModifier(speed);
					return true;
				}
				if (unreachable && tickCount - last < 30 && target.distanceToSqr(seen) < 2) return false; // já chegou o mais perto que dava
				seen = target.position();
				last = tickCount;
				boolean moving = super.moveTo(target, speed);
				unreachable = path == null || !path.canReach();
				return moving;
			}
		};
	}

	@Override
	protected EntityDimensions getDefaultDimensions(Pose pose) {
		MechaLayout l = kind().layout;
		return EntityDimensions.scalable(l.width, l.height).withEyeHeight(l.eyeY);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			anim.tick(this, kind().layout.height, entityData.get(ACTION));
			if (kind().flies && tickCount % 3 == 0) level().addParticle(ParticleTypes.SMOKE, getX(), getY(), getZ(), 0, -0.05, 0);
		}
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (bar != null) bar.setProgress(getHealth() / getMaxHealth());
		LivingEntity t = getTarget();
		if (kind().rage != 0 && !overdrive() && getHealth() < getMaxHealth() * 0.5f) transform(level);
		if (transform > 0) {
			transform--;
			brake();
			return;
		}
		if (t == null || !t.isAlive()) {
			fuse = windup = cut = 0;
			if (kind() == Kind.BOMB_CRAWLER) entityData.set(RAGE, false);
			return;
		}
		double dist = distanceTo(t);
		if (kind() == Kind.BOMB_CRAWLER) {
			tickFuse(level, dist);
			return;
		}
		if (kind() == Kind.ETHER_WASP) {
			double a = tickCount * 0.05 + getId();
			getMoveControl().setWantedPosition(t.getX() + Math.cos(a) * 9, t.getY() + 5 + Math.sin(a * 2), t.getZ() + Math.sin(a) * 9, 1.2);
			getLookControl().setLookAt(t);
		}
		if (kind() == Kind.ETHER_COLOSSUS && tickCount % 5 == 0) MechaAbilities.trample(level, this);
		// corte que fecha a investida
		if (cut > 0 && --cut == 0) slash(level, t);
		if (windup > 0) {
			if (!kind().flies) brake();
			getLookControl().setLookAt(t, 30, 30);
			if (--windup == 0) execute(level, t);
			return;
		}
		chooseAttack(level, t, dist);
	}

	private void brake() {
		getNavigation().stop();
		Vec3 v = getDeltaMovement();
		setDeltaMovement(v.x * 0.5, v.y, v.z * 0.5);
	}

	/** 2ª fase: explosão de aura, cor nova, mais rápido. Empurra quem está perto, sem dano. */
	private void transform(ServerLevel level) {
		entityData.set(RAGE, true);
		transform = 25;
		windup = cut = 0;
		getAttribute(Attributes.MOVEMENT_SPEED).addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(RAGE_SPEED, 0.2,
			net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(5, 2, 5), e -> e != this && !(e instanceof HostileMecha) && !e.isPassenger())) {
			Vec3 d = e.position().subtract(position()).normalize();
			e.setDeltaMovement(d.x * 1.1, 0.4, d.z * 1.1);
			e.hurtMarked = true;
		}
		MobFxPayload.send(this, MobFxPayload.TRANSFORM, transform, 1.5 + getBbWidth(), Vec3.ZERO);
		act();
	}

	/** Começa o aviso; na 2ª fase tudo sai mais rápido. */
	private void prepare(Attack a, int ticks) {
		if (windup > 0 || transform > 0 || cut > 0) return;
		pending = a;
		windup = overdrive() ? Math.max(5, Math.round(ticks * 0.65f)) : ticks;
		int id = switch (a) {
			case DASH -> MechaRig.DASH;
			case SLAM -> MechaRig.SLAM;
			case SHOT -> kind() == Kind.REAPER ? MechaRig.ROAR : data().armLeft().variant().equals("plasma_arm") ? MechaRig.PLASMA : MechaRig.SHOT;
			case MELEE -> { // três golpes em sequência; parou de bater, recomeça
				combo = tickCount - lastMelee < 200 ? (combo + 1) % 3 : 0;
				lastMelee = tickCount;
				yield MechaRig.CLAW1 + combo;
			}
		};
		MobFxPayload.send(this, MobFxPayload.WINDUP, windup, id, MobFxPayload.side(a == Attack.SHOT ? 0 : MechaRig.meleeSide(data())));
	}

	private int cooldown(int ticks) { return overdrive() ? ticks * 6 / 10 : ticks; }

	private double slamRadius() { return 3.5 + kind().layout.height * 0.65; }

	private void chooseAttack(ServerLevel level, LivingEntity t, double dist) {
		boolean see = hasLineOfSight(t), dasher = kind() == Kind.REAPER || kind() == Kind.INFERNAL_MECHA;
		shot--; dash--; slam--; swing--; summon--;
		if (kind() == Kind.ETHER_COLOSSUS && overdrive() && summon <= 0) {
			summon = 400;
			for (int i = 0; i < 2; i++) {
				HostileMecha drone = ModEntities.SCRAP_DRONE.create(level, EntitySpawnReason.MOB_SUMMONED);
				drone.snapTo(getX() + random.nextInt(9) - 4, getY() + 5, getZ() + random.nextInt(9) - 4, 0, 0);
				drone.setTarget(t);
				level.addFreshEntity(drone);
			}
		}
		if ((dasher || kind() == Kind.ETHER_COLOSSUS) && slam <= 0 && dist < slamRadius() * 0.8 && onGround()) {
			slam = cooldown(kind() == Kind.ETHER_COLOSSUS ? 150 : 200);
			prepare(Attack.SLAM, 20);
		} else if (dasher && dash <= 0 && dist > 4 && dist < 22 && see) {
			dash = cooldown(kind() == Kind.REAPER ? 60 : 110);
			prepare(Attack.DASH, 10);
		} else if (kind() == Kind.REAPER && swing <= 0 && dist < 6.5) {
			swing = cooldown(55);
			prepare(Attack.MELEE, 10);
		} else if (shot <= 0 && see && (kind() == Kind.REAPER ? overdrive() : dist > 4)) {
			shot = cooldown(kind() == Kind.REAPER ? 220 : kind().shotDelay);
			prepare(Attack.SHOT, 9 + kind().tier * 2);
		}
	}

	private void execute(ServerLevel level, LivingEntity t) {
		act();
		Vec3 to = t.position().subtract(position()), flat = new Vec3(to.x, 0, to.z).normalize();
		switch (pending) {
			case MELEE -> slash(level, t);
			case SHOT -> shoot(level, t);
			case DASH -> {
				double dist = distanceTo(t);
				setDeltaMovement(flat.x * Math.min(2.2, dist * 0.22), 0.25 + Math.max(0, Math.min(0.9, to.y * 0.15)), flat.z * Math.min(2.2, dist * 0.22));
				cut = 7;
				MobFxPayload.send(this, MobFxPayload.DASH, 9, 0, flat);
			}
			case SLAM -> {
				double r = slamRadius();
				// Só pega quem está no chão: pular desvia
				for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r, 1, r), e -> e != this && !(e instanceof HostileMecha) && !e.isPassenger() && e.onGround())) {
					if (e.position().subtract(position()).horizontalDistance() - e.getBbWidth() / 2 > r) continue;
					MechaAbilities.hit(level, this, e, (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.8f);
					Vec3 d = e.position().subtract(position()).normalize();
					e.setDeltaMovement(d.x * 0.5, 0.65, d.z * 0.5);
					e.hurtMarked = true;
				}
				MobFxPayload.send(this, MobFxPayload.SLAM, 0, r, Vec3.ZERO);
			}
		}
	}

	/** Golpe em leque pra onde o alvo está agora: dá pra desviar saindo do alcance durante o aviso. */
	private void slash(ServerLevel level, LivingEntity t) {
		Vec3 to = t.position().subtract(position());
		double range = kind() == Kind.REAPER ? 6 : getBbWidth() * 0.5 + 2.4;
		Overdrive.slash(level, this, this, to.horizontalDistanceSqr() < 0.01 ? Vec3.directionFromRotation(0, yBodyRot) : to, range,
			kind() == Kind.REAPER ? overdrive() ? 15 : 11 : (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
		if (cut == 0 && pending == Attack.DASH) act();
	}

	private void shoot(ServerLevel level, LivingEntity t) {
		Vec3 from = position().add(0, kind().layout.armY_L, 0).add(Vec3.directionFromRotation(0, yBodyRot).scale(getBbWidth() * 0.6 + 0.6));
		Vec3 dir = t.getEyePosition().subtract(0, 0.4, 0).subtract(from).normalize();
		if (MechaRig.gun(data().armLeft().variant())) { // sai da ponta do cano
			from = MechaAbilities.muzzle(level, this, 0, dir);
			dir = t.getEyePosition().subtract(0, 0.4, 0).subtract(from).normalize();
		}
		switch (kind()) {
			case INFERNAL_MECHA -> MechaAbilities.plasma(level, this, this, 0, t.getEyePosition().subtract(0, 0.4, 0), 0);
			case SIEGE_TANK -> MechaAbilities.missiles(level, this, this, dir, 4, 5, java.util.List.of(t));
			case REAPER -> MechaAbilities.missiles(level, this, this, dir, 6, 5, java.util.List.of(t));
			case ETHER_WASP -> {
				MechaAbilities.rail(level, this, from, dir, 5, ModSounds.LASER);
				MobFxPayload.send(this, MobFxPayload.ANIM, 1, MechaRig.SHOT, MobFxPayload.side(0));
			}
			case ETHER_COLOSSUS -> MechaAbilities.rail(level, this, from, dir, overdrive() ? 18 : 14);
			default -> {
				MechaAbilities.fireball(level, this, from, dir);
				playSound(ModSounds.PLASMA, 0.8f, 1.5f);
			}
		}
	}

	/** Rastejador: perto do alvo acende o pavio (1 s); se afastar, apaga. */
	private void tickFuse(ServerLevel level, double dist) {
		fuse = dist < 3.2 ? fuse + 1 : Math.max(0, fuse - 1);
		entityData.set(RAGE, fuse > 0 && fuse / 3 % 2 == 0);
		if (fuse > 0 && fuse % 5 == 1) playSound(ModSounds.AMBIENT, 1f, 1.4f + fuse * 0.03f);
		if (fuse < 20) return;
		level.explode(this, getX(), getY() + 0.5, getZ(), 2.4f, false, Level.ExplosionInteraction.NONE);
		MobFxPayload.send(this, MobFxPayload.BLAST, 0, 2.2, Vec3.ZERO);
		discard();
	}

	private void act() { entityData.set(ACTION, entityData.get(ACTION) + 1); }

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (bar != null) bar.setProgress(0);
	}

	/** Segura o corpo no lugar enquanto a morte acontece; a carcaça só aparece no fim. */
	@Override
	protected void tickDeath() {
		deathTime++;
		if (!(level() instanceof ServerLevel level)) return;
		setDeltaMovement(getDeltaMovement().multiply(0.3, kind().flies ? 0 : 1, 0.3));
		if (deathTime == DEATH_BLAST) MobFxPayload.send(this, MobFxPayload.BLAST, 0, 1.2 + kind().layout.height * 0.6, Vec3.ZERO);
		if (deathTime < DEATH_END || isRemoved()) return;
		MechaWreck wreck = new MechaWreck(ModEntities.WRECK, level);
		wreck.setData(data(), kind().tier);
		wreck.snapTo(getX(), getY(), getZ(), yBodyRot, 0);
		level.addFreshEntity(wreck);
		remove(RemovalReason.KILLED);
	}

	@Override
	public void startSeenByPlayer(ServerPlayer player) {
		super.startSeenByPlayer(player);
		if (bar != null) bar.addPlayer(player);
	}

	@Override
	public void stopSeenByPlayer(ServerPlayer player) {
		super.stopSeenByPlayer(player);
		if (bar != null) bar.removePlayer(player);
	}

	@Override public boolean causeFallDamage(double distance, float multiplier, DamageSource source) { return false; }
	@Override protected void playStepSound(BlockPos pos, BlockState state) { if (!MechaRig.steps(layout())) playSound(ModSounds.STEP, 0.7f, 1.35f - kind().tier * 0.15f); }
	/** Um som por passada da animação, não por bloco. */
	@Override protected float nextStep() { return moveDist + kind().layout.height * 0.285f; }
	@Override protected SoundEvent getAmbientSound() { return ModSounds.AMBIENT; }
	@Override protected SoundEvent getHurtSound(DamageSource source) { return ModSounds.HURT; }
	@Override protected SoundEvent getDeathSound() { return ModSounds.DEATH; }
}

package com.markin.mechatech.entity;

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
import net.minecraft.sounds.SoundEvents;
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
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Mechas inimigos: usam as mesmas peças do jogador. Derrotados, viram uma carcaça desmontável. */
public class HostileMecha extends Monster implements MechaLike {
	private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(HostileMecha.class, EntityDataSerializers.INT);

	public enum Kind {
		SCRAP_DRONE(1, 45, 18, 4, 0.5, 50, "sensor_head", "light_torso", "claw_arm", "fist_arm", "", "jet_backpack", 0x9A6A45, 0x5A5048, 0xFF4A30),
		PATROL_MECHA(2, 100, 70, 9, 0.23, 60, "radar_head", "standard_torso", "cannon_arm", "saw_arm", "jumper_legs", "", 0x5F6B4A, 0x2E3328, 0xFF3A2A),
		INFERNAL_MECHA(3, 150, 160, 14, 0.25, 45, "beast_head", "armored_torso", "plasma_arm", "claw_arm", "beast_legs", "battery_backpack", 0x7A1F1A, 0x2A1412, 0xFFA020),
		ETHER_COLOSSUS(4, 280, 600, 22, 0.26, 70, "colossus_head", "titan_torso", "railgun_arm", "claw_arm", "quad_legs", "ether_backpack", 0x4A3A78, 0xD8D0F0, 0xFF5CF0);

		public final int tier, scale;
		final double health, damage, speed;
		final int shotDelay;
		public final MechaData data;
		final MechaLayout layout;

		Kind(int tier, int scale, double health, double damage, double speed, int shotDelay, String head, String torso, String armL, String armR,
			 String legs, String pack, int primary, int accent, int light) {
			this.tier = tier;
			this.scale = scale;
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
	private final ServerBossEvent bar;
	private int shot, stomp = 160, summon = 300;

	public HostileMecha(EntityType<? extends HostileMecha> type, Level level) {
		super(type, level);
		this.xpReward = kind().tier * kind().tier * 10;
		this.shot = kind().shotDelay;
		if (kind() == Kind.SCRAP_DRONE) this.moveControl = new FlyingMoveControl(this, 20, true);
		this.bar = kind() == Kind.ETHER_COLOSSUS
			? new ServerBossEvent(UUID.randomUUID(), getDisplayName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10) : null;
		if (bar != null) setPersistenceRequired();
	}

	public Kind kind() { return KINDS.get(getType()); }
	@Override public MechaData data() { return kind().data; }
	@Override public MechaAnim anim() { return anim; }

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(ACTION, 0);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
		goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.7));
		goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 12f));
		goalSelector.addGoal(8, new RandomLookAroundGoal(this));
		targetSelector.addGoal(1, new HurtByTargetGoal(this, HostileMecha.class).setAlertOthers());
		targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
	}

	@Override
	protected PathNavigation createNavigation(Level level) {
		return kind() == Kind.SCRAP_DRONE ? new FlyingPathNavigation(this, level) : super.createNavigation(level);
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
			anim.tick(this, data().height(), entityData.get(ACTION));
			if (kind() == Kind.SCRAP_DRONE && tickCount % 3 == 0) level().addParticle(ParticleTypes.SMOKE, getX(), getY(), getZ(), 0, -0.05, 0);
		}
	}

	@Override
	protected void customServerAiStep(ServerLevel level) {
		super.customServerAiStep(level);
		if (bar != null) bar.setProgress(getHealth() / getMaxHealth());
		LivingEntity t = getTarget();
		if (t == null || !t.isAlive()) return;
		double dist = distanceTo(t);
		boolean rage = bar != null && getHealth() < getMaxHealth() * 0.5f;

		if (--shot <= 0 && dist > 4 && hasLineOfSight(t)) {
			shot = rage ? kind().shotDelay / 2 : kind().shotDelay;
			Vec3 from = position().add(0, kind().layout.armY_L, 0).add(Vec3.directionFromRotation(0, yBodyRot).scale(getBbWidth() * 0.6 + 0.6));
			Vec3 dir = t.getEyePosition().subtract(0, 0.4, 0).subtract(from).normalize();
			switch (kind()) {
				case INFERNAL_MECHA -> MechaAbilities.plasma(level, this, from, dir);
				case ETHER_COLOSSUS -> MechaAbilities.rail(level, this, from, dir, rage ? 18 : 14);
				default -> {
					SmallFireball f = new SmallFireball(level, this, dir);
					f.setPos(from);
					level.addFreshEntity(f);
					playSound(SoundEvents.BLAZE_SHOOT, 0.8f, 1.4f);
				}
			}
			act();
		}
		if (bar == null) return;
		// Colosso: pisão em volta e reforço de drones na segunda metade da luta
		if (--stomp <= 0 && dist < 14) {
			stomp = rage ? 90 : 150;
			MechaAbilities.shockwave(level, this, 8, 14);
			act();
		}
		if (rage && --summon <= 0) {
			summon = 400;
			for (int i = 0; i < 2; i++) {
				HostileMecha drone = ModEntities.SCRAP_DRONE.create(level, EntitySpawnReason.MOB_SUMMONED);
				drone.snapTo(getX() + random.nextInt(9) - 4, getY() + 5, getZ() + random.nextInt(9) - 4, 0, 0);
				drone.setTarget(t);
				level.addFreshEntity(drone);
			}
		}
		if (tickCount % 5 == 0) MechaAbilities.trample(level, this);
	}

	private void act() { entityData.set(ACTION, entityData.get(ACTION) + 1); }

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (level() instanceof ServerLevel level) {
			MechaWreck wreck = new MechaWreck(ModEntities.WRECK, level);
			wreck.setData(data(), kind().tier);
			wreck.snapTo(getX(), getY(), getZ(), yBodyRot, 0);
			level.addFreshEntity(wreck);
			level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + data().height() * 0.5, getZ(), kind().tier * 3, 0.5, data().height() * 0.25, 0.5, 0);
		}
	}

	/** A carcaça já apareceu no lugar: some na hora, sem a animação de tombar. */
	@Override
	protected void tickDeath() {
		if (level() instanceof ServerLevel) remove(RemovalReason.KILLED);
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
	@Override protected void playStepSound(BlockPos pos, BlockState state) { playSound(SoundEvents.IRON_GOLEM_STEP, 0.7f, 0.9f - kind().tier * 0.1f); }
	@Override protected SoundEvent getAmbientSound() { return SoundEvents.BEACON_AMBIENT; }
	@Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.IRON_GOLEM_HURT; }
	@Override protected SoundEvent getDeathSound() { return SoundEvents.IRON_GOLEM_DEATH; }
}

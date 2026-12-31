package com.markin.mechatech.entity;

import java.util.ArrayDeque;
import java.util.function.Consumer;

import org.joml.Vector3f;
import org.joml.Vector3fc;

import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Tiro de plasma. Depois de acertar fica mais um instante parado só pra desenhar a explosão. Não quebra blocos. */
public class PlasmaEntity extends Projectile {
	private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(PlasmaEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(PlasmaEntity.class, EntityDataSerializers.FLOAT);
	/** 0 = voando; senão 1 + face atingida (acertar bicho conta como face de cima). */
	private static final EntityDataAccessor<Integer> HIT = SynchedEntityData.defineId(PlasmaEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Vector3fc> HIT_AT = SynchedEntityData.defineId(PlasmaEntity.class, EntityDataSerializers.VECTOR3);
	public static final int BLAST_TICKS = 12, TRAIL = 9;
	/** Preenchido no cliente: efeitos do impacto. */
	public static Consumer<PlasmaEntity> IMPACT = e -> { };

	private float damage = 5, splash;
	private int hitTicks;
	/** Só no cliente: rastro, idade da explosão e distância entre a ponta do cano desenhada e a trajetória. */
	public final ArrayDeque<Vec3> trail = new ArrayDeque<>();
	public int blast = -1;
	public Vec3 muzzle = Vec3.ZERO;

	public PlasmaEntity(EntityType<? extends PlasmaEntity> type, Level level) {
		super(type, level);
	}

	/** splash = raio da explosão (0 = só quem levou o tiro). */
	public static void launch(ServerLevel level, LivingEntity shooter, Vec3 from, Vec3 velocity, int color, float size, float damage, float splash) {
		PlasmaEntity p = new PlasmaEntity(ModEntities.PLASMA, level);
		p.setOwner(shooter);
		p.setPos(from);
		p.setDeltaMovement(velocity);
		p.damage = damage;
		p.splash = splash;
		p.entityData.set(COLOR, color);
		p.entityData.set(SIZE, size);
		level.addFreshEntity(p);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(COLOR, 0x6FF0E0);
		builder.define(SIZE, 0.25f);
		builder.define(HIT, 0);
		builder.define(HIT_AT, new Vector3f());
	}

	public int color() { return entityData.get(COLOR); }
	/** Raio do núcleo, em blocos. */
	public float size() { return entityData.get(SIZE); }
	public Direction face() { return Direction.values()[Math.max(0, entityData.get(HIT) - 1)]; }

	@Override
	public void tick() {
		super.tick();
		if (level() instanceof ServerLevel level) serverTick(level);
		else clientTick();
	}

	private void serverTick(ServerLevel level) {
		if (hitTicks > 0) {
			if (++hitTicks > BLAST_TICKS + TRAIL) discard();
			return;
		}
		if (tickCount > 80) {
			discard();
			return;
		}
		HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
		if (hit.getType() == HitResult.Type.MISS) {
			setPos(position().add(getDeltaMovement()));
			return;
		}
		// Normal = fogo, como sempre foi (mechas grandes são imunes); carregado machuca qualquer um, igual míssil
		DamageSource source = splash > 0 ? level.damageSources().thrown(this, getOwner()) : level.damageSources().source(DamageTypes.FIREBALL, this, getOwner());
		Entity direct = hit instanceof EntityHitResult e ? e.getEntity() : null;
		if (direct != null) hurt(level, direct, source, damage);
		Vec3 at = hit.getLocation();
		if (splash > 0) for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().move(at.subtract(position())).inflate(splash), e -> e != direct && canHitEntity(e))) {
			double d = e.getBoundingBox().distanceToSqr(at);
			if (d <= splash * splash) hurt(level, e, source, damage * 0.5f * (1 - 0.5f * (float) Math.sqrt(d) / splash));
		}
		hitTicks = 1;
		setPos(at);
		setDeltaMovement(Vec3.ZERO);
		entityData.set(HIT_AT, at.toVector3f());
		entityData.set(HIT, 1 + (hit instanceof BlockHitResult b ? b.getDirection() : Direction.UP).ordinal());
	}

	private static void hurt(ServerLevel level, Entity e, DamageSource source, float damage) {
		e.igniteForSeconds(5);
		e.hurtServer(level, source, damage);
	}

	private void clientTick() {
		if (entityData.get(HIT) != 0) {
			if (++blast == 0) {
				setPos(new Vec3(entityData.get(HIT_AT)));
				setOldPosAndRot();
				setDeltaMovement(Vec3.ZERO);
				IMPACT.accept(this);
			}
			if (!trail.isEmpty()) trail.removeFirst();
			return;
		}
		if (tickCount == 1 && getOwner() instanceof Entity o && (o instanceof MechaLike ? o : o.getVehicle()) instanceof MechaLike m) {
			Vec3 tip = m.anim().muzzle();
			if (tip != null && tip.distanceToSqr(position()) < 9) muzzle = tip.subtract(position());
		}
		trail.addLast(position());
		if (trail.size() > TRAIL) trail.removeFirst();
		Vec3 to = position().add(getDeltaMovement());
		setPos(level().clip(new ClipContext(position(), to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation()); // espera na parede até o servidor confirmar
	}

	@Override
	protected boolean canHitEntity(Entity e) {
		Entity o = getOwner();
		if (e == o || o != null && (e == o.getVehicle() || e.getVehicle() == o)) return false;
		return !(o instanceof HostileMecha && e instanceof HostileMecha) && e.isAlive() && e.isPickable();
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double d) { return d < 128 * 128; }

	@Override
	public boolean shouldBeSaved() { return false; }
}

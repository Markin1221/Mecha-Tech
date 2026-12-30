package com.markin.mechatech.entity;

import com.markin.mechatech.ModSounds;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Míssil teleguiado: sobe aberto por meio segundo e depois persegue o alvo. Não quebra blocos. */
public class MissileEntity extends Projectile {
	private static final double SPEED = 1.1;
	private LivingEntity target;
	private float damage = 6;

	public MissileEntity(EntityType<? extends MissileEntity> type, Level level) {
		super(type, level);
	}

	public static void launch(ServerLevel level, LivingEntity shooter, LivingEntity target, Vec3 from, Vec3 dir, float damage) {
		MissileEntity m = new MissileEntity(ModEntities.MISSILE, level);
		m.setOwner(shooter);
		m.target = target;
		m.damage = damage;
		m.setPos(from);
		m.setDeltaMovement(dir.normalize().scale(SPEED));
		m.updateRotation();
		level.addFreshEntity(m);
		level.playSound(null, from.x, from.y, from.z, ModSounds.MISSILE, shooter.getSoundSource(), 0.8f, 0.9f + level.getRandom().nextFloat() * 0.3f);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) { }

	@Override
	public void tick() {
		super.tick();
		Vec3 v = getDeltaMovement();
		if (level() instanceof ServerLevel level) {
			if (tickCount > 100) {
				explode(level);
				return;
			}
			if (tickCount > 8 && target != null && target.isAlive()) {
				Vec3 want = target.getBoundingBox().getCenter().subtract(position()).normalize();
				v = v.normalize().add(want.scale(0.35)).normalize().scale(SPEED);
				setDeltaMovement(v);
				needsSync = true;
			}
			HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
			if (hit.getType() != HitResult.Type.MISS) {
				setPos(hit.getLocation());
				if (hit instanceof EntityHitResult e) {
					e.getEntity().invulnerableTime = 0; // salva inteira conta, não só o primeiro míssil
					e.getEntity().hurtServer(level, damageSources().thrown(this, getOwner()), damage);
				}
				explode(level);
				return;
			}
		} else {
			level().addParticle(ParticleTypes.FLAME, getX(), getY(), getZ(), 0, 0, 0);
			level().addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX() - v.x * 0.5, getY() - v.y * 0.5, getZ() - v.z * 0.5, 0, 0.01, 0);
		}
		setPos(position().add(v));
		updateRotation();
	}

	private void explode(ServerLevel level) {
		level.explode(this, getX(), getY(), getZ(), 1.2f, false, Level.ExplosionInteraction.NONE);
		discard();
	}

	@Override
	protected boolean canHitEntity(Entity e) {
		Entity o = getOwner();
		if (e == o || e instanceof MissileEntity || o != null && (e == o.getVehicle() || e.getVehicle() == o)) return false;
		return !(o instanceof HostileMecha && e instanceof HostileMecha) && e.isAlive() && e.isPickable();
	}

	/** Míssil perdido não precisa ser salvo no mundo. */
	@Override
	public boolean shouldBeSaved() { return false; }
}

package com.markin.mechatech.entity;

import com.markin.mechatech.items.ModItems;
import com.markin.mechatech.mecha.MechaData;
import com.markin.mechatech.menu.DismantleMenu;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/** Carcaça de um mecha derrotado. Com a Chave de Desmontagem abre o puzzle; some depois de 10 minutos. */
public class MechaWreck extends Entity {
	private static final EntityDataAccessor<String> PARTS = SynchedEntityData.defineId(MechaWreck.class, EntityDataSerializers.STRING);
	private static final int LIFETIME = 12000;

	private int tier = 1, age;
	/** Quem está desmontando agora (um por vez). */
	public Player user;

	public MechaWreck(EntityType<? extends MechaWreck> type, Level level) {
		super(type, level);
	}

	public MechaData data() { return MechaData.decode(entityData.get(PARTS), 0); }
	public int tier() { return tier; }

	public void setData(MechaData d, int tier) {
		this.tier = tier;
		entityData.set(PARTS, d.encode());
		refreshDimensions();
	}

	/** Tira a peça i; carcaça vazia some. */
	public void takePart(int i) {
		setData(data().withPart(i, MechaData.NONE), tier);
		if (data().parts().stream().noneMatch(MechaData::present)) vanish();
	}

	private void vanish() {
		if (level() instanceof ServerLevel l) l.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.5, getZ(), 20, 0.6, 0.3, 0.6, 0.02);
		discard();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(PARTS, "");
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (PARTS.equals(key)) refreshDimensions();
	}

	@Override
	public EntityDimensions getDimensions(Pose pose) {
		float s = entityData == null || entityData.get(PARTS).isEmpty() ? 1f : data().scale() / 100f;
		return EntityDimensions.scalable(1.8f * s, 0.9f * s);
	}

	@Override
	public void tick() {
		super.tick();
		if (!onGround()) setDeltaMovement(getDeltaMovement().add(0, -0.04, 0));
		move(MoverType.SELF, getDeltaMovement());
		setDeltaMovement(getDeltaMovement().multiply(0.6, 0.98, 0.6));
		if (level().isClientSide()) {
			if (random.nextInt(6) == 0) level().addParticle(ParticleTypes.SMOKE, getRandomX(0.5), getY() + getBbHeight(), getRandomZ(0.5), 0, 0.04, 0);
		} else if (++age > LIFETIME && user == null) {
			vanish();
		}
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
		if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
		if (!player.getItemInHand(hand).is(ModItems.DISMANTLE_KEY)) {
			sp.sendOverlayMessage(Component.translatable("message.mechatech.need_key"));
		} else if (user != null && user != player && user.containerMenu instanceof DismantleMenu) {
			sp.sendOverlayMessage(Component.translatable("message.mechatech.wreck_busy"));
		} else {
			user = player;
			player.openMenu(new SimpleMenuProvider((id, inv, p) -> new DismantleMenu(id, inv, this), Component.translatable("container.mechatech.dismantle")));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		output.store("Mecha", MechaData.CODEC, data());
		output.putInt("Tier", tier);
		output.putInt("Age", age);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		input.read("Mecha", MechaData.CODEC).ifPresent(d -> setData(d, input.getIntOr("Tier", 1)));
		age = input.getIntOr("Age", 0);
	}

	@Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) { return false; }
	@Override public boolean isPickable() { return !isRemoved(); }
}

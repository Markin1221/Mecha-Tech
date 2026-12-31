package com.markin.mechatech.entity;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import com.markin.mechatech.block.entity.PartForgeBlockEntity;
import com.markin.mechatech.ModSounds;
import com.markin.mechatech.mecha.MechaPartData;
import com.markin.mechatech.network.DismantlePayload;
import com.markin.mechatech.items.ModItems;
import com.markin.mechatech.mecha.MechaData;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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

/**
 * Carcaça de um mecha derrotado; some depois de 10 minutos. Com a Chave de Desmontagem o jogador solta os parafusos de uma peça
 * e arranca ela puxando: a parte de apertar botão é do cliente (DismantleClient), aqui ficam o estado e as conferências.
 */
public class MechaWreck extends Entity {
	private static final EntityDataAccessor<String> PARTS = SynchedEntityData.defineId(MechaWreck.class, EntityDataSerializers.STRING);
	/** Parafusos já soltos (4 bits por peça), peça sendo puxada (-1 = nenhuma), por quem e quanto (0..1). */
	private static final EntityDataAccessor<Integer> BOLTS = SynchedEntityData.defineId(MechaWreck.class, EntityDataSerializers.INT), PULLED = SynchedEntityData.defineId(MechaWreck.class, EntityDataSerializers.INT),
		PULLER = SynchedEntityData.defineId(MechaWreck.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> PULL = SynchedEntityData.defineId(MechaWreck.class, EntityDataSerializers.FLOAT);
	private static final int LIFETIME = 12000, MAX_SLIPS = 3;

	private static final EntityDataAccessor<Integer> TIER = SynchedEntityData.defineId(MechaWreck.class, EntityDataSerializers.INT);
	private int age;
	private MechaData cached;
	private String cachedKey;
	/** Escorregões da chave em cada peça: estragam ela, e no terceiro vira sucata. */
	private final int[] slips = new int[6];
	private int lastBolt, pullStart, pullSeen;
	/** Só no cliente: onde cada peça foi desenhada (centro, no mundo) e o puxão deste quadro. */
	public final Vec3[] marks = new Vec3[6];
	public float pullO;
	public Vec3 lastPull = Vec3.ZERO;
	/** Só no cliente: peça que o jogador está olhando. */
	public int target = -1;

	public MechaWreck(EntityType<? extends MechaWreck> type, Level level) {
		super(type, level);
	}

	public MechaData data() {
		String key = entityData.get(PARTS);
		if (!key.equals(cachedKey)) {
			cached = MechaData.decode(key, 0);
			cachedKey = key;
		}
		return cached;
	}
	public int tier() { return entityData.get(TIER); }

	public void setData(MechaData d, int tier) {
		entityData.set(TIER, tier);
		entityData.set(PARTS, d.encode());
		refreshDimensions();
	}

	public int bolts(int part) { return entityData.get(BOLTS) >> part * 4 & 15; }
	public int needed() { return tier() > 2 ? 4 : 3; }
	public int pulled() { return entityData.get(PULLED); }
	public Entity puller() { return level().getEntity(entityData.get(PULLER)); }
	public float pull() { return entityData.get(PULL); }

	/** Dá pra soltar esta peça agora? O torso segura a cabeça, os braços e a mochila: só sai depois deles. */
	public boolean removable(int part) {
		if (part < 0 || part > 5 || !MechaData.present(data().parts().get(part))) return false;
		if (part == 1) for (int i : new int[] {0, 2, 3, 5}) if (MechaData.present(data().parts().get(i))) return false;
		return true;
	}

	private void setBolts(int part, int n) { entityData.set(BOLTS, entityData.get(BOLTS) & ~(15 << part * 4) | n << part * 4); }

	/** Ação do cliente, já conferida a distância e a chave na mão. */
	public void work(ServerPlayer p, int part, int action, float value) {
		if (!removable(part)) return;
		boolean loose = bolts(part) >= needed();
		switch (action) {
			case DismantlePayload.BOLT, DismantlePayload.SLIP -> {
				if (loose || tickCount - lastBolt < 5) return;
				lastBolt = tickCount;
				boolean ok = action == DismantlePayload.BOLT;
				ServerLevel l = (ServerLevel) level();
				l.sendParticles(ok ? ParticleTypes.CRIT : ParticleTypes.LAVA, getX(), getY() + 0.7, getZ(), ok ? 8 : 5, 0.4, 0.3, 0.4, 0.2);
				l.playSound(null, blockPosition(), ok ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, ok ? 0.8f : 0.4f, ok ? 1.3f + bolts(part) * 0.15f : 1.7f);
				if (ok) setBolts(part, bolts(part) + 1);
				else if (++slips[part] >= MAX_SLIPS) give(p, part, false);
			}
			case DismantlePayload.PULL -> {
				Entity other = puller();
				if (!loose || pulled() >= 0 && other != p && other != null && tickCount - pullSeen < 10) return;
				if (pulled() != part || other != p) {
					pullStart = tickCount;
					entityData.set(PULLED, part);
					entityData.set(PULLER, p.getId());
				}
				pullSeen = tickCount;
				entityData.set(PULL, Math.clamp(value, 0, 1));
				if (value >= 1 && tickCount - pullStart >= 10) give(p, part, true);
			}
			default -> { if (puller() == p) letGo(); }
		}
	}

	private void letGo() {
		entityData.set(PULLED, -1);
		entityData.set(PULL, 0f);
	}

	/** A peça sai voando na direção de quem puxou. */
	private void give(ServerPlayer p, int part, boolean intact) {
		MechaPartData d = data().parts().get(part);
		ServerLevel l = (ServerLevel) level();
		// Peça de inimigo vem usada: precisa de conserto na Montadora ou na Estação
		ItemStack s = intact ? PartForgeBlockEntity.createPart(d.def(), d.withWear(Math.min(95, 15 + random.nextInt(20) + slips[part] * 25)), data().extra()) : new ItemStack(ModItems.MECHA_SCRAP, 1 + tier());
		l.playSound(null, blockPosition(), intact ? ModSounds.CLAW : SoundEvents.ITEM_BREAK.value(), SoundSource.PLAYERS, 1.2f, 0.7f);
		l.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.8, getZ(), 24, 0.5, 0.4, 0.5, 0.6);
		Vec3 from = position().add(0, 0.9, 0), to = p.getEyePosition().subtract(from);
		ItemEntity item = new ItemEntity(l, from.x, from.y, from.z, s, to.x * 0.16, 0.22, to.z * 0.16);
		item.setPickUpDelay(8);
		l.addFreshEntity(item);
		for (InteractionHand h : InteractionHand.values()) {
			if (!p.getItemInHand(h).is(ModItems.DISMANTLE_KEY)) continue;
			p.getItemInHand(h).hurtAndBreak(1, p, h == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
			break;
		}
		slips[part] = 0;
		setBolts(part, 0);
		letGo();
		takePart(part);
	}

	/** Tira a peça i; carcaça vazia some. */
	public void takePart(int i) {
		setData(data().withPart(i, MechaData.NONE), tier());
		if (data().parts().stream().noneMatch(MechaData::present)) vanish();
	}

	private void vanish() {
		if (level() instanceof ServerLevel l) l.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 0.5, getZ(), 20, 0.6, 0.3, 0.6, 0.02);
		discard();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(PARTS, "");
		builder.define(TIER, 1);
		builder.define(BOLTS, 0);
		builder.define(PULLED, -1);
		builder.define(PULLER, -1);
		builder.define(PULL, 0f);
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
			pullO = pull();
			if (random.nextInt(6) == 0) level().addParticle(ParticleTypes.SMOKE, getRandomX(0.5), getY() + getBbHeight(), getRandomZ(0.5), 0, 0.04, 0);
		} else {
			if (pulled() >= 0 && tickCount - pullSeen > 10) letGo(); // quem puxava sumiu
			if (++age > LIFETIME && pulled() < 0) vanish();
		}
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
		if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
		if (!player.isHolding(ModItems.DISMANTLE_KEY)) sp.sendOverlayMessage(Component.translatable("message.mechatech.need_key"));
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		output.store("Mecha", MechaData.CODEC, data());
		output.putInt("Tier", tier());
		output.putInt("Age", age);
		output.putInt("Bolts", entityData.get(BOLTS));
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		input.read("Mecha", MechaData.CODEC).ifPresent(d -> setData(d, input.getIntOr("Tier", 1)));
		age = input.getIntOr("Age", 0);
		entityData.set(BOLTS, input.getIntOr("Bolts", 0));
	}

	@Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) { return false; }
	@Override public boolean isPickable() { return !isRemoved(); }
}

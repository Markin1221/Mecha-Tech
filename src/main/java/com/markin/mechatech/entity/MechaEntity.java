package com.markin.mechatech.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import com.markin.mechatech.block.entity.PartForgeBlockEntity;
import com.markin.mechatech.items.ModItems;
import com.markin.mechatech.mecha.MechaData;
import com.markin.mechatech.mecha.MechaLayout;
import com.markin.mechatech.mecha.MechaPartData;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Mecha montado: entidade pilotável. As peças definem tamanho, vida, blindagem, velocidade, pulo, consumo e habilidades.
 * Clique direito = entrar. Agachado = compartimento (mochila de carga). Agachado com chave = empacotar.
 */
public class MechaEntity extends LivingEntity implements MechaLike {
	private static final EntityDataAccessor<String> PARTS = SynchedEntityData.defineId(MechaEntity.class, EntityDataSerializers.STRING);
	private static final EntityDataAccessor<Integer> ENERGY = SynchedEntityData.defineId(MechaEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> COOLDOWN = SynchedEntityData.defineId(MechaEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> COOLDOWN_MAX = SynchedEntityData.defineId(MechaEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> COOLDOWN_B = SynchedEntityData.defineId(MechaEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> COOLDOWN_B_MAX = SynchedEntityData.defineId(MechaEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> SHIELD = SynchedEntityData.defineId(MechaEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(MechaEntity.class, EntityDataSerializers.INT);

	/** Cliente diz se a tecla de pulo está apertada. */
	public static Predicate<Player> JUMP_KEY = Player::isJumping;

	private MechaData cached;
	private String cachedKey = null;
	private MechaLayout layout;
	public final SimpleContainer storage = new SimpleContainer(27);

	// ===== Animação (só no cliente) =====
	private final MechaAnim anim = new MechaAnim();

	public MechaEntity(EntityType<? extends MechaEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return LivingEntity.createLivingAttributes()
			.add(Attributes.MAX_HEALTH, 60)
			.add(Attributes.MOVEMENT_SPEED, 0.15)
			.add(Attributes.STEP_HEIGHT, 1.1)
			.add(Attributes.JUMP_STRENGTH, 0.6)
			.add(Attributes.SAFE_FALL_DISTANCE, 24)
			.add(Attributes.KNOCKBACK_RESISTANCE, 0.9);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(PARTS, "");
		builder.define(ENERGY, 0);
		builder.define(COOLDOWN, 0);
		builder.define(COOLDOWN_MAX, 1);
		builder.define(COOLDOWN_B, 0);
		builder.define(COOLDOWN_B_MAX, 1);
		builder.define(SHIELD, 0);
		builder.define(ACTION, 0);
	}

	// ===== Dados =====
	public MechaData data() {
		if (entityData == null) return MechaData.EMPTY;
		String key = entityData.get(PARTS);
		if (cached == null || !key.equals(cachedKey)) {
			cached = MechaData.decode(key, 0);
			cachedKey = key;
			layout = new MechaLayout(cached);
		}
		return cached.withEnergy(energy());
	}

	public MechaLayout layout() {
		data();
		return layout == null ? layout = new MechaLayout(cached == null ? MechaData.EMPTY : cached) : layout;
	}

	public int energy() { return entityData == null ? 0 : entityData.get(ENERGY); }
	/** slot 0 = 1ª habilidade (botão direito), 1 = 2ª habilidade. */
	public int cooldown(int slot) { return entityData.get(slot == 0 ? COOLDOWN : COOLDOWN_B); }
	public int cooldownMax(int slot) { return entityData.get(slot == 0 ? COOLDOWN_MAX : COOLDOWN_B_MAX); }
	public MechaAnim anim() { return anim; }
	public int shield() { return entityData.get(SHIELD); }

	public void setEnergy(int e) {
		entityData.set(ENERGY, Math.max(0, Math.min(e, data().maxEnergy())));
	}

	public boolean useEnergy(int amount) {
		if (getFirstPassenger() instanceof Player p && p.isCreative()) return true;
		if (energy() < amount) return false;
		setEnergy(energy() - amount);
		return true;
	}

	public void setCooldown(int slot, int ticks) {
		entityData.set(slot == 0 ? COOLDOWN : COOLDOWN_B, ticks);
		entityData.set(slot == 0 ? COOLDOWN_MAX : COOLDOWN_B_MAX, Math.max(1, ticks));
	}

	public void setShield(int ticks) { entityData.set(SHIELD, ticks); }

	/** Avisa os clientes pra tocar a animação de habilidade. */
	public void playAction() { entityData.set(ACTION, entityData.get(ACTION) + 1); }

	public void setData(MechaData d) {
		entityData.set(PARTS, d.encode());
		cached = null;
		entityData.set(ENERGY, d.energy());
		applyStats(true);
		setHealth(Math.max(1, getMaxHealth() * d.extra().health() / 100f));
	}

	/** Muda peças/cores/dono sem mexer na vida. */
	private void update(MechaData d) {
		entityData.set(PARTS, d.encode());
		cached = null;
		applyStats(false);
	}

	/** Conserta desgaste das peças e vida (Estação de Recarga). */
	public void repair(int wear, float hp) {
		if (data().worn()) update(data().wearAll(-wear));
		heal(hp);
	}

	/** Trava: sem dono = qualquer um; com dono = ele, o time dele ou quem está no criativo. */
	public boolean allows(Player p) {
		String owner = data().extra().owner();
		if (owner.isEmpty() || owner.equals(p.getStringUUID()) || p.isCreative()) return true;
		Player o = level().getPlayerByUUID(java.util.UUID.fromString(owner));
		return o != null && o.isAlliedTo(p);
	}

	private void applyStats(boolean heal) {
		MechaData d = data();
		getAttribute(Attributes.MAX_HEALTH).setBaseValue(d.maxHealth());
		getAttribute(Attributes.ARMOR).setBaseValue(Math.min(30, d.armor() / 2.0));
		getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(d.overweight() ? 0.05 : 0.07 + d.speed() * 0.014);
		getAttribute(Attributes.STEP_HEIGHT).setBaseValue(Math.max(1.1, d.height() * 0.4));
		getAttribute(Attributes.JUMP_STRENGTH).setBaseValue(d.jump());
		getAttribute(Attributes.CAMERA_DISTANCE).setBaseValue(2 + d.height() * 1.3); // 3ª pessoa longe o bastante pra ver o mecha
		if (heal) setHealth(getMaxHealth());
		refreshDimensions();
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (PARTS.equals(key)) {
			cached = null;
			refreshDimensions();
		}
	}

	@Override
	protected EntityDimensions getDefaultDimensions(Pose pose) {
		if (entityData == null) return super.getDefaultDimensions(pose);
		MechaLayout l = layout();
		return EntityDimensions.scalable(l.width, l.height).withEyeHeight(l.eyeY);
	}

	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		output.store("Mecha", MechaData.CODEC, data());
		List<ItemStack> list = new ArrayList<>();
		for (int i = 0; i < storage.getContainerSize(); i++) list.add(storage.getItem(i));
		output.store("Storage", ItemStack.OPTIONAL_CODEC.listOf(), list);
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		float hp = getHealth();
		input.read("Mecha", MechaData.CODEC).ifPresent(d -> {
			entityData.set(PARTS, d.encode());
			cached = null;
			entityData.set(ENERGY, d.energy());
			applyStats(false);
		});
		input.read("Storage", ItemStack.OPTIONAL_CODEC.listOf()).ifPresent(list -> {
			for (int i = 0; i < list.size() && i < storage.getContainerSize(); i++) storage.setItem(i, list.get(i));
		});
		setHealth(hp);
	}

	public ItemStack toItem() {
		ItemStack stack = new ItemStack(ModItems.MECHA);
		stack.set(com.markin.mechatech.component.ModComponents.MECHA_DATA,
			data().withExtra(data().extra().withHealth(Math.max(1, Math.round(100 * getHealth() / getMaxHealth())))));
		return stack;
	}

	private void dropStorage(ServerLevel level) {
		for (int i = 0; i < storage.getContainerSize(); i++) {
			ItemStack s = storage.removeItemNoUpdate(i);
			if (!s.isEmpty()) spawnAtLocation(level, s);
		}
	}

	// ===== Interação =====
	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
		ItemStack held = player.getItemInHand(hand);
		if (!allows(player)) {
			if (player instanceof ServerPlayer sp) sp.sendOverlayMessage(Component.translatable("message.mechatech.locked").withColor(0xFF7060));
			return InteractionResult.SUCCESS;
		}
		if (useTool(player, held)) return InteractionResult.SUCCESS;
		if (player.isShiftKeyDown() && held.is(ModItems.WRENCH)) {
			if (level() instanceof ServerLevel sl) {
				ejectPassengers();
				dropStorage(sl);
				ItemStack item = toItem();
				if (!player.getInventory().add(item)) spawnAtLocation(sl, item);
				sl.playSound(null, blockPosition(), SoundEvents.PISTON_CONTRACT, SoundSource.NEUTRAL, 1f, 0.7f);
				discard();
			}
			return InteractionResult.SUCCESS;
		}
		if (player.isShiftKeyDown()) {
			if (data().has("storage_backpack")) {
				if (!level().isClientSide()) {
					player.openMenu(new SimpleMenuProvider((id, inv, p) -> ChestMenu.threeRows(id, inv, storage),
						Component.translatable("container.mechatech.mecha_storage")));
				}
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		}
		if (!isVehicle()) {
			if (!level().isClientSide()) {
				player.setYRot(getYRot());
				player.startRiding(this);
			}
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.PASS;
	}

	/** Corante pinta (agachado = detalhes, com tinta brilhante na outra mão = luzes); célula abastece; trava define o dono. */
	private boolean useTool(Player player, ItemStack held) {
		net.minecraft.world.item.DyeColor dye = held.get(net.minecraft.core.component.DataComponents.DYE);
		if (dye != null) {
			if (level().isClientSide()) return true;
			int layer = player.getOffhandItem().is(net.minecraft.world.item.Items.GLOW_INK_SAC) ? 2 : player.isShiftKeyDown() ? 1 : 0;
			update(data().withExtra(data().extra().paint(layer, dye.getTextureDiffuseColor() & 0xFFFFFF)));
			held.consume(1, player);
			playSound(SoundEvents.DYE_USE, 1f, 1f);
			return true;
		}
		if (held.is(ModItems.ENERGY_CELL)) {
			int n = Math.min(com.markin.mechatech.items.EnergyCellItem.energy(held), data().maxEnergy() - energy());
			if (n <= 0) return false;
			if (level().isClientSide()) return true;
			setEnergy(energy() + n);
			held.set(com.markin.mechatech.component.ModComponents.EXO_ENERGY, com.markin.mechatech.items.EnergyCellItem.energy(held) - n);
			playSound(SoundEvents.BEACON_POWER_SELECT, 0.8f, 1.6f);
			return true;
		}
		if (held.is(ModItems.LOCK_MODULE) && data().extra().owner().isEmpty()) {
			if (level().isClientSide()) return true;
			update(data().withExtra(data().extra().withOwner(player.getStringUUID())));
			held.consume(1, player);
			playSound(SoundEvents.IRON_TRAPDOOR_CLOSE, 1f, 1.4f);
			return true;
		}
		return false;
	}

	@Override
	public LivingEntity getControllingPassenger() {
		return getFirstPassenger() instanceof Player p ? p : null;
	}

	/** Piloto fica com os olhos dentro da cabeça do mecha. */
	@Override
	protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dims, float scale) {
		return new Vec3(0, layout().eyeY - passenger.getEyeHeight(Pose.STANDING) + passenger.getVehicleAttachmentPoint(this).y, -layout().eyeZ).yRot(-yBodyRot * Mth.DEG_TO_RAD);
	}

	@Override
	protected void removePassenger(Entity passenger) {
		super.removePassenger(passenger);
		if (passenger instanceof ServerPlayer sp) MechaAbilities.clearPilot(sp);
	}

	// ===== Pilotagem =====
	@Override
	protected void tickRidden(Player player, Vec3 input) {
		super.tickRidden(player, input);
		float yaw = player.getYRot();
		setYRot(yaw);
		this.yRotO = getYRot();
		// O corpo vira aos poucos (mecha pesado), a cabeça segue a câmera
		this.yBodyRot = Mth.approachDegrees(this.yBodyRot, yaw, 9f);
		this.yHeadRot = yaw;
		if (energy() <= 0) return;
		Vec3 dm = getDeltaMovement();
		if (JUMP_KEY.test(player)) {
			if (onGround()) {
				setDeltaMovement(dm.x, getAttributeValue(Attributes.JUMP_STRENGTH), dm.z);
				this.needsSync = true;
			} else if (data().flies()) {
				setDeltaMovement(dm.x, Math.min(dm.y + 0.09, 0.38), dm.z);
			}
		}
	}

	@Override
	protected Vec3 getRiddenInput(Player player, Vec3 travel) {
		if (energy() <= 0) return Vec3.ZERO;
		float fwd = player.zza;
		if (fwd < 0) fwd *= 0.45f;
		return new Vec3(player.xxa * 0.6f, 0, fwd);
	}

	@Override
	protected float getRiddenSpeed(Player player) {
		return (float) getAttributeValue(Attributes.MOVEMENT_SPEED);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			clientAnim();
			return;
		}
		ServerLevel sl = (ServerLevel) level();
		if (cooldown(0) > 0) entityData.set(COOLDOWN, cooldown(0) - 1);
		if (cooldown(1) > 0) entityData.set(COOLDOWN_B, cooldown(1) - 1);
		// Núcleo e mochila de Éter recarregam sozinhos
		int regen = (data().extra().core() == 2 ? 4 : 0) + (data().has("ether_backpack") ? 8 : 0);
		if (regen > 0 && tickCount % 10 == 0) setEnergy(energy() + regen * 10);
		if (shield() > 0) setShield(shield() - 1);
		if (getFirstPassenger() instanceof ServerPlayer sp) {
			Input in = sp.getLastClientInput();
			boolean moving = in.forward() || in.backward() || in.left() || in.right();
			int use = 0;
			if (moving) use += data().usage();
			if (in.jump() && !onGround() && data().flies()) use += data().usage() * 3;
			if (use > 0 && energy() > 0 && !sp.isCreative()) setEnergy(energy() - use);
			if (tickCount % 10 == 0) MechaAbilities.applyPilot(sp, this);
			if (tickCount % 20 == 0) MechaAbilities.headScan(sp, this, sl);
			if (moving && tickCount % 4 == 0 && data().scale() >= 150) MechaAbilities.trample(sl, this);
		}
	}

	private void clientAnim() {
		anim.tick(this, data().height(), entityData.get(ACTION));
		if (!onGround() && getFirstPassenger() instanceof Player p && JUMP_KEY.test(p) && data().flies() && energy() > 0) {
			MechaLayout l = layout();
			float r = Mth.DEG_TO_RAD * yBodyRot;
			double bx = getX() + Mth.sin(r) * l.packZ, bz = getZ() - Mth.cos(r) * l.packZ;
			for (int s = -1; s <= 1; s += 2) {
				double ox = Mth.cos(r) * s * l.pack * 0.3, oz = Mth.sin(r) * s * l.pack * 0.3;
				level().addParticle(ParticleTypes.FLAME, bx + ox, getY() + l.packY - l.pack * 0.35, bz + oz, 0, -0.3, 0);
				level().addParticle(ParticleTypes.SMOKE, bx + ox, getY() + l.packY - l.pack * 0.35 - 0.2, bz + oz, 0, -0.1, 0);
			}
		}
	}

	// ===== Dano / morte =====
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		if (source.getEntity() != null && hasPassenger(source.getEntity())) return false;
		if (shield() > 0) {
			amount *= 0.25f;
			level.playSound(null, blockPosition(), SoundEvents.SHIELD_BLOCK.value(), SoundSource.NEUTRAL, 1f, 0.7f);
		}
		if (!super.hurtServer(level, source, amount)) return false;
		// O golpe também desgasta uma peça; a 100% ela para de funcionar
		int i = random.nextInt(6);
		MechaPartData part = data().parts().get(i);
		if (isAlive() && MechaData.present(part) && !part.broken()) {
			MechaPartData hit = part.withWear(part.wear() + Math.max(1, Math.round(amount * 120 / getMaxHealth())));
			update(data().withPart(i, hit));
			if (hit.broken()) {
				level.playSound(null, blockPosition(), SoundEvents.ITEM_BREAK.value(), SoundSource.NEUTRAL, 1.5f, 0.6f);
				if (getFirstPassenger() instanceof ServerPlayer sp) sp.sendSystemMessage(Component.translatable("message.mechatech.part_broken",
					Component.translatable("part.mechatech." + part.variant())).withColor(0xFF7060));
			}
		}
		return true;
	}

	@Override
	public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
		if (distance > 3 && level() instanceof ServerLevel sl) {
			sl.playSound(null, blockPosition(), SoundEvents.IRON_GOLEM_STEP, SoundSource.NEUTRAL, 1.5f, 0.5f);
			if (data().scale() >= 150) MechaAbilities.shockwave(sl, this, data().height() * 0.7, 6 + data().power() * 0.4f);
		}
		return super.causeFallDamage(distance, multiplier * 0.25f, source);
	}

	@Override
	protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {
		dropStorage(level);
		for (MechaPartData p : data().parts()) {
			if (MechaData.present(p)) spawnAtLocation(level, p.broken() ? new ItemStack(ModItems.MECHA_SCRAP, 2)
				: PartForgeBlockEntity.createPart(p.def(), p, data().extra()));
		}
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState state) {
		playSound(SoundEvents.IRON_GOLEM_STEP, 0.8f, 0.6f);
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.IRON_GOLEM_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.IRON_GOLEM_DEATH;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean isPickable() {
		return isAlive();
	}

	@Override
	public HumanoidArm getMainArm() {
		return HumanoidArm.RIGHT;
	}
}

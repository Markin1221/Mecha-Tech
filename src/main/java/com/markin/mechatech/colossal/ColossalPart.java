package com.markin.mechatech.colossal;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;

/** Caixa de acerto de um osso do colossal: segue a pose do dono e repassa dano e clique pra ele. Não é salva no mundo. */
public class ColossalPart extends Entity {
	private static final EntityDataAccessor<Integer> OWNER = SynchedEntityData.defineId(ColossalPart.class, EntityDataSerializers.INT), INDEX = SynchedEntityData.defineId(ColossalPart.class, EntityDataSerializers.INT);

	/** Lista guardada no mundo (mixin em Level): o jogo só acha entidade cujo centro está perto da área procurada, e estas caixas são grandes. */
	public interface Holder { List<ColossalPart> mechatech$parts(); }

	private Vec3 half;

	public ColossalPart(EntityType<? extends ColossalPart> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(OWNER, -1);
		builder.define(INDEX, 0);
	}

	void attach(ColossalEntity owner, int index) {
		entityData.set(OWNER, owner.getId());
		entityData.set(INDEX, index);
	}

	public ColossalEntity owner() { return level().getEntity(entityData.get(OWNER)) instanceof ColossalEntity c && !c.isRemoved() ? c : null; }
	public ColossalRig.Hit hit() { return ColossalEntity.RIG.hits.get(entityData.get(INDEX)); }

	/** Vai pra onde o osso está, com a caixa reta que cobre a peça girada. */
	void follow(ColossalEntity owner) {
		ColossalRig.Hit h = hit();
		Matrix4f m = new Matrix4f().rotateY((180 - owner.yBodyRot) * net.minecraft.util.Mth.DEG_TO_RAD).mul(owner.bones(1)[h.bone()]);
		Vector3f s = h.half();
		float u = ColossalEntity.RIG.unit;
		half = new Vec3(Math.abs(m.m00()) * s.x + Math.abs(m.m10()) * s.y + Math.abs(m.m20()) * s.z, Math.abs(m.m01()) * s.x + Math.abs(m.m11()) * s.y + Math.abs(m.m21()) * s.z,
			Math.abs(m.m02()) * s.x + Math.abs(m.m12()) * s.y + Math.abs(m.m22()) * s.z).scale(u);
		setPos(owner.point(h.bone(), h.center()));
	}

	@Override
	protected AABB makeBoundingBox(Vec3 at) { return half == null ? super.makeBoundingBox(at) : new AABB(at.subtract(half), at.add(half)); }

	@Override
	public void tick() {
		List<ColossalPart> all = ((Holder) level()).mechatech$parts();
		if (!all.contains(this)) all.add(this);
		ColossalEntity owner = owner();
		if (level().isClientSide()) {
			setOldPosAndRot();
			if (owner != null) follow(owner);
		} else if (owner == null || !owner.isAlive()) discard();
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		ColossalEntity owner = owner();
		return owner != null && owner.hurtPart(level, hit().part(), source, amount);
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
		ColossalEntity owner = owner();
		return owner == null ? InteractionResult.PASS : owner.board(player, hit().part());
	}

	/** Conta como parte do veículo: o tripulante não acerta o próprio mecha. */
	@Override
	public Entity getRootVehicle() {
		ColossalEntity owner = owner();
		return owner == null ? this : owner;
	}

	@Override public boolean isPickable() { return true; }
	@Override public boolean shouldBeSaved() { return false; }
	@Override public boolean isPushedByFluid() { return false; }
	@Override protected void readAdditionalSaveData(ValueInput input) { }
	@Override protected void addAdditionalSaveData(ValueOutput output) { }
}

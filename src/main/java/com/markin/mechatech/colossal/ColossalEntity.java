package com.markin.mechatech.colossal;

import com.markin.mechatech.ModSounds;
import com.markin.mechatech.entity.MechaAnim;
import com.markin.mechatech.colossal.ColossalLimb.Act;
import com.markin.mechatech.entity.MechaEntity;
import com.markin.mechatech.entity.PlasmaEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Mecha colossal (30 blocos). Esta entidade é só o ponto no chão entre os pés: quem leva tiro são as {@link ColossalPart}, presas aos ossos.
 * Só os pés sentem o terreno; o resto do corpo atravessa árvores e tetos.
 */
public class ColossalEntity extends LivingEntity {
	public static final ColossalRig RIG = ColossalRig.BALUARTE;
	private static final int HEAD = RIG.bone("head"), TORSO = RIG.bone("torso");
	/** Degrau mais alto que ele sobe andando, meia largura dos pés e ticks agachado antes de saltar. */
	private static final double STEP = 6, FOOT = 3;
	private static final int CROUCH = 10, DEATH = 70;

	@SuppressWarnings("unchecked")
	private static final EntityDataAccessor<Float>[] HEALTH = new EntityDataAccessor[RIG.parts.size()];
	static {
		for (int i = 0; i < HEALTH.length; i++) HEALTH[i] = SynchedEntityData.defineId(ColossalEntity.class, EntityDataSerializers.FLOAT);
	}
	/** Quem está em cada posto (id da entidade, -1 = vago). */
	@SuppressWarnings("unchecked")
	private static final EntityDataAccessor<Integer>[] SEATS = new EntityDataAccessor[RIG.seats.size()];
	static {
		for (int i = 0; i < SEATS.length; i++) SEATS[i] = SynchedEntityData.defineId(ColossalEntity.class, EntityDataSerializers.INT);
	}
	/** Por membro: botão segurado, golpe (contador * 8 + qual), força dele e recarga da função. */
	@SuppressWarnings("unchecked")
	private static final EntityDataAccessor<Integer>[] BUTTON = new EntityDataAccessor[4], ACT = new EntityDataAccessor[4], COOLDOWN = new EntityDataAccessor[4];
	@SuppressWarnings("unchecked")
	private static final EntityDataAccessor<Float>[] POWER = new EntityDataAccessor[4];
	static {
		for (int i = 0; i < 4; i++) {
			BUTTON[i] = SynchedEntityData.defineId(ColossalEntity.class, EntityDataSerializers.INT);
			ACT[i] = SynchedEntityData.defineId(ColossalEntity.class, EntityDataSerializers.INT);
			COOLDOWN[i] = SynchedEntityData.defineId(ColossalEntity.class, EntityDataSerializers.INT);
			POWER[i] = SynchedEntityData.defineId(ColossalEntity.class, EntityDataSerializers.FLOAT);
		}
	}
	/** Partes fora de combate (um bit cada): voltam quando o reparo passa de {@link #REVIVE} da vida. */
	private static final EntityDataAccessor<Integer> DISABLED = SynchedEntityData.defineId(ColossalEntity.class, EntityDataSerializers.INT);
	/** O que a cabeça comanda nos postos vagos (índice em {@link #GROUPS}) e quem está consertando a própria parte (bit por posto). */
	private static final EntityDataAccessor<Integer> SELECT = SynchedEntityData.defineId(ColossalEntity.class, EntityDataSerializers.INT), REPAIR = SynchedEntityData.defineId(ColossalEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> ENERGY = SynchedEntityData.defineId(ColossalEntity.class, EntityDataSerializers.FLOAT);
	public static final float MAX_ENERGY = 1000, REVIVE = 0.25f;
	/** Opções da cabeça: cada membro sozinho, os dois braços juntos e as duas pernas juntas. */
	public static final int[][] GROUPS = {{0}, {1}, {0, 1}, {2}, {3}, {2, 3}};
	/** Um bit por posto: o piloto está na câmera do mecha inteiro (a mira sai do meio do corpo). */
	private static final EntityDataAccessor<Integer> FAR = SynchedEntityData.defineId(ColossalEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> JUMPS = SynchedEntityData.defineId(ColossalEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Float> PHASE = SynchedEntityData.defineId(ColossalEntity.class, EntityDataSerializers.FLOAT);

	private final List<ColossalPart> parts = new ArrayList<>();
	/** Dano já contado em cada parte nos últimos ticks (igual à invencibilidade curta do jogo). */
	private final float[] taken = new float[HEALTH.length];
	private final int[] takenAt = new int[HEALTH.length];
	/** Explosão acerta várias partes de uma vez: só a mais atingida paga. */
	private DamageSource lastSource;
	private int lastSourceTick;
	private float lastSourceDamage;

	/** Braço direito, braço esquerdo, perna direita, perna esquerda. */
	public final ColossalLimb[] limbs = {new ColossalLimb(0, "arm_R"), new ColossalLimb(1, "arm_L"), new ColossalLimb(2, "leg_R"), new ColossalLimb(3, "leg_L")};
	/** Blocos esperando pra quebrar (só com a regra colossal_griefing), poucos por tick. */
	/** Só no servidor: último golpe de cada membro e quando saiu (pra juntar os combinados). */
	private final Act[] lastAct = {Act.NONE, Act.NONE, Act.NONE, Act.NONE};
	private final int[] firedAt = {-99, -99, -99, -99};
	/** Salto dos propulsores: impulso (0 = pulo comum) e se é o combinado que cai como meteoro. */
	private float leap;
	private boolean quake;
	private final java.util.ArrayDeque<BlockPos> rubble = new java.util.ArrayDeque<>();

	/** Efeitos dos membros no cliente. */
	public interface Fx { void limb(ColossalEntity e, ColossalLimb l); }
	public static Fx FX;

	// ===== Movimento, calculado igual nos dois lados =====
	private double phase, phaseO, drift;
	private float walk, walkO, air, airO, power, powerO, bodyO;
	private int crouch, airTicks, landed = 1000, seenJumps = -1;
	/** Só no cliente: ticks piscando depois de levar dano, por parte. */
	public final int[] flash = new int[HEALTH.length];
	/** Posição no tick passado: no servidor o mecha pilotado anda entre um tick e outro, xo já vem igual a x. */
	private double lastX, lastZ;
	private Matrix4f[] now;
	private int nowTick = -1;

	public ColossalEntity(EntityType<? extends ColossalEntity> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return LivingEntity.createLivingAttributes().add(Attributes.MAX_HEALTH, 100).add(Attributes.MOVEMENT_SPEED, 0.36).add(Attributes.JUMP_STRENGTH, 1.35)
			.add(Attributes.KNOCKBACK_RESISTANCE, 1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		for (int i = 0; i < HEALTH.length; i++) builder.define(HEALTH[i], RIG.health.get(i));
		for (EntityDataAccessor<Integer> s : SEATS) builder.define(s, -1);
		for (int i = 0; i < 4; i++) {
			builder.define(BUTTON[i], 0);
			builder.define(ACT[i], 0);
			builder.define(COOLDOWN[i], 0);
			builder.define(POWER[i], 0f);
		}
		builder.define(DISABLED, 0);
		builder.define(SELECT, 0);
		builder.define(REPAIR, 0);
		builder.define(ENERGY, MAX_ENERGY);
		builder.define(FAR, 0);
		builder.define(JUMPS, 0);
		builder.define(PHASE, 0f);
	}

	public float partHealth(int part) { return entityData.get(HEALTH[part]); }
	public boolean broken(int part) { return (entityData.get(DISABLED) >> part & 1) == 1; }
	public float energy() { return entityData.get(ENERGY); }
	public int cooldown(ColossalLimb l) { return entityData.get(COOLDOWN[l.index]); }

	// ===== Pose =====
	/** Pose do momento: servidor e cliente chegam na mesma. */
	public Matrix4f[] bones(float pt) {
		if (pt == 1 && nowTick == tickCount) return now;
		double time = (level().getGameTime() + (double) pt) / 20;
		float w = Mth.lerp(pt, walkO, walk), a = Mth.lerp(pt, airO, air), on = Mth.lerp(pt, powerO, power), land = (landed - 1 + pt) / 20, down = (crouch - 1 + pt) / 20;
		ColossalRig.Pose p = RIG.new Pose().blend("idle", time, 1).blend("walk", Mth.lerp(pt, phaseO, phase), w);
		if (crouch > 0) p.blend("crouch", down, down * 8);
		p.blend("fall", time, a);
		float length = RIG.length("land");
		if (land < length) p.blend("land", land, Math.min(1, land * 8 + 0.3f) * Math.min(1, (length - land) * 4) * (1 - w * 0.6f));
		p.blend("dive", time, quake ? a : 0);
		float r = Mth.lerp(pt, limbs[0].armedO, limbs[0].armed), l = Mth.lerp(pt, limbs[1].armedO, limbs[1].armed), legs = Math.max(limbs[2].weight(pt), limbs[3].weight(pt));
		limbs[2].poseLeg(p, w, r, l, pt);
		limbs[3].poseLeg(p, w, r, l, pt);
		limbs[0].poseArm(p, time, (1 - w) * (1 - legs) * (1 - a), l, pt);
		limbs[1].poseArm(p, time, (1 - w) * (1 - legs) * (1 - a), r, pt);
		p.scope(1, 1, 1, 1);
		p.blend("off", 0, 1 - on * on * (3 - 2 * on));
		float yaw = -Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(pt, yHeadRotO, yHeadRot) - bodyRot(pt)), -70, 70) * on, pitch = -Mth.clamp(Mth.lerp(pt, xRotO, getXRot()), -35, 35) * on;
		p.turn(TORSO, pitch * 0.15f, yaw * 0.35f, 0).turn(HEAD, pitch * 0.7f, yaw * 0.65f, 0);
		Matrix4f[] m = p.matrices();
		if (pt == 1) {
			now = m;
			nowTick = tickCount;
		}
		return m;
	}

	public float bodyRot(float pt) { return Mth.rotLerp(pt, bodyO, yBodyRot); }

	/** Ponto preso a um osso (medidas do modelo) no mundo, no fim deste tick. */
	public Vec3 point(int bone, Vector3f local) { return point(bone, local, 1); }

	public Vec3 point(int bone, Vector3f local, float pt) {
		Vector3f v = bones(pt)[bone].transformPosition(new Vector3f(local)).mul(RIG.unit).rotateY((180 - bodyRot(pt)) * Mth.DEG_TO_RAD);
		return (pt == 1 ? position() : getPosition(pt)).add(v.x, v.y, v.z);
	}

	/** Olho do piloto do posto. */
	public Vec3 eye(int seat, float pt) { return point(RIG.seats.get(seat).bone(), RIG.seats.get(seat).eye(), pt); }

	// ===== Postos =====
	public Player pilot(int seat) {
		int id = entityData.get(SEATS[seat]);
		for (Entity e : getPassengers()) if (e.getId() == id && e instanceof Player p) return p;
		return null;
	}

	public int seatOf(Entity e) {
		for (int i = 0; i < SEATS.length; i++) if (entityData.get(SEATS[i]) == e.getId()) return i;
		return -1;
	}

	/** Quem comanda o membro: o piloto dele ou, com o posto vago, a cabeça (se ela estiver com ele selecionado). */
	public Player pilotOf(ColossalLimb l) {
		Player p = pilot(l.seat);
		if (p != null) return p;
		for (int i : group()) if (i == l.index) return pilot(0);
		return null;
	}

	/** Membros que a cabeça comanda agora (vazio se todos têm piloto). */
	public int[] group() {
		for (int k = 0; k < GROUPS.length; k++) {
			int[] g = GROUPS[(entityData.get(SELECT) + k) % GROUPS.length];
			if (java.util.Arrays.stream(g).allMatch(i -> pilot(limbs[i].seat) == null)) return g;
		}
		return new int[0];
	}

	void nextGroup(Player p) {
		if (p != pilot(0)) return;
		int[] now = group();
		for (int k = 1; k <= GROUPS.length; k++) {
			int s = (entityData.get(SELECT) + k) % GROUPS.length;
			entityData.set(SELECT, s);
			if (group() == GROUPS[s] && group() != now) break;
		}
		for (ColossalLimb l : limbs) if (pilot(l.seat) == null) entityData.set(BUTTON[l.index], 0);
	}

	private void seat(Player p, int seat) {
		int old = seatOf(p);
		if (old >= 0) entityData.set(SEATS[old], -1);
		entityData.set(SEATS[seat], p.getId());
		view(p, true);
		entityData.set(REPAIR, 0);
		for (ColossalLimb l : limbs) if (old == l.seat || seat == l.seat || old == 0) entityData.set(BUTTON[l.index], 0);
	}

	/** Passa pro próximo posto livre. */
	void nextSeat(Player p) {
		int now = seatOf(p);
		for (int i = 1; i < SEATS.length && now >= 0; i++) {
			int s = (now + i) % SEATS.length;
			if (pilot(s) != null) continue;
			seat(p, s);
			playSound(ModSounds.READY, 1f, 1.4f);
			return;
		}
	}

	void view(Player p, boolean far) {
		int s = seatOf(p);
		if (s >= 0) entityData.set(FAR, far ? entityData.get(FAR) | 1 << s : entityData.get(FAR) & ~(1 << s));
	}

	// ===== Golpes =====
	private static int cost(String skill) {
		return switch (skill) { case "plasma" -> 160; case "stomp" -> 180; case "thrust" -> 200; default -> 0; };
	}

	/** Piloto apertou: 1 = golpe (esquerdo), 2 = função da parte (direito). */
	void press(Player p, int button) {
		if (power < 0.9f || !isAlive()) return;
		for (ColossalLimb l : limbs) {
			if (pilotOf(l) != p || broken(l.part) || l.busy() || entityData.get(BUTTON[l.index]) != 0) continue;
			if (l.leg && (!onGround() || crouch > 0 || landed < 12)) continue;
			ColossalLimb twin = limbs[l.index ^ 1];
			// As duas pernas não chutam ao mesmo tempo
			if (l.leg && button == ColossalLimb.ATTACK && (twin.busy() || entityData.get(BUTTON[twin.index]) == ColossalLimb.ATTACK)) continue;
			if (button == ColossalLimb.SKILL && (cooldown(l) > 0 || energy() < Math.max(60, cost(l.skill)))) continue;
			entityData.set(BUTTON[l.index], button);
		}
	}

	void release(Player p, int button) {
		for (ColossalLimb l : limbs) {
			if (pilotOf(l) != p || entityData.get(BUTTON[l.index]) != button) continue;
			entityData.set(BUTTON[l.index], 0);
			fire(l, button, Mth.clamp((l.charging - 6) / (float) (ColossalLimb.FULL - 6), 0, 1));
		}
	}

	private void fire(ColossalLimb l, int button, float power) {
		ColossalLimb twin = limbs[l.index ^ 1];
		if (button == ColossalLimb.ATTACK) {
			playSound(ModSounds.JET, 3f, 0.55f + 0.2f * random.nextFloat());
			if (l.leg) {
				act(l, Act.KICK, power);
				return;
			}
			// Dois socos quase juntos viram um golpe duplo
			if (lastAct[twin.index] == Act.PUNCH && tickCount - firedAt[twin.index] <= 6) {
				float both = Math.max(power, entityData.get(POWER[twin.index]));
				act(l, Act.DOUBLE, both);
				act(twin, Act.DOUBLE, both);
			} else act(l, Act.PUNCH, power);
			return;
		}
		if (l.skill.equals("shield")) {
			entityData.set(COOLDOWN[l.index], 30);
			return;
		}
		entityData.set(ENERGY, energy() - cost(l.skill));
		entityData.set(COOLDOWN[l.index], switch (l.skill) { case "plasma" -> 40; case "stomp" -> 80; default -> 100; });
		if (l.skill.equals("plasma")) {
			act(l, Act.CANNON, power);
			return;
		}
		// As duas funções de perna juntas: salta alto e cai como um meteoro
		if ((lastAct[twin.index] == Act.STOMP || lastAct[twin.index] == Act.LEAP) && tickCount - firedAt[twin.index] <= 8 && onGround()) {
			act(l, Act.LEAP, 2 + Math.max(power, entityData.get(POWER[twin.index]) % 2));
			act(twin, Act.LEAP, entityData.get(POWER[l.index]));
			playSound(ModSounds.OVERDRIVE, 4f, 0.7f);
		} else act(l, l.skill.equals("stomp") ? Act.STOMP : Act.LEAP, power);
	}

	private void act(ColossalLimb l, Act a, float power) {
		lastAct[l.index] = a;
		firedAt[l.index] = tickCount;
		entityData.set(POWER[l.index], power);
		entityData.set(ACT[l.index], (entityData.get(ACT[l.index]) / 8 + 1) * 8 + a.ordinal());
	}

	void repair(Player p, boolean on) {
		int s = seatOf(p);
		if (s >= 0) entityData.set(REPAIR, on ? entityData.get(REPAIR) | 1 << s : entityData.get(REPAIR) & ~(1 << s));
	}

	public boolean repairing(int seat) { return (entityData.get(REPAIR) >> seat & 1) == 1; }

	private void tickLimbs() {
		if (level() instanceof ServerLevel) {
			entityData.set(ENERGY, Math.min(MAX_ENERGY, energy() + (broken(RIG.part("torso")) ? 0 : 1.5f)));
			for (int s = 0; s < SEATS.length; s++) {
				int part = RIG.seats.get(s).part();
				if (!repairing(s) || pilot(s) == null || energy() < 2 || partHealth(part) >= RIG.health.get(part)) continue;
				entityData.set(ENERGY, energy() - 2.5f);
				entityData.set(HEALTH[part], Math.min(RIG.health.get(part), partHealth(part) + RIG.health.get(part) * 0.0025f));
				if (broken(part) && partHealth(part) >= RIG.health.get(part) * REVIVE) {
					entityData.set(DISABLED, entityData.get(DISABLED) & ~(1 << part));
					playSound(ModSounds.READY, 2f, 0.8f);
				} else if (tickCount % 12 == 0) sound((ServerLevel) level(), eye(s, 1), ModSounds.WELD, 1f, 0.9f + 0.2f * random.nextFloat());
			}
		}
		for (ColossalLimb l : limbs) {
			Player p = pilotOf(l);
			if (level() instanceof ServerLevel) {
				if (entityData.get(COOLDOWN[l.index]) > 0) entityData.set(COOLDOWN[l.index], entityData.get(COOLDOWN[l.index]) - 1);
				if (l.blocking()) entityData.set(ENERGY, energy() - 4);
				if (entityData.get(BUTTON[l.index]) != 0 && (p == null || broken(l.part) || !isAlive() || l.blocking() && energy() < 5)) entityData.set(BUTTON[l.index], 0);
			}
			aim(l, p);
			int seq = entityData.get(ACT[l.index]);
			if (l.seen < 0) l.seen = seq;
			if (l.seen != seq) {
				l.seen = seq;
				l.start(Act.values()[seq % 8], entityData.get(POWER[l.index]));
				if (l.act == Act.LEAP && onGround()) {
					if (crouch == 0) crouch = 1;
					quake = l.power >= 2;
					leap = l.power % 2 + 1;
				}
			}
		}
		nowTick = -1; // a pose mudou
		for (ColossalLimb l : limbs) {
			if (level() instanceof ServerLevel sl) {
				if (l.busy()) strike(sl, l);
			} else if (FX != null) FX.limb(this, l);
		}
		if (!(level() instanceof ServerLevel sl)) return;
		for (int i = 0; i < 40 && !rubble.isEmpty(); i++) sl.destroyBlock(rubble.poll(), false, this);
	}

	private void aim(ColossalLimb l, Player p) {
		float yaw = 0, pitch = 0;
		if (p != null && (l.leg || l.armed > 0.05f)) {
			// O golpe vai pro ponto onde a mira cruza o alcance dele, não paralelo a ela: assim acerta nas 3 câmeras
			int s = Math.max(0, seatOf(p));
			Vec3 look = Vec3.directionFromRotation(p.getXRot(), p.getYHeadRot()), joint = point(RIG.bone((l.leg ? "leg_up" : "arm_up") + l.side), new Vector3f());
			Vec3 from = (entityData.get(FAR) >> s & 1) == 1 ? position().add(0, 19, 0) : s == 0 ? eye(0, 1) : joint;
			Vec3 to = from.add(look.scale(l.button == ColossalLimb.SKILL || l.act == Act.CANNON ? 60 : 18)).subtract(joint);
			yaw = Mth.wrapDegrees((float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90 - yBodyRot);
			pitch = (float) (-Mth.atan2(to.y, to.horizontalDistance()) * Mth.RAD_TO_DEG);
		}
		l.tick(pilot(l.seat) != null, entityData.get(BUTTON[l.index]), yaw, pitch);
	}

	/** Cliente: o servidor avisou que o golpe acertou. */
	public void stall(int limb) { if (limb >= 0 && limb < 4) limbs[limb].stall = 3; }

	/** Ponta do membro: punho ou sola. */
	public Vec3 tip(ColossalLimb l, float pt) { return point(l.tip, l.leg ? RIG.sole : RIG.fist, pt); }

	private DamageSource source(ServerLevel level, Player by) { return by != null ? level.damageSources().playerAttack(by) : level.damageSources().mobAttack(this); }

	/** Servidor: o golpe deste membro neste tick. Sozinho, pela cabeça, tudo sai com 60% da força. */
	private void strike(ServerLevel level, ColossalLimb l) {
		float crew = pilot(l.seat) != null ? 1 : 0.6f;
		Player by = pilotOf(l);
		switch (l.act) {
			case CANNON -> {
				if (l.time != l.act.from) return;
				Vec3 from = tip(l, 1), look = by == null ? Vec3.directionFromRotation(0, yBodyRot) : Vec3.directionFromRotation(by.getXRot(), by.getYHeadRot());
				Vec3 eye = by != null && (entityData.get(FAR) >> Math.max(0, seatOf(by)) & 1) == 1 ? position().add(0, 19, 0) : by == null ? from : by.getEyePosition();
				// O tiro converge pra onde a mira encosta, já que sai da mão e não do olho
				Vec3 far = level.clip(new ClipContext(eye, eye.add(look.scale(120)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getLocation();
				EntityHitResult seen = ProjectileUtil.getEntityHitResult(level, this, eye, far, new AABB(eye, far).inflate(1), e -> e.isAlive() && e.isPickable() && !isCrew(e) && !(e instanceof ColossalPart p && p.owner() == this), 0.5f);
				Vec3 dir = (seen != null ? seen.getLocation() : far).subtract(from).normalize();
				PlasmaEntity.launch(level, by == null ? this : by, from.add(dir.scale(2)), dir.scale(2.2), 0x58E6FF, 0.9f + 0.8f * l.power, (30 + 45 * l.power) * crew, 3 + 3 * l.power);
				sound(level, from, ModSounds.PLASMA_BIG, 4f, 0.7f);
			}
			case STOMP -> {
				if (l.time == l.act.from) blast(level, l, tip(l, 1), 7 + 5 * l.power, (28 + 32 * l.power) * crew, by);
			}
			case PUNCH, DOUBLE, KICK -> sweep(level, l, crew, by);
			default -> { }
		}
	}

	/** O que a ponta atravessou desde o tick passado leva o golpe, uma vez só. */
	private void sweep(ServerLevel level, ColossalLimb l, float crew, Player by) {
		boolean both = l.act == Act.DOUBLE;
		if (both && l.index == 1) return; // os dois punhos contam como um golpe, no braço direito
		Vec3 now = both ? tip(l, 1).lerp(tip(limbs[1], 1), 0.5) : tip(l, 1), last = l.last == null ? now : l.last;
		l.last = now;
		if (l.time < l.act.from || l.time > l.act.to) return;
		float damage = (l.leg ? 42 : both ? 95 : 34) * (1 + 1.4f * l.power) * crew, push = (l.leg ? 2 : 1.2f) + l.power;
		double wide = both ? 3.6 : 1.9;
		Vec3 dir = now.subtract(last).lengthSqr() < 0.01 ? Vec3.directionFromRotation(0, yBodyRot) : now.subtract(last).normalize();
		boolean landed = false;
		for (Entity e : level.getEntities(this, new AABB(last, now).inflate(wide + 0.3), e -> e.isAlive() && e.isPickable() && !isCrew(e))) {
			Entity target = e instanceof ColossalPart p && p.owner() != null ? p.owner() : e;
			AABB box = e.getBoundingBox().inflate(wide);
			if (box.clip(last, now).isEmpty() && !box.contains(now) || !l.hit.add(target)) continue;
			e.invulnerableTime = 0;
			if (!e.hurtServer(level, source(level, by), damage)) continue;
			e.setDeltaMovement(dir.x * push, (l.leg ? 0.8 : 0.45) + 0.3 * l.power, dir.z * push);
			e.hurtMarked = true;
			landed = true;
		}
		if (landed) {
			l.stall = 3;
			if (both) limbs[1].stall = 3;
			ColossalFxPayload.send(this, ColossalFxPayload.HIT, l.index, now, dir, l.power + (both ? 1.2f : l.leg ? 0.4f : 0));
		}
		if (l.ground || l.leg) return;
		BlockPos at = BlockPos.containing(now.add(dir.scale(1.2)));
		boolean solid = false;
		for (BlockPos q : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, 0, 1))) solid |= !level.getBlockState(q).getCollisionShape(level, q).isEmpty();
		if (!solid) return;
		l.ground = true;
		l.stall = 3;
		blast(level, l, now, 4.5 + 3 * l.power, damage * 0.5f, by);
	}

	/** Pancada no chão: onda que pega quem está de pé perto (pulando, escapa). */
	private void blast(ServerLevel level, ColossalLimb l, Vec3 at, double r, float damage, Player by) {
		ColossalFxPayload.send(this, ColossalFxPayload.GROUND, l == null ? -1 : l.index, at, new Vec3(0, -1, 0), (float) r);
		for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, r * 2, 6, r * 2), e -> !isCrew(e) && e.isAlive() && e.onGround() && e.distanceToSqr(at) < r * r)) {
			if (l != null && !l.hit.add(e) || !e.hurtServer(level, source(level, by), damage)) continue;
			Vec3 out = e.position().subtract(at).multiply(1, 0, 1).normalize();
			e.setDeltaMovement(out.x * 0.9, 0.6, out.z * 0.9);
			e.hurtMarked = true;
		}
		if (!level.getGameRules().get(ColossalEntities.GRIEFING)) return;
		BlockPos c = BlockPos.containing(at.subtract(0, 1.2, 0));
		int size = Mth.clamp((int) Math.round(r * 0.4), 2, 5);
		for (BlockPos q : BlockPos.betweenClosed(c.offset(-size, -size, -size), c.offset(size, size, size))) {
			BlockState s = level.getBlockState(q);
			float hard = s.getDestroySpeed(level, q);
			if (!s.isAir() && q.distSqr(c) <= size * size + 1 && hard >= 0 && hard < 30 && !s.hasBlockEntity() && rubble.size() < 400) rubble.add(q.immutable());
		}
	}

	// ===== Tick =====
	@Override
	public void tick() {
		bodyO = yBodyRot;
		super.tick();
		motion();
		tickLimbs();
		if (level() instanceof ServerLevel sl) {
			parts.removeIf(Entity::isRemoved);
			if (parts.isEmpty() && isAlive()) for (int i = 0; i < RIG.hits.size(); i++) {
				ColossalPart p = new ColossalPart(ColossalEntities.PART, sl);
				p.attach(this, i);
				p.follow(this);
				if (sl.addFreshEntity(p)) parts.add(p);
			}
			parts.forEach(p -> p.follow(this));
			if (tickCount % 10 == 0) entityData.set(PHASE, (float) (phase - Math.floor(phase)));
		} else damageFx();
	}

	/** Relógio do corpo: passos pela distância andada, agachar, ar, pouso e ligar/desligar. */
	private void motion() {
		phaseO = phase; walkO = walk; airO = air; powerO = power;
		if (seenJumps < 0) {
			lastX = getX();
			lastZ = getZ();
		}
		double dx = getX() - lastX, dz = getZ() - lastZ, dist = Math.sqrt(dx * dx + dz * dz), rad = yBodyRot * Mth.DEG_TO_RAD;
		lastX = getX();
		lastZ = getZ();
		double turn = Math.abs(Mth.wrapDegrees(yBodyRot - bodyO)) * Mth.DEG_TO_RAD * 3.5, way = Math.max(dist, turn); // girar no lugar também é dar passo
		boolean back = dx * -Math.sin(rad) + dz * Math.cos(rad) < -0.01;
		phase += way / (RIG.stride * RIG.unit) * (back ? -1 : 1);
		if (level().isClientSide()) { // cola devagar no relógio do servidor
			phase += drift * 0.12;
			drift *= 0.88;
		}
		walk += ((float) Math.min(1, way / 0.12) - walk) * 0.16f;
		boolean flying = !onGround();
		if (flying) airTicks++;
		else {
			if (airTicks > 6) {
				landed = 0;
				if (level().isClientSide() && MechaAnim.FX != null) MechaAnim.FX.step(this, position(), 5, true);
				if (quake && level() instanceof ServerLevel sl) blast(sl, null, position().add(0, 0.6, 0), 11 + 4 * (leap - 1), (60 + 30 * (leap - 1)) * (pilot(limbs[2].seat) != null && pilot(limbs[3].seat) != null ? 1 : 0.6f), pilotOf(limbs[2]));
				quake = false;
			}
			airTicks = 0;
		}
		landed++;
		air += ((airTicks > 2 ? 1 : 0) - air) * (flying ? 0.14f : 0.5f);
		power = Mth.clamp(power + (isVehicle() && isAlive() ? 1 / 45f : -1 / 30f), 0, 1);
		if (seenJumps < 0) { // acabou de aparecer: já nasce na pose certa
			seenJumps = entityData.get(JUMPS);
			power = powerO = isVehicle() ? 1 : 0;
		}
		if (seenJumps != entityData.get(JUMPS)) {
			seenJumps = entityData.get(JUMPS);
			if (crouch == 0 && onGround()) {
				crouch = 1;
				leap = 0;
			}
		}
		if (crouch > 0 && (++crouch > CROUCH + 3 || airTicks > 1)) crouch = 0;
		if (!level().isClientSide() || walk < 0.2f || air > 0.3f || MechaAnim.FX == null) return;
		for (ColossalRig.Step s : RIG.steps) {
			if (Math.floor(phase - s.at) == Math.floor(phaseO - s.at)) continue;
			Vec3 at = new Vec3(s.side.equals("L") ? 2.8 : -2.8, 0, s.z * RIG.unit * Math.min(1, dist / 0.2)).yRot((float) -rad);
			MechaAnim.FX.step(this, position().add(at), 4, false);
		}
	}

	private void damageFx() {
		for (int i = 0; i < flash.length; i++) {
			if (flash[i] > 0) flash[i]--;
			if (!broken(i) || random.nextInt(4) > 0) continue;
			for (ColossalRig.Hit h : RIG.hits) if (h.part() == i && random.nextInt(3) == 0) {
				Vec3 p = point(h.bone(), new Vector3f(h.center()).add((random.nextFloat() - 0.5f) * h.half().x, (random.nextFloat() - 0.5f) * h.half().y, (random.nextFloat() - 0.5f) * h.half().z));
				level().addAlwaysVisibleParticle(random.nextInt(3) == 0 ? ParticleTypes.LARGE_SMOKE : ParticleTypes.CAMPFIRE_COSY_SMOKE, p.x, p.y, p.z, 0, 0.06, 0);
				if (random.nextInt(3) == 0) level().addParticle(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, random.nextGaussian(), random.nextGaussian(), random.nextGaussian());
			}
		}
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (PHASE.equals(key) && level().isClientSide()) {
			drift = entityData.get(PHASE) - phase;
			drift -= Math.round(drift);
		}
		if (tickCount > 2 && level().isClientSide()) for (int i = 0; i < HEALTH.length; i++) if (HEALTH[i].equals(key)) flash[i] = 5;
	}

	// ===== Pilotagem =====
	@Override
	public LivingEntity getControllingPassenger() {
		return pilot(0);
	}

	@Override
	protected void tickRidden(Player player, Vec3 input) {
		super.tickRidden(player, input);
		setYRot(player.getYRot());
		setXRot(player.getXRot());
		yHeadRot = player.getYRot();
		if (!onGround() || crouch != 0 || power < 0.9f || landed < 12 || limbs[2].busy() || limbs[3].busy()) return;
		if (MechaEntity.JUMP_KEY.test(player)) {
			crouch = 1;
			leap = 0;
			if (!level().isClientSide()) {
				entityData.set(JUMPS, entityData.get(JUMPS) + 1);
				seenJumps = entityData.get(JUMPS);
				playSound(ModSounds.JET, 3f, 0.5f);
			}
		}
	}

	/** O corpo é pesado: vira devagar atrás da mira, igual em todos os lados. */
	@Override
	protected void tickHeadTurn(float target) {
		if (isVehicle() && power > 0.5f) yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), onGround() ? 2.6f : 1f);
	}

	@Override
	protected Vec3 getRiddenInput(Player player, Vec3 travel) {
		if (power < 0.9f || crouch > 0) return Vec3.ZERO;
		return new Vec3(player.xxa * 0.4f, 0, player.zza < 0 ? player.zza * 0.5f : player.zza);
	}

	@Override
	protected float getRiddenSpeed(Player player) {
		float s = (float) getAttributeValue(Attributes.MOVEMENT_SPEED);
		for (String leg : new String[] {"leg_R", "leg_L"}) if (broken(RIG.part(leg))) s *= 0.45f; // sem perna, anda arrastando
		for (ColossalLimb l : limbs) { // no golpe ele firma os pés
			if (l.leg && l.busy()) s *= 0.05f;
			else if (l.leg && l.charging()) s *= 0.6f;
			else if (l.busy()) s *= 0.55f - 0.45f * (l.act == Act.PUNCH ? l.low : 0);
		}
		return s;
	}

	@Override
	public void travel(Vec3 input) {
		Vec3 v = getDeltaMovement(), want = input.lengthSqr() > 1 ? input.normalize() : input;
		want = want.scale(getSpeed()).yRot(-yBodyRot * Mth.DEG_TO_RAD);
		double k = onGround() ? 0.09 : 0.015, y = onGround() ? 0 : (v.y - 0.08) * 0.98;
		if (crouch == CROUCH && onGround()) { // solta a mola
			Vec3 ahead = new Vec3(0, 0, 1).yRot(-yBodyRot * Mth.DEG_TO_RAD);
			y = getAttributeValue(Attributes.JUMP_STRENGTH);
			if (leap > 0) {
				y = quake ? 1.7 + 0.35 * (leap - 1) : 0.75;
				v = ahead.scale(quake ? 0.35 : 1.1 + 0.9 * (leap - 1));
			} else if (getControllingPassenger() instanceof Player p && p.zza > 0) v = v.add(ahead.scale(0.35));
			setOnGround(false);
		}
		setDeltaMovement(Mth.lerp(k, v.x, want.x), y, Mth.lerp(k, v.z, want.z));
		move(MoverType.SELF, getDeltaMovement());
	}

	/** Anda sobre o relevo: sobe degraus, desce ladeiras e só para em parede mais alta que {@link #STEP}. */
	@Override
	public void move(MoverType type, Vec3 d) {
		if (type != MoverType.SELF && type != MoverType.PLAYER) return; // pistão não empurra
		double x = getX() + d.x, z = getZ() + d.z, limit = getY() + STEP, floor = ground(x, z, d.y);
		if (floor > limit && ground(getX(), getZ(), 0) <= limit) {
			if ((floor = ground(x, getZ(), d.y)) <= limit) z = getZ();
			else if ((floor = ground(getX(), z, d.y)) <= limit) x = getX();
			else {
				x = getX();
				z = getZ();
				floor = ground(x, z, d.y);
			}
		}
		if (type == MoverType.PLAYER) { // servidor repetindo o que o cliente do piloto já andou
			setPos(x, getY() + d.y, z);
			return;
		}
		double y = getY() + d.y;
		boolean walking = onGround() && d.y <= 0;
		if (y <= floor || walking && getY() - floor < 3) {
			y = floor > getY() ? Math.min(floor, getY() + 0.7) : walking ? Math.max(floor, getY() - 0.7) : floor;
			setOnGround(true);
			setDeltaMovement(getDeltaMovement().multiply(1, 0, 1));
		} else setOnGround(false);
		setPos(x, y, z);
	}

	/** Altura do chão firme mais alto debaixo dos pés (infinito = parede ou terreno não carregado). */
	private double ground(double x, double z, double fall) {
		double best = Double.NEGATIVE_INFINITY;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		int top = Mth.floor(getY() + STEP) + 1, bottom = Mth.floor(getY() + Math.min(0, fall)) - 4;
		for (double i = -FOOT; i <= FOOT; i += FOOT / 2) for (double j = -FOOT; j <= FOOT; j += FOOT / 2) {
			p.set(Mth.floor(x + i), top, Mth.floor(z + j));
			if (!level().hasChunkAt(p)) return Double.POSITIVE_INFINITY;
			for (int y = top; y >= bottom && y >= best; y--) {
				BlockState s = level().getBlockState(p.setY(y));
				if (s.isAir() || s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS)) continue;
				VoxelShape shape = s.getCollisionShape(level(), p);
				if (shape.isEmpty()) continue;
				best = Math.max(best, y == top ? Double.POSITIVE_INFINITY : y + shape.max(net.minecraft.core.Direction.Axis.Y));
				break;
			}
		}
		return best;
	}

	// ===== Assento =====
	/** Sobe na parte clicada; se ela já tem piloto (ou ainda não tem posto), no primeiro posto livre. */
	public InteractionResult board(Player player, int part) {
		int free = -1;
		for (int i = SEATS.length - 1; i >= 0; i--) if (pilot(i) == null && (free < 0 || RIG.seats.get(free).part() != part)) free = i;
		if (free < 0 || !isAlive() || player.isShiftKeyDown()) return InteractionResult.PASS;
		player.setYRot(yBodyRot);
		player.setXRot(0);
		if (!level().isClientSide()) {
			boolean first = !isVehicle();
			if (player.startRiding(this)) {
				seat(player, free);
				if (first) playSound(ModSounds.ENGINE_START, 4f, 0.5f);
			}
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) { return board(player, 0); }

	@Override protected boolean canAddPassenger(Entity e) { return e instanceof Player && getPassengers().size() < SEATS.length; }

	/** O piloto fica preso à parte dele: vai junto com cada movimento. */
	@Override
	protected void positionRider(Entity passenger, MoveFunction move) {
		if (!hasPassenger(passenger)) return;
		Vec3 eye = eye(Math.max(0, seatOf(passenger)), 1);
		move.accept(passenger, eye.x, eye.y - passenger.getEyeHeight(), eye.z);
	}

	@Override
	protected void removePassenger(Entity passenger) {
		super.removePassenger(passenger);
		if (level().isClientSide()) return;
		int seat = seatOf(passenger);
		if (seat >= 0) entityData.set(SEATS[seat], -1);
		if (isAlive() && !isVehicle()) playSound(ModSounds.ENGINE_STOP, 3f, 0.5f);
	}

	/** Desce no chão perto dos pés: na frente ou, sem espaço ali, atrás ou dos lados. */
	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
		for (int angle : new int[] {0, 180, 90, -90}) {
			Vec3 at = position().add(new Vec3(0, 0, 7).yRot((angle - yBodyRot) * Mth.DEG_TO_RAD));
			for (int y = Mth.floor(getY() + STEP); y > getY() - 8; y--) {
				BlockPos p = BlockPos.containing(at.x, y, at.z);
				if (level().getBlockState(p.below()).getCollisionShape(level(), p.below()).isEmpty()) continue;
				Vec3 feet = new Vec3(at.x, y + 0.01, at.z);
				if (level().noCollision(passenger, passenger.getDimensions(passenger.getPose()).makeBoundingBox(feet))) return feet;
			}
		}
		return super.getDismountLocationForPassenger(passenger);
	}

	// ===== Dano por parte =====
	boolean isCrew(Entity e) { return e != null && e.getRootVehicle() == this; }

	public boolean hurtPart(ServerLevel level, int part, DamageSource source, float amount) {
		boolean kill = source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
		if (!isAlive() || isCrew(source.getEntity()) && !kill || !kill && (broken(part) || isInvulnerable() || source.is(DamageTypeTags.IS_FALL)
			|| source.is(DamageTypeTags.IS_DROWNING) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING))) return false;
		// Escudo erguido: o que vem da frente quase não passa
		Vec3 origin = source.getSourcePosition();
		for (ColossalLimb l : limbs) if (!kill && l.blocking() && l.guard > 0.6f && origin != null
			&& origin.subtract(position()).multiply(1, 0, 1).normalize().dot(Vec3.directionFromRotation(0, yBodyRot + l.yaw * 0.5f)) > 0.3) {
			amount *= 0.15f;
			sound(level, tip(l, 1), ModSounds.SHIELD, 2f, 0.7f);
			break;
		}
		if (source.is(DamageTypeTags.IS_EXPLOSION)) {
			boolean same = source == lastSource && lastSourceTick == tickCount;
			float extra = same ? amount - lastSourceDamage : amount;
			lastSource = source;
			lastSourceTick = tickCount;
			if (extra <= 0) return false;
			lastSourceDamage = amount;
			amount = extra;
		} else if (tickCount - takenAt[part] < 10) {
			float extra = amount - taken[part];
			if (extra <= 0) return false;
			taken[part] = amount;
			amount = extra;
		} else {
			taken[part] = amount;
			takenAt[part] = tickCount;
		}
		float hp = Math.max(0, partHealth(part) - amount);
		entityData.set(HEALTH[part], hp);
		Vec3 at = null;
		for (ColossalRig.Hit h : RIG.hits) if (h.part() == part && at == null) at = point(h.bone(), h.center());
		sound(level, at, ModSounds.HURT, 1.6f, 0.6f);
		if (hp > 0) return true;
		entityData.set(DISABLED, entityData.get(DISABLED) | 1 << part);
		sound(level, at, ModSounds.BLAST, 3f, 0.8f);
		level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, true, true, at.x, at.y, at.z, 2, 1.5, 1.5, 1.5, 0);
		if (RIG.parts.get(part).equals("torso")) { // o reator é aqui
			setHealth(0);
			die(source);
		}
		return true;
	}

	private void sound(ServerLevel level, Vec3 at, SoundEvent s, float volume, float pitch) {
		level.playSound(null, at.x, at.y, at.z, s, getSoundSource(), volume, pitch);
	}

	/** Dano que chega na entidade do chão (golpe em área, /kill) vai pra perna; o que ignora invencibilidade vai pro reator. */
	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
		return hurtPart(level, RIG.part(source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) ? "torso" : random.nextBoolean() ? "leg_R" : "leg_L"), source, amount);
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (!level().isClientSide()) ejectPassengers();
	}

	/** Cai de joelhos com explosões pelo corpo e some. */
	@Override
	protected void tickDeath() {
		deathTime++;
		if (!(level() instanceof ServerLevel sl)) return;
		if (deathTime % 6 == 1) {
			ColossalRig.Hit h = RIG.hits.get(random.nextInt(RIG.hits.size()));
			Vec3 p = point(h.bone(), h.center());
			sl.sendParticles(ParticleTypes.EXPLOSION, true, true, p.x, p.y, p.z, 6, 1.5, 1.5, 1.5, 0);
			sound(sl, p, ModSounds.HIT_CRIT, 2.5f, 0.6f);
		}
		if (deathTime < DEATH) return;
		Vec3 c = point(TORSO, new Vector3f(0, 8, 0));
		sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, true, true, c.x, c.y, c.z, 14, 4, 7, 4, 0);
		sound(sl, c, ModSounds.BLAST, 5f, 0.55f);
		remove(RemovalReason.KILLED);
	}

	// ===== Salvar =====
	@Override
	protected void addAdditionalSaveData(ValueOutput output) {
		super.addAdditionalSaveData(output);
		for (int i = 0; i < HEALTH.length; i++) output.putFloat("Part_" + RIG.parts.get(i), partHealth(i));
		output.putInt("Disabled", entityData.get(DISABLED));
		output.putFloat("Energy", energy());
	}

	@Override
	protected void readAdditionalSaveData(ValueInput input) {
		super.readAdditionalSaveData(input);
		for (int i = 0; i < HEALTH.length; i++) entityData.set(HEALTH[i], input.getFloatOr("Part_" + RIG.parts.get(i), RIG.health.get(i)));
		int off = 0;
		for (int i = 0; i < HEALTH.length; i++) if (partHealth(i) <= 0) off |= 1 << i; // mundos salvos antes de existir o reparo
		entityData.set(DISABLED, input.getIntOr("Disabled", off));
		entityData.set(ENERGY, input.getFloatOr("Energy", MAX_ENERGY));
	}

	// ===== Corpo gigante: nada das regras de criatura comum =====
	@Override public boolean shouldRenderAtSqrDistance(double d) { return d < 256 * 256; }
	@Override public HumanoidArm getMainArm() { return HumanoidArm.RIGHT; }
	@Override public boolean isPushable() { return false; }
	@Override protected void pushEntities() { }
	@Override public boolean isPickable() { return false; }
	@Override public boolean isAffectedByFluids() { return false; }
	@Override public boolean isPushedByFluid() { return false; }
	@Override public boolean isFlyingVehicle() { return true; }
	@Override public boolean isInWall() { return false; }
	@Override public boolean canBreatheUnderwater() { return true; }
	@Override public boolean causeFallDamage(double distance, float multiplier, DamageSource source) { return false; }
	@Override protected void playStepSound(BlockPos pos, BlockState state) { }

	/** Quem sai do servidor desce antes: senão o jogo guarda o mecha junto com o jogador e ele some do mundo. */
	static void leave(ServerPlayer p) {
		if (p.getVehicle() instanceof ColossalEntity) p.stopRiding();
	}
}

package com.markin.mechatech.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.markin.mechatech.ModSounds;
import com.markin.mechatech.items.ModItems;

import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Marcador invisível de uma invasão: solta as ondas em volta dele e dá o prêmio no fim. */
public class InvasionEntity extends Entity {
	private static final List<List<EntityType<HostileMecha>>> WAVES = List.of(
		List.of(ModEntities.SCRAP_DRONE, ModEntities.SCRAP_DRONE, ModEntities.BOMB_CRAWLER, ModEntities.BOMB_CRAWLER, ModEntities.BOMB_CRAWLER),
		List.of(ModEntities.PATROL_MECHA, ModEntities.PATROL_MECHA, ModEntities.SCRAP_DRONE, ModEntities.SCRAP_DRONE),
		List.of(ModEntities.ETHER_WASP, ModEntities.ETHER_WASP, ModEntities.PATROL_MECHA, ModEntities.BOMB_CRAWLER, ModEntities.BOMB_CRAWLER),
		List.of(ModEntities.SIEGE_TANK, ModEntities.INFERNAL_MECHA, ModEntities.ETHER_WASP, ModEntities.PATROL_MECHA),
		List.of(ModEntities.REAPER));
	private static final double RANGE = 80;

	private final ServerBossEvent bar = new ServerBossEvent(UUID.randomUUID(), Component.translatable("entity.mechatech.invasion"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
	private final List<UUID> mobs = new ArrayList<>();
	private int wave, wait = 80, total = 1, alone;

	public InvasionEntity(EntityType<? extends InvasionEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) { }

	@Override
	public void tick() {
		super.tick();
		if (!(level() instanceof ServerLevel level)) return;
		List<ServerPlayer> players = level.getPlayers(p -> p.isAlive() && !p.isSpectator() && p.distanceToSqr(this) < RANGE * RANGE);
		for (ServerPlayer p : List.copyOf(bar.getPlayers())) if (!players.contains(p)) bar.removePlayer(p);
		players.forEach(bar::addPlayer);
		alone = players.isEmpty() ? alone + 1 : 0;
		if (alone > 1200 || level.getDifficulty() == Difficulty.PEACEFUL) { // todo mundo fugiu ou morreu: acaba sem prêmio
			discard();
			return;
		}
		if (players.isEmpty()) return;
		if (wait > 0) {
			bar.setProgress(1f - wait / 160f);
			if (--wait == 0) spawnWave(level, players);
			return;
		}
		// rastro de fogo enquanto os inimigos caem do céu
		int alive = 0;
		for (UUID id : mobs) {
			if (!(level.getEntity(id) instanceof HostileMecha m) || !m.isAlive()) continue;
			alive++;
			if (m.tickCount < 100 && !m.onGround() && !m.kind().flies) level.sendParticles(ParticleTypes.FLAME, true, true, m.getX(), m.getY() + m.getBbHeight(), m.getZ(), 6, 0.3, 0.5, 0.3, 0.02);
		}
		bar.setProgress(Math.min(1f, (float) alive / total));
		if (alive > 0 || tickCount < 100) return; // ao recarregar o mundo, os inimigos demoram alguns ticks pra aparecer
		mobs.clear();
		if (++wave >= WAVES.size()) {
			win(level, players);
			return;
		}
		wait = 160;
		bar.setName(Component.translatable("event.mechatech.next_wave"));
	}

	private void spawnWave(ServerLevel level, List<ServerPlayer> players) {
		List<EntityType<HostileMecha>> list = new ArrayList<>(WAVES.get(wave));
		// cada jogador a mais traz um reforço
		for (int i = 1; i < players.size(); i++) list.add(wave == WAVES.size() - 1 ? ModEntities.PATROL_MECHA : WAVES.get(wave).get(i % WAVES.get(wave).size()));
		for (int i = 0; i < list.size(); i++) {
			HostileMecha m = list.get(i).create(level, EntitySpawnReason.EVENT);
			if (m == null) continue;
			double a = Math.PI * 2 * i / list.size() + random.nextDouble(), r = 12 + random.nextInt(8);
			int x = (int) (getX() + Math.cos(a) * r), z = (int) (getZ() + Math.sin(a) * r);
			m.snapTo(x + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + (m.kind().flies ? 10 : 45), z + 0.5, random.nextFloat() * 360, 0);
			m.setPersistenceRequired();
			m.setTarget(players.get(i % players.size()));
			level.addFreshEntity(m);
			mobs.add(m.getUUID());
		}
		total = Math.max(1, mobs.size());
		bar.setName(Component.translatable("event.mechatech.wave", wave + 1, WAVES.size()));
		level.playSound(null, blockPosition(), ModSounds.ALARM, SoundSource.HOSTILE, 4f, 1f);
		if (wave == WAVES.size() - 1) title(players, Component.translatable("message.mechatech.final_wave").withColor(0xFF3020));
	}

	private void win(ServerLevel level, List<ServerPlayer> players) {
		title(players, Component.translatable("message.mechatech.invasion_won").withColor(0x7DF9E8));
		level.playSound(null, blockPosition(), ModSounds.READY, SoundSource.HOSTILE, 3f, 1f);
		level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, getX(), getY() + 1, getZ(), 200, 1, 2, 1, 0.5);
		for (ItemStack s : List.of(new ItemStack(ModItems.UPGRADE_KIT, 4), new ItemStack(ModItems.ARMORED_PLATE, 6), new ItemStack(ModItems.ETHER_CRYSTAL, 4), new ItemStack(ModItems.SERVO_MOTOR, 4))) spawnAtLocation(level, s);
		ExperienceOrb.award(level, position(), 500);
		discard();
	}

	private static void title(List<ServerPlayer> players, Component c) {
		players.forEach(p -> p.connection.send(new ClientboundSetTitleTextPacket(c)));
	}

	@Override
	public void remove(RemovalReason reason) {
		bar.removeAllPlayers();
		super.remove(reason);
	}

	@Override
	public boolean hurtServer(ServerLevel level, DamageSource source, float amount) { return false; }

	@Override
	protected void addAdditionalSaveData(ValueOutput out) {
		out.putInt("Wave", wave);
		out.putInt("Wait", wait);
		out.putInt("Total", total);
		out.store("Mobs", UUIDUtil.CODEC.listOf(), List.copyOf(mobs));
	}

	@Override
	protected void readAdditionalSaveData(ValueInput in) {
		wave = Math.min(in.getIntOr("Wave", 0), WAVES.size() - 1);
		wait = in.getIntOr("Wait", 80);
		total = in.getIntOr("Total", 1);
		mobs.clear();
		in.read("Mobs", UUIDUtil.CODEC.listOf()).ifPresent(mobs::addAll);
		if (wait == 0) wait = mobs.isEmpty() ? 80 : 0;
	}
}

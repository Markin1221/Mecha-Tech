package com.markin.mechatech.entity;

import com.markin.mechatech.MechaTech;
import com.markin.mechatech.entity.HostileMecha.Kind;

import net.fabricmc.fabric.api.biome.v1.BiomeModifications;
import net.fabricmc.fabric.api.biome.v1.BiomeSelectors;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.levelgen.Heightmap;

public class ModEntities {
	public static final EntityType<MechaEntity> MECHA = register("mecha",
		EntityType.Builder.<MechaEntity>of(MechaEntity::new, MobCategory.MISC).sized(1.4f, 3.0f).clientTrackingRange(10));

	public static final EntityType<MechaWreck> WRECK = register("mecha_wreck",
		EntityType.Builder.<MechaWreck>of(MechaWreck::new, MobCategory.MISC).sized(1.8f, 0.9f).clientTrackingRange(10).fireImmune().noLootTable());

	public static final EntityType<HostileMecha> SCRAP_DRONE = hostile("scrap_drone", Kind.SCRAP_DRONE, false);
	public static final EntityType<HostileMecha> PATROL_MECHA = hostile("patrol_mecha", Kind.PATROL_MECHA, false);
	public static final EntityType<HostileMecha> INFERNAL_MECHA = hostile("infernal_mecha", Kind.INFERNAL_MECHA, true);
	public static final EntityType<HostileMecha> ETHER_COLOSSUS = hostile("ether_colossus", Kind.ETHER_COLOSSUS, true);

	/** Novos inimigos. */
	public static final EntityType<HostileMecha> BOMB_CRAWLER = hostile("bomb_crawler", Kind.BOMB_CRAWLER, false);
	public static final EntityType<HostileMecha> SIEGE_TANK = hostile("siege_tank", Kind.SIEGE_TANK, false);
	public static final EntityType<HostileMecha> ETHER_WASP = hostile("ether_wasp", Kind.ETHER_WASP, false);
	public static final EntityType<HostileMecha> REAPER = hostile("reaper", Kind.REAPER, true);

	public static final EntityType<MissileEntity> MISSILE = register("missile",
		EntityType.Builder.<MissileEntity>of(MissileEntity::new, MobCategory.MISC).sized(0.35f, 0.35f).clientTrackingRange(8).updateInterval(2).fireImmune().noLootTable());
	public static final EntityType<PlasmaEntity> PLASMA = register("plasma",
		EntityType.Builder.<PlasmaEntity>of(PlasmaEntity::new, MobCategory.MISC).sized(0.4f, 0.4f).clientTrackingRange(8).updateInterval(10).fireImmune().noLootTable());
	public static final EntityType<InvasionEntity> INVASION = register("invasion",
		EntityType.Builder.<InvasionEntity>of(InvasionEntity::new, MobCategory.MISC).sized(0.5f, 0.5f).clientTrackingRange(10).fireImmune().noLootTable());

	private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, MechaTech.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}

	private static EntityType<HostileMecha> hostile(String name, Kind kind, boolean fireproof) {
		EntityType.Builder<HostileMecha> b = EntityType.Builder.<HostileMecha>of(HostileMecha::new, MobCategory.MONSTER)
			.sized(kind.layout.width, kind.layout.height).clientTrackingRange(10).notInPeaceful();
		EntityType<HostileMecha> type = register(name, fireproof ? b.fireImmune() : b);
		HostileMecha.KINDS.put(type, kind);
		FabricDefaultAttributeRegistry.register(type, kind.attributes());
		return type;
	}

	public static void initialize() {
		FabricDefaultAttributeRegistry.register(MECHA, MechaEntity.createAttributes());

		SpawnPlacements.register(SCRAP_DRONE, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkSurfaceMonstersSpawnRules);
		SpawnPlacements.register(PATROL_MECHA, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules);
		SpawnPlacements.register(INFERNAL_MECHA, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkAnyLightMonsterSpawnRules);
		SpawnPlacements.register(BOMB_CRAWLER, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules);
		SpawnPlacements.register(SIEGE_TANK, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkSurfaceMonstersSpawnRules);
		SpawnPlacements.register(ETHER_WASP, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Monster::checkMonsterSpawnRules);
		// Patrulheiro nasce nas ruínas (spawn_overrides da estrutura) e o Colosso na arena
		BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), MobCategory.MONSTER, SCRAP_DRONE, 12, 1, 2);
		BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), MobCategory.MONSTER, BOMB_CRAWLER, 10, 1, 3);
		BiomeModifications.addSpawn(BiomeSelectors.tag(net.minecraft.tags.BiomeTags.IS_BADLANDS).or(BiomeSelectors.includeByKey(net.minecraft.world.level.biome.Biomes.DESERT, net.minecraft.world.level.biome.Biomes.PLAINS, net.minecraft.world.level.biome.Biomes.SAVANNA)),
			MobCategory.MONSTER, SIEGE_TANK, 3, 1, 1);
		BiomeModifications.addSpawn(BiomeSelectors.foundInTheEnd(), MobCategory.MONSTER, ETHER_WASP, 2, 1, 2);
		BiomeModifications.addSpawn(BiomeSelectors.foundInTheNether(), MobCategory.MONSTER, INFERNAL_MECHA, 3, 1, 1);
	}
}

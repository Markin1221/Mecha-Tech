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
		// Patrulheiro nasce nas ruínas (spawn_overrides da estrutura) e o Colosso na arena
		BiomeModifications.addSpawn(BiomeSelectors.foundInOverworld(), MobCategory.MONSTER, SCRAP_DRONE, 12, 1, 2);
		BiomeModifications.addSpawn(BiomeSelectors.foundInTheNether(), MobCategory.MONSTER, INFERNAL_MECHA, 3, 1, 1);
	}
}

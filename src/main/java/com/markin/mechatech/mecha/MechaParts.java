package com.markin.mechatech.mecha;

import static com.markin.mechatech.mecha.PartVariant.cost;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.markin.mechatech.items.ModItems;

import net.minecraft.world.item.Items;

/** Lista de todas as variantes de peça que a Forja de Peças sabe fazer. */
public final class MechaParts {
	private static final Map<PartType, List<PartVariant>> BY_TYPE = new EnumMap<>(PartType.class);
	private static final Map<String, PartVariant> BY_ID = new HashMap<>();

	private MechaParts() {}

	private static void add(PartVariant v) {
		BY_TYPE.computeIfAbsent(v.type(), t -> new ArrayList<>()).add(v);
		BY_ID.put(v.id(), v);
	}

	/** Variantes que a Forja faz (sem as exclusivas de inimigos). */
	public static List<PartVariant> of(PartType type) {
		return BY_TYPE.getOrDefault(type, List.of()).stream().filter(v -> !v.exclusive()).toList();
	}

	public static List<PartVariant> all(PartType type) {
		return BY_TYPE.getOrDefault(type, List.of());
	}

	public static PartVariant byId(String id) {
		return BY_ID.get(id);
	}

	public static void initialize() {
		if (!BY_ID.isEmpty()) return;
		//            id                 tipo              peso blind força vel energ capac tempo
		// ===== CABEÇA =====
		add(new PartVariant("sensor_head", PartType.HEAD, 4, 3, 0, 0, 1, 0, 200, List.of(
			cost(ModItems.TITANIUM_PLATE, 4), cost(ModItems.BASIC_CIRCUIT, 1), cost(Items.GLASS, 2))));
		add(new PartVariant("radar_head", PartType.HEAD, 5, 3, 0, 0, 3, 0, 260, List.of(
			cost(ModItems.TITANIUM_PLATE, 4), cost(ModItems.BASIC_CIRCUIT, 2), cost(ModItems.NEODYMIUM_MAGNET, 2))));
		add(new PartVariant("thermal_head", PartType.HEAD, 5, 3, 0, 0, 3, 0, 260, List.of(
			cost(ModItems.TITANIUM_PLATE, 4), cost(ModItems.BASIC_CIRCUIT, 2), cost(ModItems.ETHER_CRYSTAL, 1))));
		add(new PartVariant("beast_head", PartType.HEAD, 6, 5, 4, 0, 2, 0, 0, List.of(
			cost(ModItems.TITANIUM_STEEL_INGOT, 4), cost(ModItems.SERVO_MOTOR, 2), cost(ModItems.BASIC_CIRCUIT, 2))));
		add(new PartVariant("colossus_head", PartType.HEAD, 6, 10, 2, 0, 1, 0, 0, List.of())); // exclusiva do Colosso
		add(new PartVariant("reaper_head", PartType.HEAD, 5, 8, 4, 1, 1, 0, 0, List.of())); // exclusiva do Ceifador: Overdrive enche em dobro
		// ===== TORSO =====
		add(new PartVariant("light_torso", PartType.TORSO, 20, 6, 0, 0, 2, 80, 400, List.of(
			cost(ModItems.TITANIUM_STEEL_INGOT, 6), cost(ModItems.TITANIUM_PLATE, 6), cost(ModItems.BASIC_CIRCUIT, 2))));
		add(new PartVariant("standard_torso", PartType.TORSO, 30, 10, 0, 0, 3, 120, 500, List.of(
			cost(ModItems.TITANIUM_STEEL_INGOT, 10), cost(ModItems.TITANIUM_PLATE, 8), cost(ModItems.SERVO_MOTOR, 2), cost(ModItems.BASIC_CIRCUIT, 2))));
		add(new PartVariant("armored_torso", PartType.TORSO, 45, 18, 0, 0, 4, 150, 600, List.of(
			cost(ModItems.TITANIUM_STEEL_INGOT, 10), cost(ModItems.RUBIC_COBALT_INGOT, 6), cost(ModItems.TITANIUM_PLATE, 8), cost(ModItems.BASIC_CIRCUIT, 2))));
		add(new PartVariant("titan_torso", PartType.TORSO, 60, 32, 2, 0, 5, 230, 0, List.of(
			cost(ModItems.ARMORED_PLATE, 12), cost(ModItems.TITANIUM_STEEL_INGOT, 16), cost(ModItems.ETHER_CRYSTAL, 4), cost(ModItems.BASIC_CIRCUIT, 6))));
		// ===== BRAÇO =====
		add(new PartVariant("fist_arm", PartType.ARM, 10, 4, 6, 0, 1, 0, 300, List.of(
			cost(ModItems.TITANIUM_STEEL_INGOT, 4), cost(ModItems.SERVO_MOTOR, 2), cost(ModItems.TITANIUM_PLATE, 4))));
		add(new PartVariant("drill_arm", PartType.ARM, 12, 3, 4, 0, 3, 0, 320, List.of(
			cost(ModItems.DRILL, 1), cost(ModItems.SERVO_MOTOR, 2), cost(ModItems.TITANIUM_PLATE, 4))));
		add(new PartVariant("saw_arm", PartType.ARM, 12, 3, 5, 0, 3, 0, 320, List.of(
			cost(ModItems.CHAINSAW, 1), cost(ModItems.SERVO_MOTOR, 2), cost(ModItems.TITANIUM_PLATE, 4))));
		add(new PartVariant("cannon_arm", PartType.ARM, 16, 4, 10, 0, 6, 0, 450, List.of(
			cost(ModItems.RUBIC_COBALT_INGOT, 4), cost(ModItems.BASIC_CIRCUIT, 3), cost(ModItems.SERVO_MOTOR, 1), cost(Items.TNT, 2))));
		add(new PartVariant("claw_arm", PartType.ARM, 9, 3, 3, 0, 2, 0, 280, List.of(
			cost(ModItems.TITANIUM_STEEL_INGOT, 3), cost(ModItems.SERVO_MOTOR, 3), cost(ModItems.NEODYMIUM_MAGNET, 2))));
		add(new PartVariant("shield_arm", PartType.ARM, 14, 12, 1, 0, 1, 0, 320, List.of(
			cost(ModItems.TITANIUM_STEEL_INGOT, 6), cost(ModItems.TITANIUM_PLATE, 6), cost(ModItems.SERVO_MOTOR, 1))));
		add(new PartVariant("builder_arm", PartType.ARM, 11, 3, 3, 0, 2, 0, 0, List.of(
			cost(ModItems.TITANIUM_STEEL_INGOT, 4), cost(ModItems.SERVO_MOTOR, 3), cost(Items.DISPENSER, 1))));
		add(new PartVariant("railgun_arm", PartType.ARM, 22, 6, 12, 0, 8, 0, 0, List.of(
			cost(ModItems.ARMORED_PLATE, 6), cost(ModItems.NEODYMIUM_MAGNET, 8), cost(ModItems.ETHER_CRYSTAL, 3), cost(ModItems.BASIC_CIRCUIT, 4))));
		add(new PartVariant("plasma_arm", PartType.ARM, 16, 7, 11, 0, 5, 0, 0, List.of())); // exclusivo do Mecha Infernal
		add(new PartVariant("blade_arm", PartType.ARM, 10, 3, 13, 1, 4, 0, 0, List.of(
			cost(ModItems.ARMORED_PLATE, 3), cost(ModItems.SERVO_MOTOR, 3), cost(ModItems.RUBIC_COBALT_INGOT, 4), cost(Items.BLAZE_ROD, 4))));
		add(new PartVariant("missile_arm", PartType.ARM, 18, 5, 9, 0, 6, 0, 0, List.of(
			cost(ModItems.ARMORED_PLATE, 4), cost(ModItems.BASIC_CIRCUIT, 4), cost(ModItems.SERVO_MOTOR, 2), cost(Items.TNT, 4))));
		// ===== PERNAS =====
		add(new PartVariant("biped_legs", PartType.LEGS, 20, 6, 0, 6, 2, 0, 450, List.of(
			cost(ModItems.TITANIUM_STEEL_INGOT, 8), cost(ModItems.SERVO_MOTOR, 4), cost(ModItems.TITANIUM_PLATE, 6))));
		add(new PartVariant("tread_legs", PartType.LEGS, 26, 9, 0, 4, 3, 0, 500, List.of(
			cost(ModItems.TITANIUM_STEEL_INGOT, 10), cost(ModItems.SERVO_MOTOR, 3), cost(Items.IRON_BLOCK, 2))));
		add(new PartVariant("jumper_legs", PartType.LEGS, 18, 5, 0, 7, 3, 0, 480, List.of(
			cost(ModItems.TITANIUM_STEEL_INGOT, 6), cost(ModItems.SERVO_MOTOR, 4), cost(Items.PISTON, 4))));
		add(new PartVariant("quad_legs", PartType.LEGS, 34, 14, 0, 6, 4, 0, 0, List.of(
			cost(ModItems.ARMORED_PLATE, 6), cost(ModItems.SERVO_MOTOR, 8), cost(ModItems.TITANIUM_STEEL_INGOT, 10))));
		add(new PartVariant("beast_legs", PartType.LEGS, 30, 10, 3, 9, 4, 0, 0, List.of(
			cost(ModItems.ARMORED_PLATE, 4), cost(ModItems.SERVO_MOTOR, 8), cost(ModItems.TITANIUM_STEEL_INGOT, 12))));
		// ===== MOCHILA =====
		add(new PartVariant("jet_backpack", PartType.BACKPACK, 10, 2, 0, 2, 6, 0, 400, List.of(
			cost(ModItems.TITANIUM_PLATE, 6), cost(ModItems.BASIC_CIRCUIT, 2), cost(Items.BLAZE_ROD, 2))));
		add(new PartVariant("storage_backpack", PartType.BACKPACK, 8, 3, 0, 0, 0, 0, 300, List.of(
			cost(ModItems.TITANIUM_PLATE, 6), cost(Items.CHEST, 2))));
		add(new PartVariant("battery_backpack", PartType.BACKPACK, 12, 3, 0, 0, 0, 0, 400, List.of(
			cost(ModItems.TITANIUM_PLATE, 4), cost(ModItems.CONDUCTIVE_COPPER_INGOT, 6), cost(ModItems.BASIC_CIRCUIT, 2))));
		add(new PartVariant("ether_backpack", PartType.BACKPACK, 12, 8, 2, 4, 2, 0, 0, List.of())); // exclusiva do Colosso: voo + recarga sozinha
	}
}

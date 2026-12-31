package com.markin.mechatech;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Sons do mod (arquivos em assets/mechatech/sounds, lista em sounds.json). */
public final class ModSounds {
	public static final SoundEvent STEP = register("step"),
		TREADS = register("treads"),
		ENGINE_START = register("engine_start"),
		ENGINE_STOP = register("engine_stop"),
		JET = register("jet"),
		CANNON = register("cannon"),
		RAILGUN = register("railgun"),
		PLASMA = register("plasma"),
		SHIELD = register("shield"),
		CLAW = register("claw"),
		HURT = register("hurt"),
		DEATH = register("death"),
		WELD = register("weld"),
		READY = register("ready"),
		DRILL = register("drill"),
		SAW = register("saw"),
		AMBIENT = register("ambient"),
		UPGRADE = register("upgrade"),
		BLADE = register("blade"),
		MISSILE = register("missile"),
		OVERDRIVE = register("overdrive"),
		ORBITAL = register("orbital"),
		ALARM = register("alarm"),
		LASER = register("laser"),
		HIT_SLASH = register("hit_slash"),
		HIT_IMPACT = register("hit_impact"),
		HIT_CRIT = register("hit_crit"),
		CHARGE = register("charge"),
		SLAM = register("slam"),
		BLAST = register("blast"),
		PLASMA_CHARGE = register("plasma_charge"),
		PLASMA_FIRE = register("plasma_fire"),
		PLASMA_BIG = register("plasma_big"),
		PLASMA_HIT = register("plasma_hit"),
		ROAR = register("roar");

	private ModSounds() { }

	private static SoundEvent register(String name) {
		Identifier id = MechaTech.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void initialize() { }
}

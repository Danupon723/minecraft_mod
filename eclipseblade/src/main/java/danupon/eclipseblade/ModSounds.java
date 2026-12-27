package danupon.eclipseblade;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class ModSounds {
	public static final SoundEvent ECLIPSE_SWING = register("eclipse_swing");
	public static final SoundEvent ECLIPSE_HIT = register("eclipse_hit");
	public static final SoundEvent ECLIPSE_WAVE = register("eclipse_wave");
	public static final SoundEvent EARTH_SWING = register("earth_swing");
	public static final SoundEvent EARTH_HIT = register("earth_hit");
	public static final SoundEvent EARTH_SMASH = register("earth_smash");
	public static final SoundEvent EARTH_SKILL = register("earth_skill");
	public static final SoundEvent WATER_SWING = register("water_swing");
	public static final SoundEvent WATER_HIT = register("water_hit");
	public static final SoundEvent WATER_WAVE = register("water_wave");
	public static final SoundEvent WATER_SKILL = register("water_skill");
	public static final SoundEvent WIND_SWING = register("wind_swing");
	public static final SoundEvent WIND_HIT = register("wind_hit");
	public static final SoundEvent WIND_BLADES = register("wind_blades");
	public static final SoundEvent WIND_SKILL = register("wind_skill");
	public static final SoundEvent FIRE_SWING = register("fire_swing");
	public static final SoundEvent FIRE_HIT = register("fire_hit");
	public static final SoundEvent FIRE_RING = register("fire_ring");
	public static final SoundEvent FIRE_SKILL = register("fire_skill");
	public static final SoundEvent FIRE_EXPLODE = register("fire_explode");
	public static final SoundEvent BLEED = register("bleed");

	private ModSounds() {
	}

	private static SoundEvent register(String name) {
		ResourceLocation id = EclipseBlade.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	static void play(Level level, Vec3 position, SoundEvent sound, float volume, float pitch) {
		level.playSound(null, position.x, position.y, position.z, sound, SoundSource.PLAYERS, volume, pitch);
	}
}

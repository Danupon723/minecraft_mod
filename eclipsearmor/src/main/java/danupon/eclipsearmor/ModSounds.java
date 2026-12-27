package danupon.eclipsearmor;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

public final class ModSounds {
	public static final SoundEvent EARTH_SHIELD = register("earth_shield");
	public static final SoundEvent WIND_DODGE = register("wind_dodge");
	public static final SoundEvent SET_EQUIP = register("set_equip");
	public static final Map<Element, SoundEvent> HIT = new EnumMap<>(Element.class);
	public static final Map<Element, SoundEvent> SKILL = new EnumMap<>(Element.class);

	static {
		for (Element element : Element.values()) {
			HIT.put(element, register(element.id + "_hit"));
			SKILL.put(element, register(element.id + "_skill"));
		}
	}

	private ModSounds() {
	}

	private static SoundEvent register(String name) {
		return Registry.register(BuiltInRegistries.SOUND_EVENT, EclipseArmor.id(name), SoundEvent.createVariableRangeEvent(EclipseArmor.id(name)));
	}

	/** Heard by everyone near the player, the player included. */
	public static void play(Player player, SoundEvent sound, float volume) {
		float pitch = 0.95F + player.getRandom().nextFloat() * 0.1F;
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
	}

	static void init() {
	}
}

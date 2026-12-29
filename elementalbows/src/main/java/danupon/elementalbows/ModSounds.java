package danupon.elementalbows;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class ModSounds {
	public enum Kind {
		DRAW, SHOOT, HIT, SKILL, IMPACT
	}

	private static final Map<Element, Map<Kind, SoundEvent>> SOUNDS = new EnumMap<>(Element.class);
	public static final SoundEvent FULL_DRAW = register("full_draw");

	static {
		for (Element element : Element.values()) {
			Map<Kind, SoundEvent> sounds = new EnumMap<>(Kind.class);
			for (Kind kind : Kind.values()) {
				sounds.put(kind, register(element.key + "_" + kind.name().toLowerCase(Locale.ROOT)));
			}
			SOUNDS.put(element, sounds);
		}
	}

	private ModSounds() {
	}

	/** Loads the class, which registers everything. */
	static void init() {
	}

	private static SoundEvent register(String name) {
		ResourceLocation id = ElementalBows.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static SoundEvent get(Element element, Kind kind) {
		return SOUNDS.get(element).get(kind);
	}

	static void play(Level level, Vec3 at, Element element, Kind kind, float volume) {
		level.playSound(null, at.x, at.y, at.z, get(element, kind), SoundSource.PLAYERS, volume, 0.95F + level.random.nextFloat() * 0.1F);
	}
}

package danupon.eclipseblade.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import danupon.eclipseblade.EclipseBlade;
import danupon.eclipseblade.ModSounds;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** This player's own volume for the mod's sounds, in percent, on top of the vanilla sliders. */
public final class SwordSounds {
	public enum Group {
		MASTER(ModSounds.ECLIPSE_SWING),
		SWING(ModSounds.EARTH_SWING),
		HIT(ModSounds.EARTH_HIT),
		FINISHER(ModSounds.ECLIPSE_WAVE),
		SKILL(ModSounds.FIRE_SKILL),
		BLEED(ModSounds.BLEED);

		/** Played by the test button. */
		public final SoundEvent sample;

		Group(SoundEvent sample) {
			this.sample = sample;
		}

		String key() {
			return this.name().toLowerCase(Locale.ROOT);
		}

		public Component label() {
			return Component.translatable("options.eclipseblade.sounds." + this.key());
		}
	}

	private static final Logger LOGGER = LoggerFactory.getLogger(EclipseBlade.MOD_ID);
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Map<Group, Integer> PERCENT = new EnumMap<>(Group.class);

	private SwordSounds() {
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("eclipseblade-client.json");
	}

	static void load() {
		reset();
		if (!Files.exists(file())) {
			return;
		}
		try {
			JsonObject json = GSON.fromJson(Files.readString(file()), JsonObject.class);
			for (Group group : Group.values()) {
				JsonElement value = json == null ? null : json.get(group.key());
				if (value != null) {
					set(group, value.getAsInt());
				}
			}
		} catch (IOException | JsonParseException | UnsupportedOperationException | IllegalStateException | NumberFormatException e) {
			LOGGER.warn("Could not read {}, using default sword volumes", file(), e);
		}
	}

	static void save() {
		JsonObject json = new JsonObject();
		PERCENT.forEach((group, percent) -> json.addProperty(group.key(), percent));
		try {
			Files.createDirectories(file().getParent());
			Files.writeString(file(), GSON.toJson(json));
		} catch (IOException e) {
			LOGGER.warn("Could not save {}", file(), e);
		}
	}

	static void reset() {
		for (Group group : Group.values()) {
			PERCENT.put(group, 100);
		}
	}

	public static int get(Group group) {
		return PERCENT.getOrDefault(group, 100);
	}

	public static void set(Group group, int percent) {
		PERCENT.put(group, Mth.clamp(percent, 0, 100));
	}

	static Group groupOf(String sound) {
		if (sound.equals("bleed")) {
			return Group.BLEED;
		}
		if (sound.endsWith("_swing")) {
			return Group.SWING;
		}
		if (sound.endsWith("_hit")) {
			return Group.HIT;
		}
		return sound.endsWith("_skill") || sound.equals("fire_explode") ? Group.SKILL : Group.FINISHER;
	}

	/** Factor for a sound about to play; 1 for every sound of other mods and the game. */
	public static float volume(ResourceLocation sound) {
		if (!sound.getNamespace().equals(EclipseBlade.MOD_ID)) {
			return 1.0F;
		}
		return get(Group.MASTER) / 100.0F * get(groupOf(sound.getPath())) / 100.0F;
	}
}

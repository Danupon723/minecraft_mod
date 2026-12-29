package danupon.elementalbows.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import danupon.elementalbows.ElementalBows;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** What this player hears and sees of the bows. Changes nothing for others. */
public final class BowSettings {
	public enum Volume {
		MASTER("eclipse_shoot"), DRAW("earth_draw"), SHOOT("wind_shoot"), HIT("fire_hit"), SKILL("water_skill");

		public final String key = this.name().toLowerCase(Locale.ROOT);
		/** Played by the test button. */
		public final ResourceLocation sample;

		Volume(String sample) {
			this.sample = ElementalBows.id(sample);
		}
	}

	public enum Toggle {
		FIRST_PERSON, TRAIL, OTHERS;

		public final String key = this.name().toLowerCase(Locale.ROOT);
	}

	private static final String HELD_EFFECT = "held_effect";
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Map<Volume, Integer> PERCENT = new EnumMap<>(Volume.class);
	private static final Set<Toggle> ON = EnumSet.noneOf(Toggle.class);
	private static int heldEffect;

	static {
		reset();
	}

	private BowSettings() {
	}

	static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("elementalbows-client.json");
	}

	public static void reset() {
		for (Volume volume : Volume.values()) {
			PERCENT.put(volume, 100);
		}
		ON.addAll(EnumSet.allOf(Toggle.class));
		heldEffect = 100;
	}

	public static int get(Volume volume) {
		return PERCENT.get(volume);
	}

	public static void set(Volume volume, int percent) {
		PERCENT.put(volume, Mth.clamp(percent, 0, 100));
	}

	/** Share of the motes around a held bow, in percent. 0 is off. */
	public static int heldEffect() {
		return heldEffect;
	}

	public static void setHeldEffect(int percent) {
		heldEffect = Mth.clamp(percent, 0, 100);
	}

	public static boolean is(Toggle toggle) {
		return ON.contains(toggle);
	}

	public static void set(Toggle toggle, boolean on) {
		if (on) {
			ON.add(toggle);
		} else {
			ON.remove(toggle);
		}
	}

	/** A broken file gives the defaults, a missing or wrong value only its own default. */
	static void load() {
		reset();
		if (!Files.isRegularFile(file())) {
			return;
		}
		try {
			JsonObject json = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
			for (Volume volume : Volume.values()) {
				set(volume, percent(json.get(volume.key)));
			}
			setHeldEffect(percent(json.get(HELD_EFFECT)));
			for (Toggle toggle : Toggle.values()) {
				JsonElement value = json.get(toggle.key);
				set(toggle, value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean() || value.getAsBoolean());
			}
		} catch (IOException | RuntimeException e) {
			ElementalBows.LOGGER.warn("Could not read {}, using the default bow settings", file(), e);
			reset();
		}
	}

	private static int percent(JsonElement value) {
		if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
			return 100;
		}
		double number = value.getAsDouble();
		return Double.isNaN(number) ? 100 : (int) Math.round(Mth.clamp(number, 0.0, 100.0));
	}

	static void save() {
		JsonObject json = new JsonObject();
		for (Volume volume : Volume.values()) {
			json.addProperty(volume.key, get(volume));
		}
		json.addProperty(HELD_EFFECT, heldEffect);
		for (Toggle toggle : Toggle.values()) {
			json.addProperty(toggle.key, is(toggle));
		}
		try {
			Files.createDirectories(file().getParent());
			Files.writeString(file(), GSON.toJson(json));
		} catch (IOException e) {
			ElementalBows.LOGGER.warn("Could not save {}", file(), e);
		}
	}

	static Volume volumeOf(String sound) {
		if (sound.endsWith("_draw")) {
			return Volume.DRAW;
		}
		if (sound.endsWith("_shoot")) {
			return Volume.SHOOT;
		}
		return sound.endsWith("_hit") ? Volume.HIT : Volume.SKILL;
	}

	/** Factor on top of the vanilla sliders: 1 for every sound that is not ours. */
	public static float factor(ResourceLocation sound) {
		if (!sound.getNamespace().equals(ElementalBows.MOD_ID)) {
			return 1.0F;
		}
		return get(Volume.MASTER) / 100.0F * (get(volumeOf(sound.getPath())) / 100.0F);
	}
}

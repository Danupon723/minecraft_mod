package danupon.elementalwings.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import danupon.elementalwings.ElementalWings;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Mth;

/** How this player sees the trails. Lives on the client only and changes nothing for others. */
public final class TrailSettings {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	/** All sizes in percent. */
	public enum Size {
		LENGTH("length", 50, 200), WIDTH("width", 50, 200), BITS("bits", 0, 100);

		public final String key;
		public final int min;
		public final int max;
		private int percent = 100;

		Size(String key, int min, int max) {
			this.key = key;
			this.min = min;
			this.max = max;
		}

		public int percent() {
			return this.percent;
		}

		public float factor() {
			return this.percent / 100.0F;
		}

		public void set(double percent) {
			this.percent = Double.isFinite(percent) ? (int) Math.round(Mth.clamp(percent, this.min, this.max)) : 100;
		}
	}

	private static boolean trails = true;
	private static boolean otherTrails = true;

	private TrailSettings() {
	}

	public static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("elementalwings-client.json");
	}

	public static boolean trails() {
		return trails;
	}

	public static void setTrails(boolean on) {
		trails = on;
	}

	public static boolean otherTrails() {
		return otherTrails;
	}

	public static void setOtherTrails(boolean on) {
		otherTrails = on;
	}

	public static void reset() {
		trails = true;
		otherTrails = true;
		for (Size size : Size.values()) {
			size.set(100);
		}
	}

	/** Missing or broken files and values give the defaults. */
	public static void load() {
		reset();
		if (!Files.isRegularFile(file())) {
			return;
		}
		try {
			JsonObject json = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
			trails = bool(json, "trails");
			otherTrails = bool(json, "other_trails");
			for (Size size : Size.values()) {
				JsonElement value = json.get(size.key);
				if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
					size.set(value.getAsDouble());
				}
			}
		} catch (IOException | RuntimeException e) {
			ElementalWings.LOGGER.warn("Could not read {}, using default trail settings", file(), e);
			reset();
		}
	}

	private static boolean bool(JsonObject json, String key) {
		JsonElement value = json.get(key);
		return value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean() || value.getAsBoolean();
	}

	public static void save() {
		JsonObject json = new JsonObject();
		json.addProperty("trails", trails);
		json.addProperty("other_trails", otherTrails);
		for (Size size : Size.values()) {
			json.addProperty(size.key, size.percent);
		}
		try {
			Files.createDirectories(file().getParent());
			Files.writeString(file(), GSON.toJson(json));
		} catch (IOException e) {
			ElementalWings.LOGGER.warn("Could not save {}", file(), e);
		}
	}
}

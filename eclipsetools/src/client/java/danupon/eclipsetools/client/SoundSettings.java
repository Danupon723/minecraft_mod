package danupon.eclipsetools.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import danupon.eclipsetools.EclipseTools;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

/** How loud this player hears the tool sounds. Lives on the client only and changes nothing for others. */
public final class SoundSettings {
	public enum Kind {
		MASTER("tree_fell"), MINING("hammer_smash"), SKILL("ore_sight");

		public final String key = this.name().toLowerCase(Locale.ROOT);
		public final ResourceLocation sample;

		Kind(String sample) {
			this.sample = EclipseTools.id(sample);
		}
	}

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Map<Kind, Float> VOLUMES = new EnumMap<>(Kind.class);

	static {
		reset();
	}

	private SoundSettings() {
	}

	public static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("eclipsetools-client.json");
	}

	public static float get(Kind kind) {
		return VOLUMES.get(kind);
	}

	public static void set(Kind kind, float volume) {
		VOLUMES.put(kind, Float.isFinite(volume) ? Mth.clamp(volume, 0, 1) : 1);
	}

	public static void reset() {
		for (Kind kind : Kind.values()) {
			VOLUMES.put(kind, 1.0F);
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
			for (Kind kind : Kind.values()) {
				JsonElement value = json.get(kind.key);
				if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
					set(kind, value.getAsFloat());
				}
			}
		} catch (IOException | RuntimeException e) {
			EclipseTools.LOGGER.warn("Could not read {}, using default sound volumes", file(), e);
			reset();
		}
	}

	public static void save() {
		JsonObject json = new JsonObject();
		for (Kind kind : Kind.values()) {
			// Rounded, so the file says 0.35 and not 0.3499999940395355.
			json.addProperty(kind.key, Math.round(get(kind) * 100) / 100.0);
		}
		try {
			Files.createDirectories(file().getParent());
			Files.writeString(file(), GSON.toJson(json));
		} catch (IOException e) {
			EclipseTools.LOGGER.warn("Could not save {}", file(), e);
		}
	}

	/** Factor on top of the vanilla sliders: 1 for every sound that is not ours. */
	public static float factor(ResourceLocation sound) {
		if (!sound.getNamespace().equals(EclipseTools.MOD_ID)) {
			return 1;
		}
		String path = sound.getPath();
		// Right-click abilities are skills, everything else happens while breaking blocks.
		Kind kind = switch (path) {
			case "ore_sight", "till", "harvest" -> Kind.SKILL;
			default -> Kind.MINING;
		};
		return get(Kind.MASTER) * get(kind);
	}

	/** Sounds already playing follow a moved slider too. */
	static void applyToPlaying() {
		Minecraft client = Minecraft.getInstance();
		client.getSoundManager().updateSourceVolume(SoundSource.PLAYERS, client.options.getSoundSourceVolume(SoundSource.PLAYERS));
	}
}

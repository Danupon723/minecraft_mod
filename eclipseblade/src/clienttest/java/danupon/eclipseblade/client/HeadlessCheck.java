package danupon.eclipseblade.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import danupon.eclipseblade.EclipseBlade;
import danupon.eclipseblade.ModRegistry;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
import net.minecraft.SharedConstants;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.spongepowered.asm.mixin.MixinEnvironment;

/** Checks the client side without opening a window: it exits before the game's main method runs. Development only. */
public class HeadlessCheck implements PreLaunchEntrypoint {
	private static final List<String> PROBLEMS = new ArrayList<>();

	@Override
	public void onPreLaunch() {
		if (!Boolean.getBoolean("eclipseblade.check")) {
			return;
		}
		try {
			run();
		} catch (Throwable e) {
			e.printStackTrace();
			PROBLEMS.add(e.toString());
		}
		PROBLEMS.forEach(problem -> System.out.println("CHECK PROBLEM: " + problem));
		System.out.println(PROBLEMS.isEmpty() ? "CHECK OK" : "CHECK FAILED");
		System.out.flush();
		Runtime.getRuntime().halt(PROBLEMS.isEmpty() ? 0 : 1);
	}

	private static Path find(String path) {
		return FabricLoader.getInstance().getModContainer(EclipseBlade.MOD_ID).orElseThrow().findPath(path).orElse(null);
	}

	private static Path need(String path) {
		Path found = find(path);
		if (found == null) {
			PROBLEMS.add("missing " + path);
		}
		return found;
	}

	private static JsonObject json(Path path) throws IOException {
		try (Reader reader = Files.newBufferedReader(path)) {
			return JsonParser.parseReader(reader).getAsJsonObject();
		}
	}

	private static List<Path> files(String directory) throws IOException {
		try (Stream<Path> files = Files.list(need(directory))) {
			return files.toList();
		}
	}

	private static void texture(ResourceLocation id) throws IOException {
		if (!id.getNamespace().equals(EclipseBlade.MOD_ID)) {
			return;
		}
		Path path = need("assets/eclipseblade/textures/" + id.getPath() + ".png");
		if (path != null) {
			try (InputStream in = Files.newInputStream(path)) {
				if (ImageIO.read(in) == null) {
					PROBLEMS.add("unreadable " + path);
				}
			}
		}
	}

	private static void run() throws Exception {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();

		new EclipseBlade().onInitialize();
		new EclipseBladeClient().onInitializeClient();
		System.out.println("CHECK common and client initialisers ran");

		String base = "assets/eclipseblade/";
		int models = 0;
		for (Path path : files(base + "models/item")) {
			try (Reader reader = Files.newBufferedReader(path)) {
				BlockModel model = BlockModel.fromStream(reader);
				for (BlockElement element : model.getElements()) {
					element.faces.values().forEach(face -> {
						if (!model.hasTexture(face.texture())) {
							PROBLEMS.add(path + " has no texture " + face.texture());
						}
					});
				}
				for (JsonElement value : json(path).getAsJsonObject("textures").asMap().values()) {
					texture(ResourceLocation.parse(value.getAsString()));
				}
				models++;
			}
		}
		for (ResourceLocation id : List.of(SkillModels.STONE_SPIKE, SkillModels.FIRE_DRAGON, SkillModels.WATER_PRISON)) {
			need(base + "models/" + id.getPath() + ".json");
		}

		int registered = 0;
		JsonObject sounds = json(need(base + "sounds.json"));
		Set<String> english = json(need(base + "lang/en_us.json")).keySet();
		Set<String> thai = json(need(base + "lang/th_th.json")).keySet();
		if (!english.equals(thai)) {
			PROBLEMS.add("lang keys differ");
		}
		Set<String> keys = new TreeSet<>();
		for (ResourceLocation id : BuiltInRegistries.ITEM.keySet()) {
			if (id.getNamespace().equals(EclipseBlade.MOD_ID)) {
				need(base + "models/item/" + id.getPath() + ".json");
				String key = BuiltInRegistries.ITEM.get(id).getDescriptionId();
				keys.addAll(List.of(key, key + ".hit", key + ".finisher"));
				if (BuiltInRegistries.ITEM.get(id) != ModRegistry.ECLIPSE_BLADE) {
					keys.add(key + ".skill");
				}
				registered++;
			}
		}
		for (ResourceLocation id : BuiltInRegistries.PARTICLE_TYPE.keySet()) {
			if (id.getNamespace().equals(EclipseBlade.MOD_ID)) {
				Path path = need(base + "particles/" + id.getPath() + ".json");
				if (path != null) {
					var textures = json(path).getAsJsonArray("textures");
					int wanted = id.getPath().endsWith("_hit") ? 5 : id.getPath().equals("blood_drop") ? 1 : 7;
					if (textures.size() != wanted) {
						PROBLEMS.add(id + " has " + textures.size() + " frames");
					}
					for (JsonElement texture : textures) {
						texture(ResourceLocation.parse(texture.getAsString()).withPrefix("particle/"));
					}
				}
				registered++;
			}
		}
		for (ResourceLocation id : BuiltInRegistries.MOB_EFFECT.keySet()) {
			if (id.getNamespace().equals(EclipseBlade.MOD_ID)) {
				texture(id.withPrefix("mob_effect/"));
				keys.add("effect.eclipseblade." + id.getPath());
			}
		}
		Set<String> events = new TreeSet<>();
		for (ResourceLocation id : BuiltInRegistries.SOUND_EVENT.keySet()) {
			if (id.getNamespace().equals(EclipseBlade.MOD_ID)) {
				events.add(id.getPath());
				System.out.println("CHECK sound " + id.getPath() + " -> " + SwordSounds.groupOf(id.getPath()));
				JsonObject entry = sounds.getAsJsonObject(id.getPath());
				if (entry == null) {
					PROBLEMS.add("sounds.json lacks " + id);
					continue;
				}
				keys.add(entry.get("subtitle").getAsString());
				for (JsonElement sound : entry.getAsJsonArray("sounds")) {
					Path path = need(base + "sounds/" + ResourceLocation.parse(sound.getAsString()).getPath() + ".ogg");
					if (path == null) {
						continue;
					}
					try (InputStream in = Files.newInputStream(path); JOrbisAudioStream stream = new JOrbisAudioStream(in)) {
						int bytes = stream.readAll().remaining();
						if (bytes == 0 || stream.getFormat().getChannels() != 1) {
							PROBLEMS.add(path + " is empty or not mono");
						}
					}
				}
			}
		}
		if (!events.equals(sounds.keySet())) {
			PROBLEMS.add("sound events and sounds.json differ");
		}
		for (Path path : files("data/eclipseblade/damage_type")) {
			String key = "death.attack." + json(path).get("message_id").getAsString();
			keys.addAll(List.of(key, key + ".item"));
		}
		for (SwordSounds.Group group : SwordSounds.Group.values()) {
			keys.add("options.eclipseblade.sounds." + group.key());
		}
		for (String name : List.of("button", "title", "value", "off", "test", "reset")) {
			keys.add("options.eclipseblade.sounds." + name);
		}
		keys.addAll(List.of("message.eclipseblade.no_target", "message.eclipseblade.no_ground"));
		keys.removeAll(english);
		keys.forEach(key -> PROBLEMS.add("no text for " + key));
		System.out.println("CHECK " + models + " models, " + registered + " items and particles, " + events.size() + " sounds, " + english.size() + " texts per language");

		// Volumes: scaling, other namespaces, saving and loading.
		ResourceLocation swing = EclipseBlade.id("fire_swing");
		SwordSounds.set(SwordSounds.Group.MASTER, 50);
		SwordSounds.set(SwordSounds.Group.SWING, 40);
		SwordSounds.set(SwordSounds.Group.BLEED, 0);
		SwordSounds.save();
		SwordSounds.reset();
		SwordSounds.load();
		volume("half of 40%", 0.2F, SwordSounds.volume(swing));
		volume("muted bleed", 0.0F, SwordSounds.volume(EclipseBlade.id("bleed")));
		volume("other group", 0.5F, SwordSounds.volume(EclipseBlade.id("fire_explode")));
		volume("vanilla sound", 1.0F, SwordSounds.volume(ResourceLocation.withDefaultNamespace("entity.pig.ambient")));
		SwordSounds.reset();
		SwordSounds.save();

		// Loads every class that any mixin targets and fails when an injection point is missing.
		MixinEnvironment.getCurrentEnvironment().audit();
		System.out.println("CHECK mixin audit finished");
	}

	private static void volume(String what, float expected, float actual) {
		if (Math.abs(expected - actual) > 1.0E-4F) {
			PROBLEMS.add(what + ": expected " + expected + " but was " + actual);
		}
	}
}

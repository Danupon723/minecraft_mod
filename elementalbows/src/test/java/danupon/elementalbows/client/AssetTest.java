package danupon.elementalbows.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import danupon.elementalbows.Element;
import danupon.elementalbows.ElementalBows;
import danupon.elementalbows.ModRegistry;
import danupon.elementalbows.ModSounds;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.client.sounds.JOrbisAudioStream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Vector3f;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class AssetTest {
	private static final String ASSETS = "/assets/elementalbows/";

	@BeforeAll
	static void start() {
		TestMod.start();
	}

	static InputStream open(String path) {
		InputStream in = ElementalBows.class.getResourceAsStream(path);
		assertNotNull(in, "missing " + path);
		return in;
	}

	static JsonObject json(String path) throws IOException {
		try (var reader = new InputStreamReader(open(path), StandardCharsets.UTF_8)) {
			return JsonParser.parseReader(reader).getAsJsonObject();
		}
	}

	static BlockModel model(String name) throws IOException {
		try (var reader = new InputStreamReader(open(ASSETS + "models/item/" + name + ".json"), StandardCharsets.UTF_8)) {
			return BlockModel.fromStream(reader);
		}
	}

	private static List<String> modelNames() {
		List<String> names = new ArrayList<>();
		for (Element element : Element.values()) {
			String bow = element.key + "_bow";
			names.addAll(List.of(bow, bow + "_pulling_0", bow + "_pulling_1", bow + "_pulling_2"));
		}
		BowModels.all().forEach(id -> names.add(id.getPath().substring("item/".length())));
		return names;
	}

	@Test
	void everyModelAndTextureResolves() throws IOException {
		for (String name : modelNames()) {
			BlockModel model = model(name);
			assertTrue(!model.getElements().isEmpty(), name + " has elements");
			Set<String> used = new TreeSet<>();
			for (BlockElement element : model.getElements()) {
				for (BlockElementFace face : element.faces.values()) {
					used.add(face.texture());
				}
				for (int axis = 0; axis < 3; axis++) {
					assertTrue(element.from.get(axis) >= -16.0F && element.to.get(axis) <= 32.0F, name + " is inside the limits of the format");
				}
			}
			for (String texture : used) {
				ResourceLocation id = model.getMaterial(texture).texture();
				assertEquals(ElementalBows.MOD_ID, id.getNamespace(), name + " " + texture);
				var image = ImageIO.read(open(ASSETS + "textures/" + id.getPath() + ".png"));
				JsonObject animation = json(ASSETS + "textures/" + id.getPath() + ".png.mcmeta").getAsJsonObject("animation");
				assertNotNull(animation, id + " animation");
				int frame = animation.has("height") ? animation.get("height").getAsInt() : image.getWidth();
				assertEquals(0, image.getHeight() % frame, id + " whole frames");
			}
		}
		for (String texture : List.of("particle/mote", "mob_effect/bleeding")) {
			assertNotNull(ImageIO.read(open(ASSETS + "textures/" + texture + ".png")));
		}
		assertEquals(18, ImageIO.read(open(ASSETS + "textures/mob_effect/bleeding.png")).getWidth());
		assertEquals("elementalbows:mote", json(ASSETS + "particles/mote.json").getAsJsonArray("textures").get(0).getAsString());
	}

	/** The last override whose predicates all hold wins, as in ItemOverrides. */
	private static String shown(JsonObject model, float pulling, float pull) {
		String shown = "";
		for (JsonElement entry : model.getAsJsonArray("overrides")) {
			JsonObject predicate = entry.getAsJsonObject().getAsJsonObject("predicate");
			boolean holds = (!predicate.has("pulling") || pulling >= predicate.get("pulling").getAsFloat()) && (!predicate.has("pull") || pull >= predicate.get("pull").getAsFloat());
			if (holds) {
				shown = entry.getAsJsonObject().get("model").getAsString();
			}
		}
		return shown;
	}

	@Test
	void overridesAndEffectChooseTheSameStage() throws IOException {
		for (Element element : Element.values()) {
			JsonObject json = json(ASSETS + "models/item/" + element.key + "_bow.json");
			assertEquals("", shown(json, 0.0F, 0.0F));
			for (int ticks = 0; ticks < element.drawTicks * 2; ticks++) {
				float pull = (float) ticks / element.drawTicks;
				int stage = pull < 0.65F ? 1 : pull < 0.9F ? 2 : 3;
				assertEquals("elementalbows:item/" + element.key + "_bow_pulling_" + (stage - 1), shown(json, 1.0F, pull), element + " " + ticks);
				assertEquals(stage, HeldEffect.stage(element, ticks), element + " effect " + ticks);
			}
		}
	}

	/** Direction of a model axis after the hand transform. */
	private static Vector3f turned(ItemTransform transform, boolean left, float x, float y, float z) {
		PoseStack pose = new PoseStack();
		transform.apply(left, pose);
		return pose.last().pose().transformDirection(new Vector3f(x, y, z)).normalize();
	}

	private static Vector3f point(ItemTransform transform, boolean left, float x, float y, float z) {
		PoseStack pose = new PoseStack();
		transform.apply(left, pose);
		pose.translate(-0.5F, -0.5F, -0.5F);
		return pose.last().pose().transformPosition(new Vector3f(x / 16.0F, y / 16.0F, z / 16.0F));
	}

	private static void close(Vector3f expected, Vector3f actual, float limit, String what) {
		assertTrue(expected.distance(actual) <= limit, what + ": vanilla " + expected + ", ours " + actual);
	}

	@Test
	void bowsAreHeldLikeTheVanillaBow() throws IOException {
		BlockModel vanilla;
		try (var reader = new InputStreamReader(open("/assets/minecraft/models/item/bow.json"), StandardCharsets.UTF_8)) {
			vanilla = BlockModel.fromStream(reader);
		}
		float s = (float) Math.sqrt(0.5);
		for (Element element : Element.values()) {
			for (String suffix : new String[] {"", "_pulling_0", "_pulling_1", "_pulling_2"}) {
				String name = element.key + "_bow" + suffix;
				BlockModel ours = model(name);
				for (ItemDisplayContext context : new ItemDisplayContext[] {ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, ItemDisplayContext.THIRD_PERSON_LEFT_HAND,
						ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, ItemDisplayContext.FIRST_PERSON_LEFT_HAND}) {
					boolean left = context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
					ItemTransform theirs = vanilla.getTransforms().getTransform(context);
					ItemTransform mine = ours.getTransforms().getTransform(context);
					// The vanilla picture shows the arrow flying to its upper left, with the string towards the lower right.
					close(turned(theirs, left, -s, s, 0), turned(mine, left, 1, 0, 0), 0.12F, name + " " + context + " arrow");
					close(turned(theirs, left, s, s, 0), turned(mine, left, 0, 1, 0), 0.2F, name + " " + context + " upper limb");
				}
				// Left and right hand are mirror images.
				for (ItemDisplayContext[] pair : new ItemDisplayContext[][] {{ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, ItemDisplayContext.THIRD_PERSON_LEFT_HAND},
						{ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, ItemDisplayContext.FIRST_PERSON_LEFT_HAND}}) {
					Vector3f right = point(ours.getTransforms().getTransform(pair[0]), false, 20, 14, 8);
					Vector3f left = point(ours.getTransforms().getTransform(pair[1]), true, 20, 14, 8);
					close(new Vector3f(-right.x, right.y, right.z), left, 0.01F, name + " mirrored");
				}
			}
		}
	}

	@Test
	void theArrowTipIsWhereTheLightGathers() throws IOException {
		for (Element element : Element.values()) {
			float tip = -99.0F;
			for (BlockElement part : model(element.key + "_bow_pulling_2").getElements()) {
				if (part.rotation == null && Math.abs((part.from.y + part.to.y) / 2.0F - 8.0F) < 1.5F) {
					tip = Math.max(tip, part.to.x - 8.0F);
				}
			}
			assertEquals(tip, Aura.tip(element), 2.0F, element + " arrow tip");
		}
	}

	@Test
	void everySoundExistsAndDecodes() throws IOException {
		JsonObject sounds = json(ASSETS + "sounds.json");
		Set<String> wanted = new TreeSet<>();
		for (Element element : Element.values()) {
			for (ModSounds.Kind kind : ModSounds.Kind.values()) {
				ResourceLocation id = ModSounds.get(element, kind).getLocation();
				assertTrue(BuiltInRegistries.SOUND_EVENT.containsKey(id), id + " registered");
				wanted.add(id.getPath());
			}
		}
		wanted.add(ModSounds.FULL_DRAW.getLocation().getPath());
		assertEquals(wanted, new TreeSet<>(sounds.keySet()));
		JsonObject english = json(ASSETS + "lang/en_us.json");
		for (String key : wanted) {
			JsonObject sound = sounds.getAsJsonObject(key);
			assertTrue(english.has(sound.get("subtitle").getAsString()), key + " subtitle");
			for (JsonElement entry : sound.getAsJsonArray("sounds")) {
				String name = entry.isJsonObject() ? entry.getAsJsonObject().get("name").getAsString() : entry.getAsString();
				try (JOrbisAudioStream stream = new JOrbisAudioStream(open(ASSETS + "sounds/" + ResourceLocation.parse(name).getPath() + ".ogg"))) {
					assertEquals(1, stream.getFormat().getChannels(), name + " is mono, or it would not come from a place");
					assertTrue(stream.readAll().remaining() > 1000, name + " has sound");
				}
			}
		}
		for (BowSettings.Volume volume : BowSettings.Volume.values()) {
			assertTrue(sounds.has(volume.sample.getPath()), volume + " test sound");
		}
	}

	@Test
	void everyTextIsThereInBothLanguages() throws IOException {
		JsonObject english = json(ASSETS + "lang/en_us.json");
		JsonObject thai = json(ASSETS + "lang/th_th.json");
		assertEquals(english.keySet(), thai.keySet());
		Set<String> keys = new TreeSet<>(List.of("itemGroup.elementalbows", "effect.elementalbows.bleeding"));
		for (String key : List.of("damage", "draw", "hit", "skill", "use", "cooldown", "remaining")) {
			keys.add("tooltip.elementalbows." + key);
		}
		for (String key : List.of("button", "title", "off", "test", "reset", "held_effect")) {
			keys.add("options.elementalbows." + key);
		}
		for (BowSettings.Volume volume : BowSettings.Volume.values()) {
			keys.add("options.elementalbows." + volume.key);
		}
		for (BowSettings.Toggle toggle : BowSettings.Toggle.values()) {
			keys.add("options.elementalbows." + toggle.key);
			keys.add("options.elementalbows." + toggle.key + ".tooltip");
		}
		for (Element element : Element.values()) {
			String item = ModRegistry.bow(element).getDescriptionId();
			keys.addAll(List.of(item, item + ".hit", item + ".skill", item + ".skill.about"));
		}
		for (var type : List.of(ModRegistry.ARROW, ModRegistry.SKILL_ZONE, ModRegistry.GALE_ARROW, ModRegistry.PHOENIX)) {
			keys.add(type.getDescriptionId());
		}
		for (String type : List.of("eclipse_rain", "meteor", "whirlpool", "split_gale", "phoenix_shot", "bleeding")) {
			assertEquals("elementalbows." + type, json("/data/elementalbows/damage_type/" + type + ".json").get("message_id").getAsString());
			for (String suffix : List.of("", ".item", ".player")) {
				keys.add("death.attack.elementalbows." + type + suffix);
			}
		}
		Pattern thaiLetter = Pattern.compile("[\\u0E00-\\u0E7F]");
		Pattern slot = Pattern.compile("%(\\d\\$)?s");
		for (String key : keys) {
			assertTrue(english.has(key), key);
		}
		for (String key : english.keySet()) {
			String en = english.get(key).getAsString();
			String th = thai.get(key).getAsString();
			assertTrue(!en.isBlank() && thaiLetter.matcher(th).find(), key + " is Thai: " + th);
			assertTrue(!thaiLetter.matcher(en).find(), key + " is English: " + en);
			assertEquals(new TreeSet<>(slot.matcher(en).results().map(r -> r.group()).toList()), new TreeSet<>(slot.matcher(th).results().map(r -> r.group()).toList()), key + " placeholders");
		}
	}
}

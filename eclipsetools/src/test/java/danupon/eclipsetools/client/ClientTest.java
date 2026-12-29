package danupon.eclipsetools.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.VertexFormat;
import danupon.eclipsetools.client.SoundSettings.Kind;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import javax.imageio.ImageIO;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Runs inside Fabric's class loader as a client, with mixins applied, but without a window. */
class ClientTest {
	private static final String ASSETS = "/assets/eclipsetools/";
	private static final List<String> TOOLS = List.of("eclipse_pickaxe", "eclipse_axe", "eclipse_shovel", "eclipse_hoe", "eclipse_hammer");
	private static final List<String> SOUNDS = List.of("ore_sight", "tree_fell", "scoop", "till", "harvest", "hammer_smash", "crystal_hit");

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@BeforeEach
	void defaults() {
		SoundSettings.reset();
	}

	private static byte[] bytes(String path) throws Exception {
		try (InputStream stream = ClientTest.class.getResourceAsStream(path)) {
			assertNotNull(stream, path);
			return stream.readAllBytes();
		}
	}

	private static JsonObject json(String path) throws Exception {
		return JsonParser.parseString(new String(bytes(path), StandardCharsets.UTF_8)).getAsJsonObject();
	}

	@Test
	void clientClassesLoadAndMixinIsApplied() throws Exception {
		assertEquals(EnvType.CLIENT, FabricLoader.getInstance().getEnvironmentType());
		for (String name : List.of("EclipseToolsClient", "HammerOutline", "OreSight", "SoundSettings", "SoundSettingsScreen")) {
			Class.forName("danupon.eclipsetools.client." + name, true, ClientTest.class.getClassLoader());
		}
		// defaultRequire 1: loading fails if an injection finds no target.
		assertTrue(Arrays.stream(SoundEngine.class.getDeclaredMethods()).filter(m -> m.getName().contains("eclipsetools$scale")).count() >= 2);
	}

	@Test
	void oreOutlinesIgnoreDepth() {
		assertEquals(VertexFormat.Mode.LINES, OreSight.LINES.mode());
		assertTrue(OreSight.LINES.toString().contains("depth_test[always]"), OreSight.LINES.toString());
	}

	@Test
	void stoneIsNoOre() {
		assertEquals(-1, OreSight.colorOf(Blocks.STONE.defaultBlockState()));
		assertTrue(OreSight.colorOf(Blocks.ANCIENT_DEBRIS.defaultBlockState()) != -1);
	}

	@Test
	void soundVolumes() throws Exception {
		assertEquals(1, SoundSettings.factor(ResourceLocation.parse("minecraft:block.stone.break")));
		SoundSettings.set(Kind.MASTER, 0.5F);
		SoundSettings.set(Kind.MINING, 0.5F);
		SoundSettings.set(Kind.SKILL, 0);
		assertEquals(0.25F, SoundSettings.factor(ResourceLocation.parse("eclipsetools:hammer_smash")));
		assertEquals(0, SoundSettings.factor(ResourceLocation.parse("eclipsetools:ore_sight")));
		assertEquals(1, SoundSettings.factor(ResourceLocation.parse("eclipsearmor:set_equip")));
		SoundSettings.save();
		assertEquals("eclipsetools-client.json", SoundSettings.file().getFileName().toString());
		SoundSettings.reset();
		SoundSettings.load();
		assertEquals(0.5F, SoundSettings.get(Kind.MASTER));
		assertEquals(0, SoundSettings.get(Kind.SKILL));
		Files.writeString(SoundSettings.file(), "{ broken");
		SoundSettings.load();
		assertEquals(1, SoundSettings.get(Kind.MASTER));
		Files.delete(SoundSettings.file());
		for (Kind kind : Kind.values()) {
			assertTrue(SOUNDS.contains(kind.sample.getPath()));
		}
	}

	@Test
	void soundButtonStaysClearOfTheTitle() {
		for (int width = 320; width <= 1920; width++) {
			int button = EclipseToolsClient.soundButtonWidth(width);
			assertTrue(button >= 60 && width - 6 - button >= width / 2 + 70, "width " + width);
		}
	}

	@Test
	void modelsAndTexturesResolve() throws Exception {
		for (String tool : TOOLS) {
			String text = new String(bytes(ASSETS + "models/item/" + tool + ".json"), StandardCharsets.UTF_8);
			BlockModel model = BlockModel.fromStream(new StringReader(text));
			assertFalse(model.getElements().isEmpty(), tool);
			assertTrue(model.getTransforms().hasTransform(ItemDisplayContext.GUI), tool);
			for (var texture : json(ASSETS + "models/item/" + tool + ".json").getAsJsonObject("textures").entrySet()) {
				ResourceLocation id = ResourceLocation.parse(texture.getValue().getAsString());
				BufferedImage image = ImageIO.read(new java.io.ByteArrayInputStream(bytes("/assets/" + id.getNamespace() + "/textures/" + id.getPath() + ".png")));
				assertEquals(0, image.getHeight() % image.getWidth(), "animation frames of " + id);
				assertTrue(json("/assets/" + id.getNamespace() + "/textures/" + id.getPath() + ".png.mcmeta").has("animation"));
			}
		}
		assertNotNull(ImageIO.read(new java.io.ByteArrayInputStream(bytes(ASSETS + "icon.png"))));
	}

	@Test
	void soundsAndLanguagesResolve() throws Exception {
		JsonObject sounds = json(ASSETS + "sounds.json");
		assertEquals(Set.copyOf(SOUNDS), sounds.keySet());
		JsonObject english = json(ASSETS + "lang/en_us.json");
		JsonObject thai = json(ASSETS + "lang/th_th.json");
		assertEquals(english.keySet(), thai.keySet());
		for (String id : SOUNDS) {
			assertTrue(english.has(sounds.getAsJsonObject(id).get("subtitle").getAsString()), id);
			byte[] ogg = bytes(ASSETS + "sounds/" + id + ".ogg");
			assertEquals("OggS", new String(ogg, 0, 4, StandardCharsets.US_ASCII));
			assertEquals("vorbis", new String(ogg, 29, 6, StandardCharsets.US_ASCII), id);
			// Only mono sounds have a direction and get quieter with distance.
			assertEquals(1, ogg[39], id + " channels");
		}
		int[] lines = {4, 3, 3, 2, 3};
		for (int i = 0; i < lines.length; i++) {
			assertTrue(english.has("item.eclipsetools." + TOOLS.get(i)));
			for (int line = 1; line <= lines[i]; line++) {
				assertTrue(english.has("tooltip.eclipsetools." + TOOLS.get(i) + "." + line));
			}
		}
		for (Kind kind : Kind.values()) {
			assertTrue(english.has("options.eclipsetools." + kind.key));
		}
		for (String key : List.of("button", "title", "test", "reset", "off")) {
			assertTrue(english.has("options.eclipsetools." + key));
		}
		assertTrue(english.has("itemGroup.eclipsetools"));
	}
}

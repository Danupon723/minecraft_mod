package danupon.elementalbows.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import danupon.elementalbows.Element;
import danupon.elementalbows.ElementalBows;
import danupon.elementalbows.ModRegistry;
import danupon.elementalbows.client.BowSettings.Toggle;
import danupon.elementalbows.client.BowSettings.Volume;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.spongepowered.asm.mixin.MixinEnvironment;

class ClientLogicTest {
	@BeforeAll
	static void start() {
		TestMod.start();
	}

	@BeforeEach
	void defaults() {
		BowSettings.reset();
	}

	/** Collects what is written to a buffer. */
	private static final class Recorder implements VertexConsumer {
		final List<Vector3f> points = new ArrayList<>();
		final List<Integer> colors = new ArrayList<>();
		int calls;

		@Override
		public VertexConsumer addVertex(float x, float y, float z) {
			this.points.add(new Vector3f(x, y, z));
			return this;
		}

		@Override
		public VertexConsumer setColor(int r, int g, int b, int a) {
			this.colors.add(a << 24 | r << 16 | g << 8 | b);
			this.calls++;
			return this;
		}

		@Override
		public VertexConsumer setUv(float u, float v) {
			assertTrue(u >= 0 && u <= 1 && v >= 0 && v <= 1);
			this.calls++;
			return this;
		}

		@Override
		public VertexConsumer setUv1(int u, int v) {
			this.calls++;
			return this;
		}

		@Override
		public VertexConsumer setUv2(int u, int v) {
			assertEquals(240, u);
			assertEquals(240, v);
			this.calls++;
			return this;
		}

		@Override
		public VertexConsumer setNormal(float x, float y, float z) {
			assertEquals(1.0F, Math.sqrt(x * x + y * y + z * z), 0.001F);
			this.calls++;
			return this;
		}
	}

	/** Loads and transforms every mixin target. With countInjections an injection that finds nothing is an error, also an optional one. */
	@Test
	void everyMixinFindsItsPlace() throws Exception {
		assertEquals("true", System.getProperty("mixin.debug.countInjections"));
		for (Class<?> target : new Class<?>[] {AbstractClientPlayer.class, ItemInHandRenderer.class, SoundEngine.class}) {
			Class.forName(target.getName(), true, target.getClassLoader());
			long ours = java.util.Arrays.stream(target.getDeclaredMethods()).filter(method -> method.getName().contains("elementalbows$")).count();
			assertTrue(ours > 0, target + " has our code: " + ours);
		}
		MixinEnvironment.getCurrentEnvironment().audit();
		System.out.println("mixins checked with: " + FabricLoader.getInstance().getAllMods().stream().map(mod -> mod.getMetadata().getId()).filter(id -> id.startsWith("ecl") || id.startsWith("elem")).sorted().toList());
		for (Class<?> target : new Class<?>[] {ItemInHandRenderer.class, SoundEngine.class}) {
			System.out.println(target.getSimpleName() + ": " + java.util.Arrays.stream(target.getDeclaredMethods()).map(java.lang.reflect.Method::getName).filter(name -> name.contains("$ecl") || name.contains("$elem")).sorted().toList());
		}
	}

	@Test
	void auraIsTheOneOfTheViewer() throws Exception {
		JsonArray cases;
		try (var reader = new InputStreamReader(ClientLogicTest.class.getResourceAsStream("/aura.json"), StandardCharsets.UTF_8)) {
			cases = JsonParser.parseReader(reader).getAsJsonArray();
		}
		assertEquals(5 * 7 * 5, cases.size());
		int[] compared = new int[1];
		for (JsonElement entry : cases) {
			JsonObject wanted = entry.getAsJsonObject();
			Element element = Element.valueOf(wanted.get("element").getAsString().toUpperCase(java.util.Locale.ROOT));
			double t = wanted.get("t").getAsDouble();
			int stage = wanted.get("stage").getAsInt();
			String what = element + " t=" + t + " stage=" + stage;
			List<double[]> got = new ArrayList<>();
			Aura.Sink sink = (x, y, z, size, color) -> got.add(new double[] {x, y, z, size, color});
			if (stage == 4) {
				Aura.gather(element, t, 1.0, sink);
				got.forEach(mote -> mote[0] -= Aura.tip(element));
			} else {
				Aura.emit(element, t, Aura.CHARGE[stage], sink);
			}
			JsonArray motes = wanted.getAsJsonArray("motes");
			assertEquals(motes.size(), got.size(), what);
			for (int i = 0; i < got.size(); i++) {
				for (int k = 0; k < 5; k++) {
					assertEquals(motes.get(i).getAsJsonArray().get(k).getAsDouble(), got.get(i)[k], 1.0E-6, what + " mote " + i + " value " + k);
					compared[0]++;
				}
			}
		}
		System.out.println("aura: " + compared[0] + " values equal to viewer.js");
	}

	@Test
	void clockNeverJumps() {
		HeldEffect.Clock clock = new HeldEffect.Clock();
		assertEquals(0.0, clock.advance(5_000_000_000L, 0.0, false));
		assertEquals(0.02, clock.advance(5_020_000_000L, 0.0, false), 1e-9);
		assertEquals(0.02 + 0.02 * 2.4, clock.advance(5_040_000_000L, 1.0, false), 1e-9);
		double before = clock.advance(5_040_000_000L, 0.0, false);
		assertEquals(before + 0.05, clock.advance(90_000_000_000L, 0.0, false), 1e-9);
		assertEquals(before + 0.05, clock.advance(90_010_000_000L, 0.0, true), 1e-9);
	}

	private static Recorder draw(Element element, double t, Matrix4f pose, Matrix4f view) {
		Recorder recorder = new Recorder();
		HeldEffect.Drawer drawer = new HeldEffect.Drawer();
		drawer.begin(pose, recorder, view, element == Element.EARTH);
		Aura.emit(element, t, 1.0, drawer);
		Aura.gather(element, t, 2.0, drawer);
		drawer.end();
		return recorder;
	}

	@Test
	void motesAreCompleteCubesOfTheRightSize() {
		assertEquals(DefaultVertexFormat.NEW_ENTITY, Cubes.LAYER.format());
		assertTrue(Cubes.LAYER instanceof RenderType);
		Recorder one = new Recorder();
		Cubes.add(new Matrix4f(), one, 1, 2, 3, 0.5F, 0x123456, 0.0F);
		assertEquals(24, one.points.size());
		assertEquals(24 * 5, one.calls, "color, two overlays or lights, texture and normal for every corner");
		for (Vector3f point : one.points) {
			assertEquals(0.25F, Math.abs(point.x - 1), 1e-5);
			assertEquals(0.25F, Math.abs(point.y - 2), 1e-5);
			assertEquals(0.25F, Math.abs(point.z - 3), 1e-5);
		}
		assertEquals(8, one.points.stream().distinct().count());
		for (int i = 0; i < 24; i += 4) {
			// Flat, all the way round, and facing outwards.
			Vector3f a = one.points.get(i), b = one.points.get(i + 1), c = one.points.get(i + 2), d = one.points.get(i + 3);
			Vector3f normal = new Vector3f(b).sub(a).cross(new Vector3f(c).sub(b));
			Vector3f out = new Vector3f(a).add(c).mul(0.5F).sub(1, 2, 3);
			assertTrue(normal.dot(out) > 0, "face " + i / 4 + " faces outwards");
			assertEquals(0.5F, a.distance(b), 1e-5);
			assertEquals(0.5F, c.distance(d), 1e-5);
		}
		assertTrue(one.colors.stream().allMatch(color -> color == 0xFF123456));
	}

	@Test
	void firstPersonHasHalfTheMotesAndAClearView() {
		Matrix4f pose = new Matrix4f().translation(0.3F, -0.2F, -0.8F).rotateY((float) Math.toRadians(90)).scale(0.4F / 16);
		Matrix4f view = new Matrix4f();
		for (Element element : Element.values()) {
			for (double t = 0; t < 6; t += 0.37) {
				int all = draw(element, t, pose, null).points.size() / 24;
				Recorder first = draw(element, t, pose, view);
				int half = first.points.size() / 24;
				assertTrue(half * 2 <= all + 4, element + " " + half + " of " + all);
				for (int i = 0; i < first.points.size(); i += 24) {
					Vector3f center = new Vector3f();
					first.points.subList(i, i + 24).forEach(center::add);
					center.div(24);
					assertTrue(center.z < 0 && Math.hypot(center.x, center.y) / -center.z > 0.19, "in the middle of the view: " + center);
				}
			}
		}
	}

	@Test
	void strengthLeavesOutMotesEvenly() {
		for (int percent : new int[] {0, 25, 50, 75, 100}) {
			int shown = 0;
			int shownFirstPerson = 0;
			for (int i = 0; i < 200; i++) {
				if (HeldEffect.Drawer.chosen(i, percent)) {
					shown++;
					shownFirstPerson += i % 2 == 0 ? 1 : 0;
				}
			}
			assertEquals(percent * 2, shown, 2);
			assertEquals(percent, shownFirstPerson, 2);
		}
	}

	@Test
	void projectilesPointWhereTheyFly() {
		for (Vec3 motion : List.of(new Vec3(0, 0, 3), new Vec3(3, 0, 0), new Vec3(-1, 0, -2), new Vec3(1, 2, -0.5), new Vec3(-2, -1, 0.3), new Vec3(0, -3, 0.001))) {
			PoseStack pose = new PoseStack();
			ArrowRenderers.aim(pose, motion);
			Vector3f nose = pose.last().pose().transformDirection(new Vector3f(1, 0, 0));
			assertTrue(nose.distance(motion.normalize().toVector3f()) < 0.01F, motion + " but " + nose);
			// The top stays on top, also for the phoenix.
			assertTrue(pose.last().pose().transformDirection(new Vector3f(0, 1, 0)).y >= -0.001F);
		}
	}

	@Test
	void fallingArrowsLandOnTheirWave() {
		assertEquals(-1.0F, SkillZoneRenderer.fallHeight(0, 10, 12));
		assertEquals(12.0F, SkillZoneRenderer.fallHeight(2, 10, 12), 1e-4);
		assertEquals(6.0F, SkillZoneRenderer.fallHeight(6, 10, 12), 1e-4);
		assertEquals(0.0F, SkillZoneRenderer.fallHeight(10, 10, 12), 1e-4);
		assertEquals(0.0F, SkillZoneRenderer.fallHeight(15, 10, 12), 1e-4);
		assertEquals(-1.0F, SkillZoneRenderer.fallHeight(17, 10, 12));
	}

	@Test
	void pullIsRegisteredForEveryBow() {
		ElementalBowsClient.registerPull();
		for (Element element : Element.values()) {
			ItemStack stack = new ItemStack(ModRegistry.bow(element));
			for (String name : new String[] {"pull", "pulling"}) {
				var property = ItemProperties.getProperty(stack, ResourceLocation.withDefaultNamespace(name));
				assertEquals(0.0F, property.call(stack, null, null, 0), "in a chest or as an icon");
			}
		}
	}

	@Test
	void cooldownCountsDownAndIsForgottenOnLeaving() {
		ClientCooldowns.set(1, 40, 300);
		assertFalse(ClientCooldowns.isReady(Element.EARTH));
		assertTrue(ClientCooldowns.isReady(Element.FIRE));
		assertEquals(1.0F - 40.0F / 300.0F, ClientCooldowns.progress(Element.EARTH, 0), 1e-4);
		for (int i = 0; i < 39; i++) {
			ClientCooldowns.tick();
		}
		assertEquals(1, ClientCooldowns.remaining(Element.EARTH));
		ClientCooldowns.tick();
		assertTrue(ClientCooldowns.isReady(Element.EARTH));
		ClientCooldowns.set(4, 100, 0);
		ClientCooldowns.set(77, 100, 100);
		ClientCooldowns.set(-1, 100, 100);
		assertEquals(0.0F, ClientCooldowns.progress(Element.FIRE, 0));
		ClientCooldowns.clear();
		assertTrue(ClientCooldowns.isReady(Element.FIRE));
	}

	@Test
	void particlesFollowTheVanillaOption() {
		assertEquals(20, Motes.allowed(20, ParticleStatus.ALL));
		assertEquals(10, Motes.allowed(20, ParticleStatus.DECREASED));
		assertEquals(0, Motes.allowed(20, ParticleStatus.MINIMAL));
	}

	@Test
	void settingsAreSavedClampedAndRepaired() throws Exception {
		Files.createDirectories(BowSettings.file().getParent());
		Files.deleteIfExists(BowSettings.file());
		BowSettings.load();
		assertEquals(100, BowSettings.get(Volume.MASTER));
		assertEquals(100, BowSettings.heldEffect());
		assertTrue(BowSettings.is(Toggle.TRAIL));

		BowSettings.set(Volume.DRAW, 0);
		BowSettings.set(Volume.HIT, 250);
		BowSettings.set(Volume.SKILL, -5);
		BowSettings.setHeldEffect(35);
		BowSettings.set(Toggle.FIRST_PERSON, false);
		BowSettings.save();
		BowSettings.reset();
		BowSettings.load();
		assertEquals(0, BowSettings.get(Volume.DRAW));
		assertEquals(100, BowSettings.get(Volume.HIT));
		assertEquals(0, BowSettings.get(Volume.SKILL));
		assertEquals(35, BowSettings.heldEffect());
		assertFalse(BowSettings.is(Toggle.FIRST_PERSON));
		assertTrue(BowSettings.is(Toggle.OTHERS));

		Files.writeString(BowSettings.file(), "{\"master\": 1e9, \"draw\": -3, \"shoot\": \"loud\", \"hit\": 41.6, \"held_effect\": null, \"trail\": 7, \"others\": false}");
		BowSettings.load();
		assertEquals(100, BowSettings.get(Volume.MASTER));
		assertEquals(0, BowSettings.get(Volume.DRAW));
		assertEquals(100, BowSettings.get(Volume.SHOOT));
		assertEquals(42, BowSettings.get(Volume.HIT));
		assertEquals(100, BowSettings.heldEffect());
		assertTrue(BowSettings.is(Toggle.TRAIL));
		assertFalse(BowSettings.is(Toggle.OTHERS));

		for (String broken : List.of("", "{", "[1]", "null", "{\"master\": [}")) {
			Files.writeString(BowSettings.file(), broken);
			BowSettings.set(Volume.MASTER, 3);
			BowSettings.load();
			assertEquals(100, BowSettings.get(Volume.MASTER), broken);
		}
		Files.delete(BowSettings.file());
	}

	@Test
	void volumeAppliesToOurSoundsOnly() {
		BowSettings.set(Volume.MASTER, 50);
		BowSettings.set(Volume.DRAW, 50);
		BowSettings.set(Volume.HIT, 0);
		assertEquals(1.0F, BowSettings.factor(ResourceLocation.withDefaultNamespace("entity.arrow.shoot")));
		assertEquals(1.0F, BowSettings.factor(ResourceLocation.fromNamespaceAndPath("eclipseblade", "fire_hit")));
		assertEquals(0.25F, BowSettings.factor(ElementalBows.id("water_draw")));
		assertEquals(0.25F, BowSettings.factor(ElementalBows.id("full_draw")));
		assertEquals(0.5F, BowSettings.factor(ElementalBows.id("water_shoot")));
		assertEquals(0.0F, BowSettings.factor(ElementalBows.id("fire_hit")));
		assertEquals(0.5F, BowSettings.factor(ElementalBows.id("fire_impact")));
		assertEquals(0.5F, BowSettings.factor(ElementalBows.id("wind_skill")));
	}

	@Test
	void buttonsFitSmallWindows() {
		for (int width = 320; width <= 1000; width += 20) {
			for (int title : new int[] {90, 150, 210}) {
				int button = SettingsEntryPoints.buttonWidth(width, title);
				assertTrue(button == 0 || 6 + button < (width - title) / 2, "clear of the title");
				assertTrue(button <= 100);
			}
		}
		assertTrue(SettingsEntryPoints.buttonWidth(320, 130) >= 60);
		for (int height = 240; height < 800; height += 7) {
			int top = BowSettingsScreen.firstRow(height);
			assertTrue(top - 17 >= 5 && top + BowSettingsScreen.ROWS * 24 <= height, "all rows at " + height);
		}
	}

	@Test
	void hiddenPlayersAreAskedForSafely() {
		var share = FabricLoader.getInstance().getObjectShare();
		assertFalse(ArmorCompat.isCloaked(null));
		share.put(ArmorCompat.IS_CLOAKED, "not a predicate");
		assertFalse(ArmorCompat.isCloaked(null));
		share.put(ArmorCompat.IS_CLOAKED, (Predicate<LivingEntity>) entity -> true);
		assertTrue(ArmorCompat.isCloaked(null));
		share.put(ArmorCompat.IS_CLOAKED, (Predicate<LivingEntity>) entity -> {
			throw new IllegalStateException("test");
		});
		assertFalse(ArmorCompat.isCloaked(null));
		share.put(ArmorCompat.IS_CLOAKED, (Predicate<String>) text -> text.isEmpty());
		assertFalse(ArmorCompat.isCloaked(null));
		share.remove(ArmorCompat.IS_CLOAKED);
		assertFalse(ArmorCompat.isCloaked(null));
	}
}

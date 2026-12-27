package danupon.elementalwings.client;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import danupon.elementalwings.Element;
import danupon.elementalwings.client.TrailSettings.Size;
import danupon.elementalwings.client.mixin.AbstractContainerScreenAccessor;
import danupon.elementalwings.client.mixin.FireworkRocketEntityAccessor;
import danupon.elementalwings.client.mixin.LivingEntityRendererInvoker;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import javax.imageio.ImageIO;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.ElytraLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ClientLogicTest {
	private static final String ASSETS = "/assets/elementalwings/";

	@BeforeAll
	static void bootstrap() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@BeforeEach
	void defaults() {
		TrailSettings.reset();
	}

	/** Remembers everything drawn into it. */
	private static final class Recorder implements VertexConsumer {
		final List<float[]> vertices = new ArrayList<>();
		final List<Integer> colors = new ArrayList<>();
		final List<float[]> normals = new ArrayList<>();
		int lights;

		@Override
		public VertexConsumer addVertex(float x, float y, float z) {
			assertTrue(Float.isFinite(x) && Float.isFinite(y) && Float.isFinite(z), "vertex " + x + " " + y + " " + z);
			this.vertices.add(new float[] {x, y, z});
			return this;
		}

		@Override
		public VertexConsumer setColor(int r, int g, int b, int a) {
			this.colors.add(a << 24 | r << 16 | g << 8 | b);
			return this;
		}

		@Override
		public VertexConsumer setUv(float u, float v) {
			return this;
		}

		@Override
		public VertexConsumer setUv1(int u, int v) {
			return this;
		}

		@Override
		public VertexConsumer setUv2(int u, int v) {
			this.lights += u == 240 && v == 240 ? 1 : 0;
			return this;
		}

		@Override
		public VertexConsumer setNormal(float x, float y, float z) {
			this.normals.add(new float[] {x, y, z});
			return this;
		}
	}

	private static JsonObject json(String path) throws Exception {
		try (InputStream stream = ClientLogicTest.class.getResourceAsStream(path)) {
			assertNotNull(stream, path);
			return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
		}
	}

	private static BufferedImage image(String path) throws Exception {
		try (InputStream stream = ClientLogicTest.class.getResourceAsStream(path)) {
			assertNotNull(stream, path);
			return ImageIO.read(stream);
		}
	}

	// ---- assets and hooks ----

	@Test
	void geometryBuildsCompletely() throws Exception {
		for (Element element : Element.values()) {
			JsonObject json = json(ASSETS + "wing_geometry/" + element.id + ".json");
			int cubes = 0;
			for (var part : json.getAsJsonArray("parts")) {
				cubes += part.getAsJsonObject().getAsJsonArray("cubes").size();
			}
			int[] visited = {0};
			WingModel.get(element).body.visit(new PoseStack(), (pose, path, index, cube) -> visited[0]++);
			assertEquals(cubes, visited[0], element + " cubes");
			assertEquals(json.getAsJsonArray("parts").size(), WingModel.get(element).body.getAllParts().count(), element + " parts");
		}
	}

	@Test
	void texturesAndTranslations() throws Exception {
		for (Element element : Element.values()) {
			for (String name : List.of("_wings", "_wings_glow")) {
				BufferedImage image = image(ASSETS + "textures/entity/wings/" + element.id + name + ".png");
				assertTrue(image.getWidth() == 256 && image.getHeight() == 256, element + name);
				assertTrue(image.getColorModel().hasAlpha(), element + name + " needs transparency");
			}
			BufferedImage icon = image(ASSETS + "textures/item/" + element.id + "_wings.png");
			assertTrue(icon.getWidth() == 32 && icon.getHeight() == 32, element + " icon");
			assertEquals("elementalwings:item/" + element.id + "_wings",
					json(ASSETS + "models/item/" + element.id + "_wings.json").getAsJsonObject("textures").get("layer0").getAsString());
		}
		assertEquals(json(ASSETS + "lang/en_us.json").keySet(), json(ASSETS + "lang/th_th.json").keySet());
	}

	@Test
	void mixinsApply() throws Exception {
		assertTrue(LivingEntityRendererInvoker.class.isAssignableFrom(LivingEntityRenderer.class), "setupRotations invoker");
		assertTrue(FireworkRocketEntityAccessor.class.isAssignableFrom(FireworkRocketEntity.class), "rocket accessor");
		assertTrue(AbstractContainerScreenAccessor.class.isAssignableFrom(AbstractContainerScreen.class), "screen corner");
		assertTrue(Arrays.stream(ElytraLayer.class.getDeclaredMethods()).anyMatch(m -> m.getName().contains("elementalwings$hideElytra")), "elytra hook");
	}

	@Test
	void renderTypesFitTheVertices() {
		RenderType soft = RenderType.entityTranslucentEmissive(ResourceLocation.withDefaultNamespace("textures/misc/white.png"), false);
		assertEquals(DefaultVertexFormat.NEW_ENTITY, soft.format());
		assertEquals(com.mojang.blaze3d.vertex.VertexFormat.Mode.QUADS, soft.mode());
		assertEquals(DefaultVertexFormat.POSITION_COLOR, RenderType.dragonRays().format());
		assertEquals(com.mojang.blaze3d.vertex.VertexFormat.Mode.TRIANGLES, RenderType.dragonRays().mode());
	}

	@Test
	void glowIsNotShaded() {
		Recorder recorder = new Recorder();
		WingModel model = WingModel.get(Element.FIRE);
		model.body.render(new PoseStack(), GlowConsumer.INSTANCE.to(recorder), 0xF000F0, 0);
		assertFalse(recorder.vertices.isEmpty());
		assertEquals(recorder.vertices.size(), recorder.lights);
		recorder.normals.forEach(normal -> assertArrayEquals(new float[] {0, 1, 0}, normal));
	}

	// ---- poses ----

	private static float[] settle(boolean open, boolean fly, boolean dive) {
		Wearer wearer = new Wearer(0);
		for (int i = 0; i < 200; i++) {
			wearer.animate(open, fly, dive, false, 0.01F);
		}
		return wearer.angles;
	}

	private static void within(float value, double middle, double range, String what) {
		assertTrue(Math.abs(value - middle) <= range + 0.01, what + " " + value + " not within " + middle + " +- " + range);
	}

	@Test
	void posesMatchTheSpec() {
		float[] fold = settle(false, false, false);
		within(fold[0], -20, 0, "fold sweep");
		within(fold[1], -2, 1, "fold raise");
		within(fold[2], -68, 0, "fold elbow");
		within(fold[3], -58, 0, "fold wrist");
		float[] open = settle(true, false, false);
		within(open[0], -2, 9, "open sweep");
		within(open[1], 0, 3, "open raise");
		within(open[2], 0, 3, "open elbow");
		within(open[3], 0, 5, "open wrist");
		float[] fly = settle(true, true, false);
		within(fly[0], 4, 5, "fly sweep");
		within(fly[1], -34, 9, "fly raise");
		within(fly[2], 4, 8, "fly elbow");
		within(fly[3], -14, 10, "fly wrist");
		float[] dive = settle(true, true, true);
		within(dive[0], -14, 0, "dive sweep");
		within(dive[1], -50, 0, "dive raise");
	}

	@Test
	void blendingIsSmoothAndIgnoresTheFrameRate() {
		Wearer slow = new Wearer(7);
		Wearer fast = new Wearer(7);
		float[] last = fast.angles.clone();
		for (int i = 0; i < 1000; i++) {
			// Take off at 0 s, dive at 2 s, land at 3.5 s.
			boolean up = i < 700;
			boolean dive = i >= 400 && i < 700;
			fast.animate(up, up, dive, false, 0.005F);
			for (int joint = 0; joint < 4; joint++) {
				assertTrue(Math.abs(fast.angles[joint] - last[joint]) < 4, "jump of " + (fast.angles[joint] - last[joint]) + " at " + i);
			}
			last = fast.angles.clone();
			if (i % 10 == 9) {
				slow.animate(up, up, dive, false, 0.05F);
				for (int joint = 0; joint < 4; joint++) {
					// The beat slows down over the dive, so the phase may differ a little between frame rates.
					assertEquals(fast.angles[joint], slow.angles[joint], 1.5, "joint " + joint + " at " + i);
				}
			}
		}
	}

	// ---- wing tips ----

	/** As LivingEntityRenderer does it: turn, tip forward, then flip into model space. */
	private static PoseStack wearer(float yaw, float pitch, float roll) {
		PoseStack pose = new PoseStack();
		pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
		pose.mulPose(Axis.XP.rotationDegrees(pitch));
		pose.mulPose(Axis.YP.rotationDegrees(roll));
		pose.scale(-0.9375F, -0.9375F, 0.9375F);
		pose.translate(0, -1.501F, 0);
		return pose;
	}

	@Test
	void tipsFollowTheDrawnModel() {
		float[][] poses = {settle(false, false, false), settle(true, false, false), settle(true, true, false), settle(true, true, true)};
		for (Element element : Element.values()) {
			WingModel model = WingModel.get(element);
			for (float[] angles : poses) {
				for (float yaw : new float[] {0, 37, 90, 180, -120}) {
					for (float pitch : new float[] {0, -90, -45, -150}) {
						model.body.resetPose();
						model.pose(angles);
						PoseStack pose = wearer(yaw, pitch, 15);
						Vector3f[] tips = {new Vector3f(), new Vector3f()};
						model.tip(pose, 0, tips[0]);
						model.tip(pose, 1, tips[1]);
						// The matrices the hand cubes are really drawn with.
						Map<String, Vector3f> drawn = new HashMap<>();
						model.body.visit(pose, (last, path, index, cube) -> {
							if (path.endsWith("/wing_right_hand") || path.endsWith("/wing_left_hand")) {
								float x = path.endsWith("/wing_right_hand") ? -19 : 19;
								drawn.put(path.substring(path.lastIndexOf('/') + 1), last.pose().transformPosition(x / 16, -9 / 16.0F, 0, new Vector3f()));
							}
						});
						assertEquals(2, drawn.size());
						assertTrue(tips[0].distance(drawn.get("wing_right_hand")) < 1.0E-4, element + " right tip");
						assertTrue(tips[1].distance(drawn.get("wing_left_hand")) < 1.0E-4, element + " left tip");
						assertTrue(pose.clear(), "pose stack must be left as it was");
					}
				}
			}
		}
	}

	@Test
	void tipsAreMirroredAndOnTheWings() {
		for (Element element : Element.values()) {
			WingModel model = WingModel.get(element);
			model.body.resetPose();
			model.pose(settle(true, false, false));
			PoseStack south = wearer(0, 0, 0); // Facing +z, so the right hand is towards -x.
			Vector3f right = new Vector3f();
			Vector3f left = new Vector3f();
			model.tip(south, 0, right);
			model.tip(south, 1, left);
			assertTrue(right.x < -1 && left.x > 1, element + " sides: " + right + " " + left);
			assertTrue(right.y > 1 && right.z < 0, element + " tip should be up and behind the back: " + right);
			assertEquals(-right.x, left.x, 1.0E-4);
			assertEquals(right.y, left.y, 1.0E-4);
			assertEquals(right.z, left.z, 1.0E-4);
			Recorder recorder = new Recorder();
			model.body.render(south, recorder, 0, 0);
			double nearest = recorder.vertices.stream().mapToDouble(v -> right.distance(v[0], v[1], v[2])).min().orElseThrow();
			assertTrue(nearest < 0.35, element + " tip floats " + nearest + " blocks off the wing");
// SPEC.md puts the tip 19, 9 px from the wrist. That is the upper corner of the wing: earth's lower slabs reach further out.
			double[] wrist = new double[1];
			model.body.visit(south, (last, path, index, cube) -> {
				if (path.endsWith("/wing_right_hand")) {
					wrist[0] = right.distance(last.pose().transformPosition(new Vector3f()));
				}
			});
			assertEquals(Math.hypot(19, 9) / 16 * 0.9375, wrist[0], 1.0E-4, element + " tip distance from the wrist");
		}
	}

	// ---- trails ----

	private static final Vec3 CAMERA = new Vec3(1000, 104, -3000);
	private static final float FRAME = 1 / 60.0F;

	/** Flies along +z at 30 blocks/s, far from the origin, with tips 2 blocks to each side. */
	private static final class Flight {
		final Trail trail = new Trail();
		final Vector3f[] tips = {new Vector3f(-2, 1, 0), new Vector3f(2, 1, 0)};
		double now = 5;
		double z = -3000;
		float speed = 30;
		Vec3 camera = CAMERA;

		void fly(Element element, int frames) {
			for (int i = 0; i < frames; i++) {
				this.now += FRAME;
				this.z += this.speed * FRAME;
				this.trail.emit(element, this.now, FRAME, this.speed, 1, 1000, 100, this.z, this.tips);
				this.trail.advance(this.now);
			}
		}

		void rest(int frames) {
			for (int i = 0; i < frames; i++) {
				this.now += FRAME;
				this.trail.advance(this.now);
			}
		}

		Recorder layer(int layer) {
			Recorder recorder = new Recorder();
			if (this.trail.prepare(this.camera)) {
				this.trail.drawLayer(layer, recorder);
			}
			return recorder;
		}

		int bits() {
			Recorder recorder = new Recorder();
			if (this.trail.prepare(this.camera)) {
				this.trail.drawBits(this.camera, recorder);
			}
			return recorder.vertices.size() / 4;
		}
	}

	private static int alpha(int argb) {
		return argb >>> 24;
	}

	@Test
	void trailStartsAtTheTipsAndStaysBehind() {
		for (Element element : Element.values()) {
			Flight flight = new Flight();
			flight.fly(element, 240);
			Recorder core = flight.layer(0);
			assertEquals(0, core.vertices.size() % 4);
			double head = core.vertices.stream().mapToDouble(v -> v[2]).max().orElseThrow();
			assertEquals(flight.z - CAMERA.z, head, 0.05, element + " newest point is at the wing tip right now");
			// A 2.1 s trail at 30 blocks/s, 2.6 s for wind.
			double length = head - core.vertices.stream().mapToDouble(v -> v[2]).min().orElseThrow();
			assertEquals(element == Element.WIND ? 78 : 63, length, 2, element + " length");
			for (float[] v : core.vertices) {
				double fromTip = Math.hypot(Math.abs(v[0]) - 2, v[1] - (101 - CAMERA.y));
				assertTrue(fromTip < 1.4, element + " strays " + fromTip + " blocks");
			}
			assertTrue(core.vertices.stream().anyMatch(v -> v[0] < -1) && core.vertices.stream().anyMatch(v -> v[0] > 1), "both wings");
			core.normals.forEach(normal -> assertArrayEquals(new float[] {0, 1, 0}, normal));
			assertEquals(core.vertices.size(), core.lights, "full bright");
		}
	}

	@Test
	void alphaFadesInAtTheTipAndOutAtTheEnd() {
		Flight flight = new Flight();
		flight.fly(Element.EARTH, 240);
		flight.camera = new Vec3(1000, 104, flight.z - 30); // Near enough that the distance fades nothing.
		Recorder core = flight.layer(0);
		double head = 30;
		int strongest = core.colors.stream().mapToInt(ClientLogicTest::alpha).max().orElseThrow();
		assertTrue(strongest > 210, "strongest " + strongest);
		for (int i = 0; i < core.vertices.size(); i++) {
			double g = (head - core.vertices.get(i)[2]) / 63;
			int alpha = alpha(core.colors.get(i));
			assertEquals(Math.pow(1 - Math.min(1, g), 1.4) * Math.min(1, 14 * g) * 255, alpha, 9, "alpha at age " + g);
		}
	}

	@Test
	void slowFlightShowsNothing() {
		Flight slow = new Flight();
		slow.speed = 7;
		slow.fly(Element.WATER, 200);
		assertTrue(slow.layer(0).colors.stream().allMatch(c -> alpha(c) == 0));
		assertEquals(0, slow.bits());
		Flight half = new Flight();
		half.speed = 12;
		half.fly(Element.WATER, 200);
		int strongest = half.layer(0).colors.stream().mapToInt(ClientLogicTest::alpha).max().orElseThrow();
		assertTrue(strongest > 95 && strongest < 128, "half strength, was " + strongest);
	}

	@Test
	void middleLayerFacesTheCamera() {
		// The additive render type culls back faces, so a single one would be a hole. Seen from beside, above and right behind.
		for (Element element : Element.values()) {
			for (double[] view : new double[][] {{0, 4, -120}, {0, 4, -65}, {-2, 1.05, -70}, {20, 0, -30}, {-15, -10, 5}}) {
				Flight flight = new Flight();
				flight.fly(element, 240);
				flight.camera = new Vec3(1000 + view[0], 100 + view[1], flight.z + view[2]);
				Recorder middle = flight.layer(1);
				assertTrue(middle.vertices.size() > 300 && middle.vertices.size() % 3 == 0);
				for (int i = 0; i < middle.vertices.size(); i += 3) {
					Vector3f a = new Vector3f(middle.vertices.get(i));
					Vector3f ab = new Vector3f(middle.vertices.get(i + 1)).sub(a);
					Vector3f ac = new Vector3f(middle.vertices.get(i + 2)).sub(a);
					assertTrue(ab.cross(ac).dot(a) <= 1.0E-4, element + " triangle " + i / 3 + " faces away"); // The camera is at the origin.
				}
			}
		}
	}

	@Test
	void farPartsAreLeftOutAndNearPartsStay() {
		Flight flight = new Flight();
		flight.fly(Element.EARTH, 240);
		flight.camera = new Vec3(1000, 101, flight.z - 150); // The flyer is out of range, the end of the trail is 87 blocks away.
		Recorder core = flight.layer(0);
		assertFalse(core.vertices.isEmpty(), "the near end must not vanish with the flyer");
		for (int i = 0; i < core.vertices.size(); i++) {
			assertTrue(new Vector3f(core.vertices.get(i)).length() < 128 || alpha(core.colors.get(i)) == 0, "visible beyond 128 blocks");
		}
		assertTrue(flight.bits() > 0);
	}

	@Test
	void oldTrailFadesAfterLandingAndANewOneIsSeparate() {
		Flight flight = new Flight();
		flight.fly(Element.FIRE, 200);
		int before = flight.layer(0).colors.stream().mapToInt(ClientLogicTest::alpha).sum();
		flight.rest(30);
		int later = flight.layer(0).colors.stream().mapToInt(ClientLogicTest::alpha).sum();
		assertTrue(later > 0 && later < before, "fading: " + before + " to " + later);
		// Take off again somewhere else: no ribbon may span the gap.
		flight.z += 40;
		flight.fly(Element.FIRE, 20);
		noLongQuads(flight.layer(0));
		flight.rest(140);
		assertFalse(flight.trail.prepare(flight.camera), "all gone after its life");
	}

	@Test
	void teleportDoesNotDrawALine() {
		Flight flight = new Flight();
		flight.fly(Element.WIND, 100);
		flight.z += 60;
		flight.fly(Element.WIND, 30);
		noLongQuads(flight.layer(0));
	}

	private static void noLongQuads(Recorder recorder) {
		assertFalse(recorder.vertices.isEmpty());
		for (int i = 0; i < recorder.vertices.size(); i += 4) {
			double span = new Vector3f(recorder.vertices.get(i)).distance(new Vector3f(recorder.vertices.get(i + 1)));
			assertTrue(span < 3, "a piece of ribbon is " + span + " blocks long");
		}
	}

	@Test
	void limits() {
		Flight flight = new Flight();
		Size.LENGTH.set(200);
		Size.WIDTH.set(200);
		flight.speed = 60;
		flight.fly(Element.WIND, 900);
		flight.camera = new Vec3(1000, 104, flight.z - 30); // Keeps up with a flight of 900 blocks.
		int quads = flight.layer(0).vertices.size() / 4;
		assertTrue(quads > 100 && quads <= 2 * 91 * 4, "quads " + quads);
		int faces = flight.bits();
		assertTrue(faces > 100 && faces <= 160 * 3, "a cube shows at most 3 faces, 160 cubes at most: " + faces);
		flight.camera = new Vec3(1000, 104, flight.z + 130); // Just past the limit, ahead of the newest point.
		assertFalse(flight.trail.prepare(flight.camera), "nothing beyond 128 blocks");
	}

	@Test
	void bitsFollowTheirAmount() {
		Flight none = new Flight();
		for (int i = 0; i < 200; i++) {
			none.now += FRAME;
			none.z += 30 * FRAME;
			none.trail.emit(Element.FIRE, none.now, FRAME, 30, 0, 1000, 100, none.z, none.tips);
			none.trail.advance(none.now);
		}
		assertEquals(0, none.bits());
	}

	@Test
	void changingElementsStartsOver() {
		Flight flight = new Flight();
		flight.fly(Element.FIRE, 100);
		flight.fly(Element.WATER, 1);
		assertTrue(flight.layer(0).vertices.isEmpty(), "no water-coloured rest of a fire trail");
		flight.fly(Element.WATER, 60);
		assertTrue(flight.layer(2).colors.stream().allMatch(c -> (c & 0xFFFFFF) == 0x1C62B0));
	}

	// ---- settings and the armor mod ----

	@Test
	void settingsSurviveAndBrokenFilesDoNotHurt() throws Exception {
		TrailSettings.setTrails(false);
		TrailSettings.setOtherTrails(false);
		Size.LENGTH.set(155);
		Size.WIDTH.set(50);
		Size.BITS.set(0);
		TrailSettings.save();
		TrailSettings.reset();
		assertEquals(100, Size.LENGTH.percent());
		TrailSettings.load();
		assertTrue(!TrailSettings.trails() && !TrailSettings.otherTrails());
		assertArrayEquals(new int[] {155, 50, 0}, Arrays.stream(Size.values()).mapToInt(Size::percent).toArray());

		Files.writeString(TrailSettings.file(), "{\"length\": 99999, \"width\": -3, \"bits\": \"many\", \"trails\": 7, \"other_trails\": false}");
		TrailSettings.load();
		assertArrayEquals(new int[] {200, 50, 100}, Arrays.stream(Size.values()).mapToInt(Size::percent).toArray());
		assertTrue(TrailSettings.trails() && !TrailSettings.otherTrails());
		for (String broken : new String[] {"", "[]", "{\"length\":", "\u0000", "null", "{\"length\": 1e999}"}) {
			Files.writeString(TrailSettings.file(), broken);
			TrailSettings.load();
			assertEquals(100, Size.WIDTH.percent(), "after " + broken);
			assertTrue(TrailSettings.trails());
			assertTrue(Size.LENGTH.percent() >= 50 && Size.LENGTH.percent() <= 200);
		}
		Files.delete(TrailSettings.file());
		TrailSettings.load();
		assertEquals(100, Size.LENGTH.percent());
	}

	@Test
	void armorModMayBeMissingLateOrBroken() {
		var share = FabricLoader.getInstance().getObjectShare();
		ArmorCompat.init();
		assertTrue(share.get("elementalwings:is_wearing") instanceof Predicate<?>);
		share.remove("eclipsearmor:is_cloaked");
		assertFalse(ArmorCompat.isCloaked(null));
		share.put("eclipsearmor:is_cloaked", "not a predicate");
		assertFalse(ArmorCompat.isCloaked(null));
		share.put("eclipsearmor:is_cloaked", (Predicate<LivingEntity>) entity -> true);
		assertTrue(ArmorCompat.isCloaked(null));
		share.put("eclipsearmor:is_cloaked", (Predicate<LivingEntity>) entity -> {
			throw new IllegalStateException("broken on purpose");
		});
		assertFalse(ArmorCompat.isCloaked(null));
		assertFalse(ArmorCompat.isCloaked(null));
		share.remove("eclipsearmor:is_cloaked");
	}
}

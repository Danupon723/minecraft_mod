package danupon.elementalwings.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import danupon.elementalwings.Element;
import danupon.elementalwings.ElementalWings;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** One element's wings, read from wing_geometry/&lt;element&gt;.json in the mod jar. Shared by all wearers, so pose it before every use. */
final class WingModel {
	private static final Map<Element, WingModel> MODELS = new EnumMap<>(Element.class);
	private static final String[] JOINTS = {"", "_arm", "_fore", "_hand"};
	private static final float TIP_X = 19 / 16.0F;
	private static final float TIP_Y = -9 / 16.0F;

	/** The wearer's body bone: copy its pose here. */
	final ModelPart body;
	private final ModelPart wings;
	/** [right, left][wing, arm, fore, hand] */
	private final ModelPart[][] joints = new ModelPart[2][];
	final RenderType base;
	final RenderType glow;

	private WingModel(Element element) {
		String path = "/assets/elementalwings/wing_geometry/" + element.id + ".json";
		try (InputStream stream = WingModel.class.getResourceAsStream(path)) {
			if (stream == null) {
				throw new IllegalStateException("Missing wing geometry " + path);
			}
			this.body = build(JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject()).getChild("body");
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		this.wings = this.body.getChild("wings");
		for (int side = 0; side < 2; side++) {
			String name = side == 0 ? "wing_right" : "wing_left";
			this.joints[side] = new ModelPart[JOINTS.length];
			ModelPart part = this.wings;
			for (int i = 0; i < JOINTS.length; i++) {
				part = part.getChild(name + JOINTS[i]);
				this.joints[side][i] = part;
			}
		}
		this.base = RenderType.armorCutoutNoCull(texture(element.id + "_wings"));
		this.glow = RenderType.armorCutoutNoCull(texture(element.id + "_wings_glow"));
	}

	static WingModel get(Element element) {
		return MODELS.computeIfAbsent(element, WingModel::new);
	}

	private static ResourceLocation texture(String name) {
		return ElementalWings.id("textures/entity/wings/" + name + ".png");
	}

	/** Angles in degrees: sweep, raise, elbow, wrist, on top of the drawn pose. */
	void pose(float[] angles) {
		for (int side = 0; side < 2; side++) {
			float sign = side == 0 ? 1 : -1;
			ModelPart[] parts = this.joints[side];
			parts[0].yRot = parts[0].getInitialPose().yRot - sign * angles[0] * Mth.DEG_TO_RAD;
			for (int i = 1; i < parts.length; i++) {
				parts[i].zRot = parts[i].getInitialPose().zRot + sign * angles[i] * Mth.DEG_TO_RAD;
			}
		}
	}

	/** Moves a wing tip from model space into the space of the pose stack. */
	void tip(PoseStack poseStack, int side, Vector3f result) {
		poseStack.pushPose();
		this.body.translateAndRotate(poseStack);
		this.wings.translateAndRotate(poseStack);
		for (ModelPart part : this.joints[side]) {
			part.translateAndRotate(poseStack);
		}
		poseStack.last().pose().transformPosition(side == 0 ? -TIP_X : TIP_X, TIP_Y, 0, result);
		poseStack.popPose();
	}

	private static ModelPart build(JsonObject json) {
		MeshDefinition mesh = new MeshDefinition();
		Map<String, PartDefinition> parts = new HashMap<>();
		for (JsonElement element : json.getAsJsonArray("parts")) {
			JsonObject part = element.getAsJsonObject();
			CubeListBuilder cubes = CubeListBuilder.create();
			for (JsonElement cubeElement : part.getAsJsonArray("cubes")) {
				JsonObject cube = cubeElement.getAsJsonObject();
				JsonArray uv = cube.getAsJsonArray("uv");
				float[] offset = vector(cube, "offset");
				float[] size = vector(cube, "size");
				cubes.mirror(cube.has("mirror") && cube.get("mirror").getAsBoolean())
						.texOffs(uv.get(0).getAsInt(), uv.get(1).getAsInt())
						.addBox(offset[0], offset[1], offset[2], size[0], size[1], size[2], new CubeDeformation(cube.get("dilation").getAsFloat()));
			}
			float[] pivot = vector(part, "pivot");
			float[] rotation = vector(part, "rotation");
			JsonElement parentName = part.get("parent");
			PartDefinition parent = parentName.isJsonNull() ? mesh.getRoot() : parts.get(parentName.getAsString());
			if (parent == null) {
				throw new IllegalStateException("Part before its parent: " + part.get("name"));
			}
			String name = part.get("name").getAsString();
			parts.put(name, parent.addOrReplaceChild(name, cubes,
					PartPose.offsetAndRotation(pivot[0], pivot[1], pivot[2], rotation[0], rotation[1], rotation[2])));
		}
		return LayerDefinition.create(mesh, json.get("texture_width").getAsInt(), json.get("texture_height").getAsInt()).bakeRoot();
	}

	private static float[] vector(JsonObject json, String key) {
		JsonArray array = json.getAsJsonArray(key);
		return new float[] {array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat()};
	}
}

package danupon.eclipsearmor.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import danupon.eclipsearmor.Element;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Reads armor_geometry/&lt;element&gt;.json from the mod jar into a model. */
final class ArmorGeometry {
	private ArmorGeometry() {
	}

	static ModelPart load(Element element) {
		String path = "/assets/eclipsearmor/armor_geometry/" + element.id + ".json";
		try (InputStream stream = ArmorGeometry.class.getResourceAsStream(path)) {
			if (stream == null) {
				throw new IllegalStateException("Missing armor geometry " + path);
			}
			return build(JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject());
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static ModelPart build(JsonObject json) {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		Map<String, PartDefinition> parts = new HashMap<>();
		for (JsonElement element : json.getAsJsonArray("parts")) {
			JsonObject part = element.getAsJsonObject();
			CubeListBuilder cubes = CubeListBuilder.create();
			for (JsonElement cubeElement : part.getAsJsonArray("cubes")) {
				JsonObject cube = cubeElement.getAsJsonObject();
				JsonArray uv = cube.getAsJsonArray("uv");
				float[] offset = vector(cube, "offset");
				float[] size = vector(cube, "size");
				cubes.texOffs(uv.get(0).getAsInt(), uv.get(1).getAsInt()).addBox(offset[0], offset[1], offset[2],
						size[0], size[1], size[2], new CubeDeformation(cube.get("dilation").getAsFloat()));
			}
			float[] pivot = vector(part, "pivot");
			float[] rotation = vector(part, "rotation");
			JsonElement parentName = part.get("parent");
			PartDefinition parent = parentName.isJsonNull() ? root : parts.get(parentName.getAsString());
			if (parent == null) {
				throw new IllegalStateException("Part before its parent: " + part.get("name"));
			}
			String name = part.get("name").getAsString();
			parts.put(name, parent.addOrReplaceChild(name, cubes,
					PartPose.offsetAndRotation(pivot[0], pivot[1], pivot[2], rotation[0], rotation[1], rotation[2])));
		}
		root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO); // Vanilla biped models insist on it.
		return LayerDefinition.create(mesh, json.get("texture_width").getAsInt(), json.get("texture_height").getAsInt()).bakeRoot();
	}

	private static float[] vector(JsonObject json, String key) {
		JsonArray array = json.getAsJsonArray(key);
		return new float[] {array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat()};
	}
}

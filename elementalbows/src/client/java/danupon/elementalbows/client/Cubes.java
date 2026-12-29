package danupon.elementalbows.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/** Small full-bright cubes. A vanilla entity layer, so Sodium and Iris treat them like any mob. */
final class Cubes {
	/** Opaque and with depth, so cubes hide each other correctly without sorting. */
	static final RenderType LAYER = RenderType.entityCutoutNoCull(ResourceLocation.withDefaultNamespace("textures/misc/white.png"));

	/** Six faces of four corners, each corner as the signs of x, y and z. */
	private static final float[] CORNERS = {
			1, -1, -1, 1, 1, -1, 1, 1, 1, 1, -1, 1,
			-1, -1, 1, -1, 1, 1, -1, 1, -1, -1, -1, -1,
			-1, 1, -1, -1, 1, 1, 1, 1, 1, 1, 1, -1,
			-1, -1, 1, -1, -1, -1, 1, -1, -1, 1, -1, 1,
			1, -1, 1, 1, 1, 1, -1, 1, 1, -1, -1, 1,
			-1, -1, -1, -1, 1, -1, 1, 1, -1, 1, -1, -1
	};

	private Cubes() {
	}

	/** The normal is always "up", which the shader leaves unshaded: the cubes glow. */
	static void add(Matrix4f pose, VertexConsumer buffer, float x, float y, float z, float size, int color, float turnZ) {
		float half = size / 2.0F;
		float cos = turnZ == 0.0F ? half : (float) Math.cos(turnZ) * half;
		float sin = turnZ == 0.0F ? 0.0F : (float) Math.sin(turnZ) * half;
		int argb = 0xFF000000 | color;
		for (int i = 0; i < CORNERS.length; i += 3) {
			float px = x + CORNERS[i] * cos - CORNERS[i + 1] * sin;
			float py = y + CORNERS[i] * sin + CORNERS[i + 1] * cos;
			float pz = z + CORNERS[i + 2] * half;
			buffer.addVertex(
					pose.m00() * px + pose.m10() * py + pose.m20() * pz + pose.m30(),
					pose.m01() * px + pose.m11() * py + pose.m21() * pz + pose.m31(),
					pose.m02() * px + pose.m12() * py + pose.m22() * pz + pose.m32(),
					argb, 0.5F, 0.5F, OverlayTexture.NO_OVERLAY, LightTexture.FULL_BRIGHT, 0.0F, 1.0F, 0.0F);
		}
	}
}

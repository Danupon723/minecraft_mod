package danupon.elementalwings.client;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** Draws all trails after water and particles. Vanilla render types only, so Sodium and Iris know what to do with them. */
final class TrailRenderer {
	/** Translucent, full bright, seen from both sides, no depth write. */
	private static final RenderType SOFT = RenderType.entityTranslucentEmissive(ResourceLocation.withDefaultNamespace("textures/misc/white.png"), false);
	/** Additive, no depth write, triangles. */
	private static final RenderType ADDITIVE = RenderType.dragonRays();
	private static final List<Trail> VISIBLE = new ArrayList<>();

	private TrailRenderer() {
	}

	static void render(WorldRenderContext context) {
		if (!TrailSettings.trails()) {
			return;
		}
		Vec3 camera = context.camera().getPosition();
		VISIBLE.clear();
		for (Wearer wearer : Wearers.all(context.world())) {
			if ((wearer.local || TrailSettings.otherTrails()) && wearer.trail.prepare(camera)) {
				VISIBLE.add(wearer.trail);
			}
		}
		if (VISIBLE.isEmpty()) {
			return;
		}
		MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
		for (Trail trail : VISIBLE) {
			trail.drawBits(camera, buffers.getBuffer(SOFT));
		}
		buffers.endBatch(SOFT);
		drawLayer(buffers, 2, SOFT);
		drawLayer(buffers, 1, ADDITIVE);
		drawLayer(buffers, 0, SOFT);
		VISIBLE.clear();
	}

	private static void drawLayer(MultiBufferSource.BufferSource buffers, int layer, RenderType type) {
		for (Trail trail : VISIBLE) {
			trail.drawLayer(layer, buffers.getBuffer(type));
		}
		buffers.endBatch(type);
	}
}

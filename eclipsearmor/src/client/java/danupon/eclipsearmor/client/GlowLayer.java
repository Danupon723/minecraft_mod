package danupon.eclipsearmor.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/** Draws glowing pixels in their exact texture color: no world light and no side shading. */
final class GlowLayer extends RenderStateShard {
	private GlowLayer() {
		super("", () -> { }, () -> { });
	}

	static RenderType create(ResourceLocation texture) {
		return RenderType.create("eclipsearmor_glow", DefaultVertexFormat.NEW_ENTITY, VertexFormat.Mode.QUADS, 1536, false, true,
				RenderType.CompositeState.builder()
						.setShaderState(RENDERTYPE_EYES_SHADER)
						.setTextureState(new TextureStateShard(texture, false, false))
						.setTransparencyState(TRANSLUCENT_TRANSPARENCY)
						.setCullState(NO_CULL)
						.setWriteMaskState(COLOR_WRITE)
						.setLayeringState(VIEW_OFFSET_Z_LAYERING)
						.createCompositeState(false));
	}
}

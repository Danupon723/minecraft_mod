package danupon.elementalbows.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import danupon.elementalbows.Element;
import danupon.elementalbows.ElementalBows;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

/** Models that belong to no item: arrows, the meteor and the phoenix. */
final class BowModels {
	private static final ResourceLocation[] ARROWS = new ResourceLocation[Element.values().length];
	static final ResourceLocation METEOR = ElementalBows.id("item/earth_meteor");
	static final ResourceLocation PHOENIX_BODY = ElementalBows.id("item/fire_phoenix_body");
	static final ResourceLocation PHOENIX_WING = ElementalBows.id("item/fire_phoenix_wing");

	private static final Direction[] FACES = {Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, null};
	private static final RandomSource RANDOM = RandomSource.create();

	static {
		for (Element element : Element.values()) {
			ARROWS[element.ordinal()] = ElementalBows.id("item/" + element.key + "_arrow");
		}
	}

	private BowModels() {
	}

	static ResourceLocation arrow(Element element) {
		return ARROWS[element.ordinal()];
	}

	static List<ResourceLocation> all() {
		List<ResourceLocation> all = new ArrayList<>(List.of(ARROWS));
		all.addAll(List.of(METEOR, PHOENIX_BODY, PHOENIX_WING));
		return all;
	}

	static void init() {
		ModelLoadingPlugin.register(context -> context.addModels(all()));
	}

	/** Draws the model with its picture centre, point (8,8,8), at the origin. */
	static void render(ResourceLocation id, PoseStack poseStack, MultiBufferSource buffers, int light) {
		BakedModel model = Minecraft.getInstance().getModelManager().getModel(id);
		if (model == null) {
			return;
		}
		VertexConsumer buffer = buffers.getBuffer(Sheets.cutoutBlockSheet());
		poseStack.pushPose();
		poseStack.translate(-0.5F, -0.5F, -0.5F);
		PoseStack.Pose pose = poseStack.last();
		for (Direction face : FACES) {
			RANDOM.setSeed(42L);
			List<BakedQuad> quads = model.getQuads(null, face, RANDOM);
			for (int i = 0; i < quads.size(); i++) {
				buffer.putBulkData(pose, quads.get(i), 1.0F, 1.0F, 1.0F, 1.0F, light, OverlayTexture.NO_OVERLAY);
			}
		}
		poseStack.popPose();
	}
}

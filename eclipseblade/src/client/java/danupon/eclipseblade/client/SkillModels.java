package danupon.eclipseblade.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import danupon.eclipseblade.EclipseBlade;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

/** JSON models that belong to no item: spear, dragon and bubble. */
final class SkillModels {
	static final ResourceLocation STONE_SPIKE = EclipseBlade.id("item/stone_spike");
	static final ResourceLocation FIRE_DRAGON = EclipseBlade.id("item/fire_dragon");
	static final ResourceLocation WATER_PRISON = EclipseBlade.id("item/water_prison");

	private static final Direction[] FACES = {Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, null};

	private SkillModels() {
	}

	static void init() {
		ModelLoadingPlugin.register(context -> context.addModels(STONE_SPIKE, FIRE_DRAGON, WATER_PRISON));
	}

	static void render(ResourceLocation id, PoseStack poseStack, VertexConsumer buffer, float alpha, int light) {
		BakedModel model = Minecraft.getInstance().getModelManager().getModel(id);
		RandomSource random = RandomSource.create();
		for (Direction face : FACES) {
			random.setSeed(42L);
			for (BakedQuad quad : model.getQuads(null, face, random)) {
				buffer.putBulkData(poseStack.last(), quad, 1.0F, 1.0F, 1.0F, alpha, light, OverlayTexture.NO_OVERLAY);
			}
		}
	}
}

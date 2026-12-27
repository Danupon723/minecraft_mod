package danupon.eclipseblade.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import danupon.eclipseblade.StoneSpikeEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

class StoneSpikeRenderer extends EntityRenderer<StoneSpikeEntity> {
	private static final float MODEL_HEIGHT = 2.0F;

	StoneSpikeRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public void render(StoneSpikeEntity spike, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light) {
		poseStack.pushPose();
		poseStack.translate(0.0F, (spike.height(partialTick) - 1.0F) * MODEL_HEIGHT, 0.0F);
		poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
		poseStack.translate(-0.5F, 0.0F, -0.5F);
		SkillModels.render(SkillModels.STONE_SPIKE, poseStack, buffer.getBuffer(Sheets.cutoutBlockSheet()), 1.0F, light);
		poseStack.popPose();
		super.render(spike, yaw, partialTick, poseStack, buffer, light);
	}

	@Override
	public ResourceLocation getTextureLocation(StoneSpikeEntity spike) {
		return InventoryMenu.BLOCK_ATLAS;
	}
}

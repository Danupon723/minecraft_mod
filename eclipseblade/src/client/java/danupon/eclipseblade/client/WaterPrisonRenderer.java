package danupon.eclipseblade.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import danupon.eclipseblade.WaterPrisonEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;

class WaterPrisonRenderer extends EntityRenderer<WaterPrisonEntity> {
	/** Width of the model in blocks. */
	private static final float MODEL_SIZE = 2.25F;

	WaterPrisonRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public void render(WaterPrisonEntity prison, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light) {
		LivingEntity target = prison.target();
		if (target == null) {
			return;
		}
		float time = prison.tickCount + partialTick;
		float size = Math.max(target.getBbWidth() * 1.6F, target.getBbHeight() * 1.3F) / MODEL_SIZE;
		// Pops open with a small overshoot, then breathes.
		float grow = Math.min(time / 5.0F, 1.0F);
		size *= grow * (1.0F + 0.15F * Mth.sin(grow * Mth.PI) + 0.02F * Mth.sin(time * 0.3F));
		Vec3 offset = target.getPosition(partialTick).subtract(prison.getPosition(partialTick));
		poseStack.pushPose();
		poseStack.translate(offset.x, offset.y + target.getBbHeight() / 2.0, offset.z);
		poseStack.mulPose(Axis.YP.rotationDegrees(time * 2.0F));
		poseStack.scale(size, size, size);
		poseStack.translate(-0.5F, -0.5F, -0.5F);
		SkillModels.render(SkillModels.WATER_PRISON, poseStack, buffer.getBuffer(Sheets.translucentCullBlockSheet()), 1.0F, light);
		poseStack.popPose();
		super.render(prison, yaw, partialTick, poseStack, buffer, light);
	}

	@Override
	public ResourceLocation getTextureLocation(WaterPrisonEntity prison) {
		return InventoryMenu.BLOCK_ATLAS;
	}
}

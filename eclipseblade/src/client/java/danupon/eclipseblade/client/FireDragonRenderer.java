package danupon.eclipseblade.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import danupon.eclipseblade.FireDragonEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;

class FireDragonRenderer extends EntityRenderer<FireDragonEntity> {
	private static final float SCALE = 1.5F;

	FireDragonRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public void render(FireDragonEntity dragon, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light) {
		Vec3 motion = dragon.getDeltaMovement();
		float time = dragon.tickCount + partialTick;
		float heading = (float) Math.toDegrees(Math.atan2(motion.x, motion.z));
		float climb = (float) Math.toDegrees(Math.atan2(motion.y, motion.horizontalDistance()));
		poseStack.pushPose();
		poseStack.translate(0.0F, dragon.getBbHeight() / 2.0F, 0.0F);
		// The model's head faces +x.
		poseStack.mulPose(Axis.YP.rotationDegrees(heading - 90.0F + 5.0F * Mth.sin(time * 0.9F)));
		poseStack.mulPose(Axis.ZP.rotationDegrees(climb + 5.0F * Mth.cos(time * 0.9F)));
		poseStack.scale(SCALE, SCALE, SCALE);
		poseStack.translate(-0.5F, -0.5F, -0.5F);
		SkillModels.render(SkillModels.FIRE_DRAGON, poseStack, buffer.getBuffer(Sheets.cutoutBlockSheet()), 1.0F, LightTexture.FULL_BRIGHT);
		poseStack.popPose();
		super.render(dragon, yaw, partialTick, poseStack, buffer, light);
	}

	@Override
	public ResourceLocation getTextureLocation(FireDragonEntity dragon) {
		return InventoryMenu.BLOCK_ATLAS;
	}
}

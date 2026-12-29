package danupon.elementalbows.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import danupon.elementalbows.Element;
import danupon.elementalbows.ElementalArrow;
import danupon.elementalbows.GaleArrow;
import danupon.elementalbows.Phoenix;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;

/** Everything that flies: all these models point along +x. */
final class ArrowRenderers {
	static final float ARROW_SCALE = 0.6F;
	/** From the picture centre to the arrow head, in blocks at full scale. */
	private static final float NOSE = 17.0F / 16.0F;
	/** How far the head is ahead of the entity, as with the vanilla arrow: this much sticks in a wall. */
	private static final float HEAD_AHEAD = 0.25F;
	private static final float SPIN = 20.0F;
	private static final float PHOENIX_SCALE = 1.6F;

	private ArrowRenderers() {
	}

	/** Turns +x to a direction given as the yaw and pitch that projectiles use. */
	static void aim(PoseStack poseStack, float yaw, float pitch) {
		poseStack.mulPose(Axis.YP.rotationDegrees(yaw - 90.0F));
		poseStack.mulPose(Axis.ZP.rotationDegrees(pitch));
	}

	static void aim(PoseStack poseStack, Vec3 motion) {
		aim(poseStack, (float) Math.toDegrees(Mth.atan2(motion.x, motion.z)), (float) Math.toDegrees(Mth.atan2(motion.y, motion.horizontalDistance())));
	}

	private static void arrow(Element element, PoseStack poseStack, MultiBufferSource buffers, float spin, int light) {
		poseStack.translate(HEAD_AHEAD - NOSE * ARROW_SCALE, 0.0F, 0.0F);
		poseStack.mulPose(Axis.XP.rotationDegrees(spin));
		poseStack.scale(ARROW_SCALE, ARROW_SCALE, ARROW_SCALE);
		BowModels.render(BowModels.arrow(element), poseStack, buffers, light);
	}

	static final class Arrow extends EntityRenderer<ElementalArrow> {
		Arrow(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		public void render(ElementalArrow arrow, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
			poseStack.pushPose();
			aim(poseStack, Mth.rotLerp(partialTick, arrow.yRotO, arrow.getYRot()), Mth.lerp(partialTick, arrow.xRotO, arrow.getXRot()));
			float shake = arrow.shakeTime - partialTick;
			if (shake > 0.0F) {
				poseStack.mulPose(Axis.ZP.rotationDegrees(-Mth.sin(shake * 3.0F) * shake));
			}
			boolean stuck = arrow.isStuck();
			arrow(arrow.element(), poseStack, buffers, stuck ? 0.0F : (arrow.tickCount + partialTick) * SPIN, stuck ? light : LightTexture.FULL_BRIGHT);
			poseStack.popPose();
			super.render(arrow, yaw, partialTick, poseStack, buffers, light);
		}

		@Override
		public ResourceLocation getTextureLocation(ElementalArrow arrow) {
			return InventoryMenu.BLOCK_ATLAS;
		}
	}

	static final class Gale extends EntityRenderer<GaleArrow> {
		Gale(EntityRendererProvider.Context context) {
			super(context);
		}

		@Override
		public void render(GaleArrow arrow, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
			poseStack.pushPose();
			poseStack.translate(0.0F, arrow.getBbHeight() / 2.0F, 0.0F);
			aim(poseStack, arrow.getDeltaMovement());
			arrow(Element.WIND, poseStack, buffers, (arrow.tickCount + partialTick) * SPIN * 1.5F, LightTexture.FULL_BRIGHT);
			poseStack.popPose();
			super.render(arrow, yaw, partialTick, poseStack, buffers, light);
		}

		@Override
		public ResourceLocation getTextureLocation(GaleArrow arrow) {
			return InventoryMenu.BLOCK_ATLAS;
		}
	}

	static final class PhoenixBird extends EntityRenderer<Phoenix> {
		PhoenixBird(EntityRendererProvider.Context context) {
			super(context);
		}

		/** Wing angle in degrees, upwards positive. */
		static float flap(float time) {
			return 8.0F + 32.0F * Mth.sin(time * 0.9F);
		}

		@Override
		public void render(Phoenix phoenix, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
			float time = phoenix.tickCount + partialTick;
			float flap = flap(time);
			poseStack.pushPose();
			poseStack.translate(0.0F, phoenix.getBbHeight() / 2.0F, 0.0F);
			aim(poseStack, phoenix.getDeltaMovement());
			poseStack.scale(PHOENIX_SCALE, PHOENIX_SCALE, PHOENIX_SCALE);
			BowModels.render(BowModels.PHOENIX_BODY, poseStack, buffers, LightTexture.FULL_BRIGHT);
			wing(poseStack, buffers, -flap);
			wing(poseStack, buffers, 180.0F + flap);
			poseStack.popPose();
			super.render(phoenix, yaw, partialTick, poseStack, buffers, light);
		}

		private static void wing(PoseStack poseStack, MultiBufferSource buffers, float angle) {
			poseStack.pushPose();
			poseStack.mulPose(Axis.XP.rotationDegrees(angle));
			BowModels.render(BowModels.PHOENIX_WING, poseStack, buffers, LightTexture.FULL_BRIGHT);
			poseStack.popPose();
		}

		@Override
		public ResourceLocation getTextureLocation(Phoenix phoenix) {
			return InventoryMenu.BLOCK_ATLAS;
		}
	}
}

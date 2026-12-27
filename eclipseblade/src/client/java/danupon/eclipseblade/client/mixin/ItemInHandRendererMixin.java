package danupon.eclipseblade.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import danupon.eclipseblade.ComboSwordItem;
import danupon.eclipseblade.client.ClientSwings;
import danupon.eclipseblade.client.SwingPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
	@Unique
	private static SwingPose eclipseblade$pose(AbstractClientPlayer player, InteractionHand hand, ItemStack stack, float partialTick) {
		return hand == InteractionHand.MAIN_HAND && stack.getItem() instanceof ComboSwordItem ? ClientSwings.firstPersonPose(player, partialTick) : null;
	}

	/** Our swing replaces the vanilla one. */
	@ModifyVariable(method = "renderArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 2)
	private float eclipseblade$noVanillaSwing(float swing, AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand, float swingArg, ItemStack stack) {
		return eclipseblade$pose(player, hand, stack, partialTick) != null ? 0.0F : swing;
	}

	/** Keep the recharging blade from sinking off screen while it is being swung. */
	@ModifyVariable(method = "renderArmWithItem", at = @At("HEAD"), argsOnly = true, ordinal = 3)
	private float eclipseblade$noDip(float equip, AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand, float swing, ItemStack stack) {
		SwingPose pose = eclipseblade$pose(player, hand, stack, partialTick);
		return pose != null ? equip * (1.0F - pose.weight()) : equip;
	}

	@Inject(
			method = "renderArmWithItem",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V")
	)
	private void eclipseblade$swingBlade(AbstractClientPlayer player, float partialTick, float pitch, InteractionHand hand, float swing, ItemStack stack, float equip, PoseStack poseStack, MultiBufferSource buffer, int light, CallbackInfo ci) {
		SwingPose pose = eclipseblade$pose(player, hand, stack, partialTick);
		if (pose == null) {
			return;
		}
		float weight = pose.weight();
		float mirror = player.getMainArm() == HumanoidArm.LEFT ? -1.0F : 1.0F;
		poseStack.translate(pose.handX() * weight * mirror, pose.handY() * weight, pose.handZ() * weight);
		poseStack.mulPose(Axis.ZP.rotationDegrees(pose.handRoll() * weight * mirror));
		poseStack.mulPose(Axis.YP.rotationDegrees(pose.handYaw() * weight * mirror));
		poseStack.mulPose(Axis.XP.rotationDegrees(pose.handPitch() * weight));
	}
}

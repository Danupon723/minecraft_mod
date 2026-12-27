package danupon.elementalwings.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import danupon.elementalwings.WingSlot;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ElytraLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** One pair of wings is enough: ours replace a vanilla elytra worn on the chest. */
@Mixin(ElytraLayer.class)
abstract class ElytraLayerMixin {
	@Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
			at = @At("HEAD"), cancellable = true)
	private void elementalwings$hideElytra(PoseStack poseStack, MultiBufferSource buffers, int light, LivingEntity entity,
			float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch, CallbackInfo info) {
		if (WingSlot.isWearing(entity)) {
			info.cancel();
		}
	}
}

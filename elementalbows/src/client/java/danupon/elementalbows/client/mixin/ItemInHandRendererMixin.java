package danupon.elementalbows.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import danupon.elementalbows.Element;
import danupon.elementalbows.ElementalBowItem;
import danupon.elementalbows.client.HeldEffect;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Optional injections: if another mod rewrote a method, a detail is missing but the game starts. */
@Mixin(ItemInHandRenderer.class)
public abstract class ItemInHandRendererMixin {
	/** Hides the other hand while drawing. */
	@WrapOperation(method = "evaluateWhichHandsToRender", require = 0, expect = 4,
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z"))
	private static boolean elementalbows$isBowInHand(ItemStack stack, Item item, Operation<Boolean> original) {
		return original.call(stack, item) || item == Items.BOW && stack.getItem() instanceof ElementalBowItem;
	}

	@WrapOperation(method = "selectionUsingItemWhileHoldingBowLike", require = 0, expect = 2,
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z"))
	private static boolean elementalbows$isBowInUse(ItemStack stack, Item item, Operation<Boolean> original) {
		return original.call(stack, item) || item == Items.BOW && stack.getItem() instanceof ElementalBowItem;
	}

	/** The arm draws back over this bow's own draw time. */
	@ModifyExpressionValue(method = "renderArmWithItem", require = 0, expect = 1, at = @At(value = "CONSTANT", args = "floatValue=20.0"))
	private float elementalbows$ownDrawTime(float ticks, @Local(argsOnly = true) ItemStack stack) {
		Element element = ElementalBowItem.elementOf(stack);
		return element == null ? ticks : element.drawTicks;
	}

	@Inject(method = "renderItem", require = 0, expect = 1, at = @At(value = "INVOKE", shift = At.Shift.AFTER,
			target = "Lnet/minecraft/client/renderer/entity/ItemRenderer;renderStatic(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/level/Level;III)V"))
	private void elementalbows$drawEffect(LivingEntity entity, ItemStack stack, ItemDisplayContext context, boolean left, PoseStack poseStack,
			MultiBufferSource buffers, int light, CallbackInfo info) {
		HeldEffect.render(entity, stack, context, left, poseStack, buffers);
	}
}

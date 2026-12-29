package danupon.elementalbows.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import danupon.elementalbows.Element;
import danupon.elementalbows.ElementalBowItem;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The view zooms in while drawing, as with the vanilla bow. Optional: if another mod rewrote the method, only the zoom is missing. */
@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {
	@WrapOperation(method = "getFieldOfViewModifier", require = 0, expect = 1,
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z"))
	private boolean elementalbows$zoomToo(ItemStack stack, Item item, Operation<Boolean> original) {
		return original.call(stack, item) || item == Items.BOW && stack.getItem() instanceof ElementalBowItem;
	}

	@ModifyExpressionValue(method = "getFieldOfViewModifier", require = 0, expect = 1, at = @At(value = "CONSTANT", args = "floatValue=20.0"))
	private float elementalbows$ownDrawTime(float ticks) {
		Element element = ElementalBowItem.elementOf(((LivingEntity) (Object) this).getUseItem());
		return element == null ? ticks : element.drawTicks;
	}
}

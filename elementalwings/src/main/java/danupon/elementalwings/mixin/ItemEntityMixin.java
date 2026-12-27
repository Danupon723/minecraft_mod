package danupon.elementalwings.mixin;

import danupon.elementalwings.WingItem;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** In creative, touching an item with a full inventory deletes it. Wings just stay on the ground. */
@Mixin(ItemEntity.class)
abstract class ItemEntityMixin {
	@Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
	private void elementalwings$keepWings(Player player, CallbackInfo info) {
		if (((ItemEntity) (Object) this).getItem().getItem() instanceof WingItem && player.hasInfiniteMaterials() && player.getInventory().getFreeSlot() < 0) {
			info.cancel();
		}
	}
}

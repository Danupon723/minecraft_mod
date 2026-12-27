package danupon.elementalwings.mixin;

import danupon.elementalwings.WingSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
abstract class PlayerMixin {
	@Inject(method = "dropEquipment", at = @At("TAIL"))
	private void elementalwings$dropWings(CallbackInfo info) {
		Player self = (Player) (Object) this;
		if (!self.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
			WingSlot.dropOnDeath(self);
		}
	}
}

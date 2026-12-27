package danupon.eclipseblade.mixin;

import danupon.eclipseblade.Imprisoned;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	/** Stops mob AI on the server and the held player's input on their client. */
	@Inject(method = "isImmobile", at = @At("HEAD"), cancellable = true)
	private void eclipseblade$heldInPrison(CallbackInfoReturnable<Boolean> cir) {
		if (Imprisoned.isHeld((LivingEntity) (Object) this)) {
			cir.setReturnValue(true);
		}
	}
}

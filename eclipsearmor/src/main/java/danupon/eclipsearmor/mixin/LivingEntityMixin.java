package danupon.eclipsearmor.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import danupon.eclipsearmor.Skills;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	/** The first melee hit out of the eclipse shadow deals more and ends it. A hit that does nothing keeps the shadow. */
	@WrapMethod(method = "hurt")
	private boolean eclipsearmor$shadowStrike(DamageSource source, float amount, Operation<Boolean> original) {
		ServerPlayer striker = Skills.shadowStriker(source);
		if (striker == null) {
			return original.call(source, amount);
		}
		boolean hurt = original.call(source, amount * Skills.SHADOW_STRIKE_MULTIPLIER);
		if (hurt) {
			Skills.endShadow(striker);
		}
		return hurt;
	}

	@Inject(method = "canBeSeenAsEnemy", at = @At("HEAD"), cancellable = true)
	private void eclipsearmor$hideFromMobs(CallbackInfoReturnable<Boolean> cir) {
		if ((Object) this instanceof ServerPlayer player && Skills.isInShadow(player)) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "updateInvisibilityStatus", at = @At("TAIL"))
	private void eclipsearmor$stayInvisible(CallbackInfo ci) {
		if ((Object) this instanceof ServerPlayer player && Skills.isInShadow(player)) {
			player.setInvisible(true);
		}
	}
}

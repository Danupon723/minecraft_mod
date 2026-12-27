package danupon.eclipseblade.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import danupon.eclipseblade.ComboManager;
import danupon.eclipseblade.ComboSwordItem;
import danupon.eclipseblade.Imprisoned;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class PlayerMixin {
	@Unique
	private float eclipseblade$damageMultiplier = 1.0F;

	/** Runs before vanilla resets the attack charge, so the combo sees the real charge. */
	@Inject(method = "attack", at = @At("HEAD"), cancellable = true)
	private void eclipseblade$advanceCombo(Entity target, CallbackInfo ci) {
		if (Imprisoned.isHeld((Player) (Object) this)) {
			ci.cancel();
			return;
		}
		this.eclipseblade$damageMultiplier = (Object) this instanceof ServerPlayer player ? ComboManager.swing(player) : 1.0F;
	}

	/** Only the direct hit is scaled; the vanilla sweep uses a separate LivingEntity.hurt call. */
	@ModifyArg(
			method = "attack",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),
			index = 1
	)
	private float eclipseblade$scaleDamage(float amount) {
		return amount * this.eclipseblade$damageMultiplier;
	}

	/** Our swords have their own swing and hit sounds; vanilla's would play on top of them. */
	@WrapOperation(
			method = "attack",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V")
	)
	private void eclipseblade$noVanillaHitSound(Level level, Player except, double x, double y, double z, SoundEvent sound, SoundSource source, float volume, float pitch, Operation<Void> original) {
		if (sound == SoundEvents.PLAYER_ATTACK_NODAMAGE || !(((Player) (Object) this).getMainHandItem().getItem() instanceof ComboSwordItem)) {
			original.call(level, except, x, y, z, sound, source, volume, pitch);
		}
	}
}

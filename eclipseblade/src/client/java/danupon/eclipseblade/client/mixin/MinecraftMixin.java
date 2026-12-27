package danupon.eclipseblade.client.mixin;

import danupon.eclipseblade.client.EclipseBladeClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
	@Shadow
	public LocalPlayer player;

	/** This call is only reached when the click hit neither an entity nor a block. */
	@Inject(method = "startAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;resetAttackStrengthTicker()V"))
	private void eclipseblade$swingAtAir(CallbackInfoReturnable<Boolean> cir) {
		EclipseBladeClient.onSwingAtAir(this.player);
	}
}

package danupon.eclipsearmor.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import danupon.eclipsearmor.client.SoundSettings;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Applies the armor sound sliders on top of the vanilla ones, by sound id. */
@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {
	@ModifyExpressionValue(method = "play", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/SoundEngine;calculateVolume(FLnet/minecraft/sounds/SoundSource;)F"))
	private float eclipsearmor$scaleNewSound(float volume, @Local(argsOnly = true) SoundInstance sound) {
		return volume * SoundSettings.factor(sound.getLocation());
	}

	@ModifyReturnValue(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F", at = @At("RETURN"))
	private float eclipsearmor$scalePlayingSound(float volume, SoundInstance sound) {
		return volume * SoundSettings.factor(sound.getLocation());
	}
}

package danupon.elementalbows.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import danupon.elementalbows.client.BowSettings;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Applies the bow volumes on top of the vanilla sliders, by sound id. The same places as the armor mod, which stack. */
@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {
	@ModifyExpressionValue(method = "play", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/SoundEngine;calculateVolume(FLnet/minecraft/sounds/SoundSource;)F"))
	private float elementalbows$scaleNewSound(float volume, @Local(argsOnly = true) SoundInstance sound) {
		return volume * BowSettings.factor(sound.getLocation());
	}

	@ModifyReturnValue(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F", at = @At("RETURN"))
	private float elementalbows$scalePlayingSound(float volume, SoundInstance sound) {
		return volume * BowSettings.factor(sound.getLocation());
	}
}

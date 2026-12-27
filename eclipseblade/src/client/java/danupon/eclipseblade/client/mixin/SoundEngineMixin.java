package danupon.eclipseblade.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import danupon.eclipseblade.client.SwordSounds;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SoundEngine.class)
public abstract class SoundEngineMixin {
	/** The first covers new sounds, the second those already playing when a vanilla slider moves. */
	@WrapOperation(
			method = {
					"play(Lnet/minecraft/client/resources/sounds/SoundInstance;)V",
					"calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F"
			},
			at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/sounds/SoundInstance;getVolume()F")
	)
	private float eclipseblade$scaleSwordSounds(SoundInstance sound, Operation<Float> original) {
		return original.call(sound) * SwordSounds.volume(sound.getLocation());
	}
}

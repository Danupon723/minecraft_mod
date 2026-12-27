package danupon.elementalwings.client.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import danupon.elementalwings.client.WingKey;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only listens: every other binding on the key works as before. */
@Mixin(KeyMapping.class)
abstract class KeyMappingMixin {
	@Inject(method = "click", at = @At("HEAD"))
	private static void elementalwings$click(InputConstants.Key key, CallbackInfo info) {
		WingKey.onClick(key);
	}

	@Inject(method = "set", at = @At("HEAD"))
	private static void elementalwings$release(InputConstants.Key key, boolean down, CallbackInfo info) {
		if (!down) {
			WingKey.onRelease(key);
		}
	}
}

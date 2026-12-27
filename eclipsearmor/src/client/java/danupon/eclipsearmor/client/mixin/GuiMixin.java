package danupon.eclipsearmor.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import danupon.eclipsearmor.Element;
import danupon.eclipsearmor.client.SetHud;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** One bar instead of up to seven rows of hearts, and the armor row right above it. */
@Mixin(Gui.class)
public abstract class GuiMixin {
	@WrapOperation(method = "renderPlayerHealth", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/Gui;renderHearts(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/entity/player/Player;IIIIFIIIZ)V"))
	private void eclipsearmor$healthBar(Gui gui, GuiGraphics graphics, Player player, int x, int y, int rowHeight, int regenerating, float maxHealth,
			int health, int displayHealth, int absorption, boolean blinking, Operation<Void> original) {
		Element set = Element.wornBy(player);
		if (set == null) {
			original.call(gui, graphics, player, x, y, rowHeight, regenerating, maxHealth, health, displayHealth, absorption, blinking);
		} else {
			SetHud.renderHealthBar(graphics, player, set, x, y);
		}
	}

	@WrapOperation(method = "renderPlayerHealth", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/gui/Gui;renderArmor(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/entity/player/Player;IIII)V"))
	private void eclipsearmor$armorRow(GuiGraphics graphics, Player player, int y, int heartRows, int rowHeight, int x, Operation<Void> original) {
		original.call(graphics, player, y, Element.wornBy(player) == null ? heartRows : 1, rowHeight, x);
	}
}

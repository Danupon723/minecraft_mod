package danupon.eclipsearmor.client;

import com.mojang.blaze3d.platform.InputConstants;
import danupon.eclipsearmor.Element;
import danupon.eclipsearmor.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

/** The compact health bar and the skill icon. Only drawn while a full set is worn. */
public final class SetHud {
	private static final int BAR_WIDTH = 81;
	private static final int BAR_HEIGHT = 9;
	private static final int ICON_SIZE = 18;

	private SetHud() {
	}

	/** Fills exactly the space of one vanilla heart row. */
	public static void renderHealthBar(GuiGraphics graphics, Player player, Element set, int x, int y) {
		float max = player.getMaxHealth();
		float health = Mth.clamp(player.getHealth(), 0, max);
		float absorption = player.getAbsorptionAmount();
		int inner = BAR_WIDTH - 2;
		int color = 0xFF000000 | (player.hasEffect(MobEffects.POISON) ? 0x8B8712 : player.hasEffect(MobEffects.WITHER) ? 0x3A3A3A : 0xC8202A);

		graphics.fill(x, y, x + BAR_WIDTH, y + BAR_HEIGHT, 0xFF000000 | darken(set.color, 0.45F));
		graphics.fill(x + 1, y + 1, x + 1 + inner, y + BAR_HEIGHT - 1, 0xFF1B1016);
		int filled = health <= 0 ? 0 : Math.max(1, Math.round(inner * health / max));
		graphics.fillGradient(x + 1, y + 1, x + 1 + filled, y + BAR_HEIGHT - 1, color, 0xFF000000 | darken(color, 0.6F));
		if (absorption > 0) {
			int golden = Math.min(inner, Math.max(2, Math.round(inner * absorption / max)));
			graphics.fill(x + 1, y + BAR_HEIGHT - 3, x + 1 + golden, y + BAR_HEIGHT - 1, 0xFFF2C230);
		}

		Font font = Minecraft.getInstance().font;
		String text = Mth.ceil(health) + " / " + Mth.ceil(max);
		String extra = absorption > 0 ? " +" + Mth.ceil(absorption) : "";
		int textX = x + (BAR_WIDTH - font.width(text + extra)) / 2 + 1;
		int end = graphics.drawString(font, text, textX, y + 1, 0xFFFFFFFF, true);
		if (!extra.isEmpty()) {
			graphics.drawString(font, extra, end - 1, y + 1, 0xFFFFD84A, true);
		}
	}

	/** Skill icon left of the health bar, above the off-hand slot. */
	static void renderSkill(GuiGraphics graphics) {
		Minecraft client = Minecraft.getInstance();
		if (client.options.hideGui || client.player == null || client.player.isSpectator() || client.getCameraEntity() != client.player) {
			return;
		}
		Element set = Element.wornBy(client.player);
		if (set == null) {
			return;
		}
		int x = graphics.guiWidth() / 2 - 91 - 4 - ICON_SIZE;
		int y = graphics.guiHeight() - 24 - ICON_SIZE;
		int cooldown = ClientState.cooldown();
		boolean ready = cooldown <= 0;
		graphics.fill(x, y, x + ICON_SIZE, y + ICON_SIZE, 0xFF000000 | (ready ? set.color : darken(set.color, 0.4F)));
		graphics.fill(x + 1, y + 1, x + ICON_SIZE - 1, y + ICON_SIZE - 1, 0xE0101018);
		graphics.renderItem(new ItemStack(ModItems.get(set, ArmorItem.Type.HELMET)), x + 1, y + 1);

		Font font = client.font;
		graphics.pose().pushPose();
		graphics.pose().translate(0, 0, 200); // Above the item.
		if (ready) {
			String label = font.plainSubstrByWidth(keyLabel(), ICON_SIZE);
			graphics.drawString(font, label, x + ICON_SIZE - font.width(label), y + ICON_SIZE - 8, 0xFFFFFFFF, true);
		} else {
			int inner = ICON_SIZE - 2;
			int covered = Mth.ceil((float) inner * cooldown / Math.max(1, ClientState.cooldownTotal()));
			graphics.fill(x + 1, y + ICON_SIZE - 1 - Math.min(inner, covered), x + ICON_SIZE - 1, y + ICON_SIZE - 1, 0xB0000000);
			String seconds = Integer.toString(Mth.positiveCeilDiv(cooldown, 20));
			graphics.drawString(font, seconds, x + (ICON_SIZE - font.width(seconds)) / 2 + 1, y + 5, 0xFFFFFFFF, true);
		}
		graphics.pose().popPose();
	}

	/** Letters are shown as printed on the key, not as the active keyboard layout types them (R on a Thai layout too). */
	private static String keyLabel() {
		InputConstants.Key key = InputConstants.getKey(EclipseArmorClient.SKILL_KEY.saveString());
		if (key.getType() == InputConstants.Type.KEYSYM && key.getValue() >= InputConstants.KEY_A && key.getValue() <= InputConstants.KEY_Z) {
			return Character.toString(key.getValue());
		}
		return EclipseArmorClient.SKILL_KEY.isUnbound() ? "" : EclipseArmorClient.SKILL_KEY.getTranslatedKeyMessage().getString();
	}

	private static int darken(int color, float factor) {
		int red = (int) ((color >> 16 & 255) * factor);
		int green = (int) ((color >> 8 & 255) * factor);
		int blue = (int) ((color & 255) * factor);
		return red << 16 | green << 8 | blue;
	}
}

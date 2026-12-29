package danupon.elementalbows.client;

import danupon.elementalbows.Element;
import danupon.elementalbows.ElementalBowItem;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;

/** The skill cooldowns the server told this client, counted down here, and their bar under the crosshair. */
final class ClientCooldowns {
	private static final int BAR_WIDTH = 24;
	/** Below the vanilla attack indicator, which ends 13 pixels under the middle. */
	private static final int BAR_OFFSET = 18;
	private static final int READY_FLASH = 15;

	private static final int[] REMAINING = new int[Element.values().length];
	private static final int[] TOTAL = new int[REMAINING.length];
	private static final int[] FLASH = new int[REMAINING.length];

	private ClientCooldowns() {
	}

	static void set(int element, int remaining, int total) {
		if (element >= 0 && element < REMAINING.length) {
			REMAINING[element] = Math.max(0, remaining);
			TOTAL[element] = Math.max(1, total);
			FLASH[element] = 0;
		}
	}

	static void clear() {
		for (int i = 0; i < REMAINING.length; i++) {
			set(i, 0, 1);
		}
	}

	static void tick() {
		for (int i = 0; i < REMAINING.length; i++) {
			if (REMAINING[i] > 0 && --REMAINING[i] == 0) {
				FLASH[i] = READY_FLASH;
			} else if (FLASH[i] > 0) {
				FLASH[i]--;
			}
		}
	}

	static int remaining(Element element) {
		return REMAINING[element.ordinal()];
	}

	static boolean isReady(Element element) {
		return remaining(element) == 0;
	}

	/** How much of the bar is filled, 1 when ready. */
	static float progress(Element element, float partialTick) {
		int i = element.ordinal();
		return REMAINING[i] == 0 ? 1.0F : Math.clamp(1.0F - (REMAINING[i] - partialTick) / TOTAL[i], 0.0F, 1.0F);
	}

	static void renderBar(GuiGraphics graphics, DeltaTracker delta) {
		Minecraft client = Minecraft.getInstance();
		LocalPlayer player = client.player;
		if (player == null || client.options.hideGui || player.isSpectator() || client.getCameraEntity() != player) {
			return;
		}
		Element element = ElementalBowItem.elementOf(player.getMainHandItem());
		if (element == null) {
			element = ElementalBowItem.elementOf(player.getOffhandItem());
		}
		if (element == null || isReady(element) && FLASH[element.ordinal()] == 0) {
			return;
		}
		int x = (graphics.guiWidth() - BAR_WIDTH) / 2;
		int y = graphics.guiHeight() / 2 + BAR_OFFSET;
		boolean ready = isReady(element);
		int filled = Math.round((BAR_WIDTH - 2) * progress(element, delta.getGameTimeDeltaPartialTick(false)));
		graphics.fill(x, y, x + BAR_WIDTH, y + 4, 0xA0000000);
		graphics.fill(x + 1, y + 1, x + 1 + filled, y + 3, ready ? 0xFFFFFFFF : 0xFF000000 | element.color);
	}
}

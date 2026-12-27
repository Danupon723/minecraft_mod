package danupon.elementalwings.client;

import danupon.elementalwings.ToggleWings;
import danupon.elementalwings.WingItem;
import danupon.elementalwings.WingSlot;
import danupon.elementalwings.client.mixin.AbstractContainerScreenAccessor;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** The back slot as a button in the inventory. It sends the same packet as the key, so it also works on a 1.0.0 server. */
final class WingButton extends AbstractButton {
	static final int SIZE = 16;
	/** From the corner of the inventory. Survival: upper right corner of the player's picture. Creative: the empty area beside the armor. */
	static final int SURVIVAL_X = 58;
	static final int SURVIVAL_Y = 9;
	static final int CREATIVE_X = 148;
	static final int CREATIVE_Y = 20;

	private final Screen screen;
	private ItemStack icon = ItemStack.EMPTY;
	private boolean worn;
	private Component shown = CommonComponents.EMPTY;

	private WingButton(Screen screen) {
		super(0, 0, SIZE, SIZE, CommonComponents.EMPTY);
		this.screen = screen;
	}

	static void init() {
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof InventoryScreen || screen instanceof CreativeModeInventoryScreen) {
				WingButton button = new WingButton(screen);
				button.update();
				Screens.getButtons(screen).add(button);
				// Every frame: the inventory moves with the recipe book, and wings come and go.
				ScreenEvents.beforeRender(screen).register((current, graphics, mouseX, mouseY, delta) -> button.update());
			}
		});
	}

	private void update() {
		AbstractContainerScreenAccessor corner = (AbstractContainerScreenAccessor) this.screen;
		boolean room;
		if (this.screen instanceof CreativeModeInventoryScreen creative) {
			this.setPosition(corner.elementalwings$left() + CREATIVE_X, corner.elementalwings$top() + CREATIVE_Y);
			// On the other tabs the game ignores changes the server makes to the inventory.
			room = creative.isInventoryOpen();
		} else {
			this.setPosition(corner.elementalwings$left() + SURVIVAL_X, corner.elementalwings$top() + SURVIVAL_Y);
			// In a narrow window the open recipe book covers the inventory.
			room = !(((InventoryScreen) this.screen).getRecipeBookComponent().isVisible() && this.screen.width < 379);
		}
		Player player = Minecraft.getInstance().player;
		this.icon = ItemStack.EMPTY;
		if (player != null && room && ClientPlayNetworking.canSend(ToggleWings.TYPE)) {
			ItemStack back = WingSlot.get(player);
			this.worn = back.getItem() instanceof WingItem;
			int slot = this.worn ? -1 : WingSlot.find(player.getInventory());
			this.icon = this.worn ? back : slot < 0 ? ItemStack.EMPTY : player.getInventory().getItem(slot);
		}
		this.visible = !this.icon.isEmpty();
		if (this.visible) {
			Component text = describe(this.worn, this.icon.getHoverName(), this.worn && WingSlot.isStuck(player, this.icon), player.getInventory().getFreeSlot() < 0);
			if (!text.equals(this.shown)) {
				this.shown = text;
				this.setMessage(text);
				this.setTooltip(Tooltip.create(text));
			}
		}
	}

	/** Says beforehand what a click will do, and why it might not. */
	static Component describe(boolean worn, Component name, boolean bound, boolean full) {
		MutableComponent text = Component.translatable(worn ? "button.elementalwings.off" : "button.elementalwings.on", name);
		if (bound) {
			text.append("\n").append(Component.translatable("message.elementalwings.bound"));
		} else if (worn && full) {
			text.append("\n").append(Component.translatable("button.elementalwings.full"));
		}
		return text.append("\n").append(Component.translatable("button.elementalwings.other", Component.keybind("key.elementalwings.toggle")));
	}

	@Override
	public void onPress() {
		if (ClientPlayNetworking.canSend(ToggleWings.TYPE)) {
			ClientPlayNetworking.send(ToggleWings.INSTANCE);
		}
	}

	@Override
	protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		int x = this.getX();
		int y = this.getY();
		// Looks like a slot, outlined in green while the wings are worn.
		graphics.fill(x - 1, y - 1, x + SIZE + 1, y + SIZE + 1, this.worn ? 0xFF6FDC5A : 0xFF373737);
		graphics.fill(x, y, x + SIZE, y + SIZE, 0xFF8B8B8B);
		graphics.renderItem(this.icon, x, y);
		if (this.isHoveredOrFocused()) {
			graphics.fill(x, y, x + SIZE, y + SIZE, 200, 0x80FFFFFF);
		}
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		this.defaultButtonNarrationText(output);
	}
}

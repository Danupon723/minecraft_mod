package danupon.elementalbows.client;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.network.chat.Component;

/** The ways to the settings, apart from Mod Menu. There is no key on purpose: the owner's game has too many already. */
final class SettingsEntryPoints {
	private static final int MARGIN = 6;
	private static final int BUTTON_WIDTH = 100;
	private static final int SMALLEST = 20;
	private static boolean open;

	private SettingsEntryPoints() {
	}

	static void init() {
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof SoundOptionsScreen) {
				addButton(client, screen, width);
			}
		});
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registries) -> dispatcher.register(ClientCommandManager.literal("bowsound").executes(context -> {
			open = true;
			return 1;
		})));
	}

	/** A tick after the command, because the chat closes itself, and any screen, first. */
	static void tick(Minecraft client) {
		if (open) {
			open = false;
			client.setScreen(new BowSettingsScreen(null));
		}
	}

	/** Free space left of the centred title, 0 if there is none. The bottom corners belong to the sword and the armor mod. */
	static int buttonWidth(int screenWidth, int titleWidth) {
		int room = (screenWidth - titleWidth) / 2 - 2 * MARGIN;
		return room < SMALLEST ? 0 : Math.min(BUTTON_WIDTH, room);
	}

	private static void addButton(Minecraft client, Screen screen, int width) {
		// Resizing keeps the widgets of this screen but fires the event again.
		Screens.getButtons(screen).removeIf(widget -> widget instanceof SettingsButton);
		int buttonWidth = buttonWidth(width, client.font.width(screen.getTitle()));
		if (buttonWidth > 0) {
			Screens.getButtons(screen).add(new SettingsButton(buttonWidth, button -> client.setScreen(new BowSettingsScreen(screen))));
		}
	}

	private static final class SettingsButton extends Button {
		private SettingsButton(int width, OnPress onPress) {
			super(MARGIN, MARGIN, width, 20, Component.translatable("options.elementalbows.button"), onPress, DEFAULT_NARRATION);
		}
	}
}

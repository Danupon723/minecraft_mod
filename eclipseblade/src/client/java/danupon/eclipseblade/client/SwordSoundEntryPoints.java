package danupon.eclipseblade.client;

import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.network.chat.Component;

/** The ways into the sound screen, apart from Mod Menu. */
final class SwordSoundEntryPoints {
	/** Half of the vanilla Done button plus a gap. */
	private static final int CLEAR_OF_DONE = 105;

	private SwordSoundEntryPoints() {
	}

	static void init() {
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof SoundOptionsScreen) {
				addButton(client, screen, width, height);
			}
		});
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(ClientCommandManager.literal("swordsound").executes(context -> {
			// The chat screen closes after the command, so open ours afterwards.
			Minecraft client = context.getSource().getClient();
			client.tell(() -> client.setScreen(new SwordSoundScreen(null)));
			return 1;
		})));
	}

	private static void addButton(Minecraft client, Screen screen, int width, int height) {
		// Resizing keeps the widgets of this screen but fires the event again.
		Screens.getButtons(screen).removeIf(widget -> widget instanceof SoundButton);
		int x = width / 2 + CLEAR_OF_DONE;
		int buttonWidth = Math.min(100, width - x - 5);
		Screens.getButtons(screen).add(new SoundButton(x, height - 27, buttonWidth, button -> client.setScreen(new SwordSoundScreen(screen))));
	}

	private static final class SoundButton extends Button {
		private SoundButton(int x, int y, int width, OnPress onPress) {
			super(x, y, width, 20, Component.translatable("options.eclipseblade.sounds.button"), onPress, DEFAULT_NARRATION);
		}
	}
}

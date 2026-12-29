package danupon.eclipsetools.client;

import danupon.eclipsetools.OreSightPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.network.chat.Component;

public class EclipseToolsClient implements ClientModInitializer {
	private static boolean openSoundSettings;

	@Override
	public void onInitializeClient() {
		SoundSettings.load();
		ClientPlayNetworking.registerGlobalReceiver(OreSightPayload.TYPE, (payload, context) -> OreSight.start(payload.radius(), payload.ticks()));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(OreSight::stop));
		ClientTickEvents.END_CLIENT_TICK.register(EclipseToolsClient::tick);
		WorldRenderEvents.LAST.register(OreSight::render);
		WorldRenderEvents.BLOCK_OUTLINE.register(HammerOutline::render);

		// Opened a tick later: the chat closes itself, and any screen, after a command.
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registries) -> dispatcher.register(
				ClientCommandManager.literal("toolsound").executes(context -> {
					openSoundSettings = true;
					return 1;
				})));
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof SoundOptionsScreen) {
				// Resizing keeps the widgets of this screen but fires the event again.
				Screens.getButtons(screen).removeIf(widget -> widget instanceof SoundButton);
				Screens.getButtons(screen).add(new SoundButton(width, button -> client.setScreen(new SoundSettingsScreen(screen))));
			}
		});
	}

	/** Leaves the middle of the header free for the title. The narrowest window the game makes is 320 wide. */
	static int soundButtonWidth(int screenWidth) {
		return Math.max(20, Math.min(100, screenWidth / 2 - 80));
	}

	/** Top right corner: the sword uses the bottom right one, the armor the bottom left one, the bows the top left one. */
	private static final class SoundButton extends Button {
		private SoundButton(int screenWidth, OnPress onPress) {
			super(screenWidth - 6 - soundButtonWidth(screenWidth), 6, soundButtonWidth(screenWidth), 20,
					Component.translatable("options.eclipsetools.button"), onPress, DEFAULT_NARRATION);
		}
	}

	private static void tick(Minecraft client) {
		if (openSoundSettings) {
			openSoundSettings = false;
			client.setScreen(new SoundSettingsScreen(null));
		}
		if (!client.isPaused()) {
			OreSight.tick(client);
		}
	}
}

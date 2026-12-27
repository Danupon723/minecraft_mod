package danupon.elementalwings.client;

import danupon.elementalwings.ToggleWings;
import danupon.elementalwings.WingSlot;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.lwjgl.glfw.GLFW;

public class ElementalWingsClient implements ClientModInitializer {
	public static final KeyMapping TOGGLE_KEY = new KeyMapping("key.elementalwings.toggle", GLFW.GLFW_KEY_G, "key.categories.elementalwings");
	private static boolean openSettings;

	@Override
	public void onInitializeClient() {
		TrailSettings.load();
		ArmorCompat.init();
		KeyBindingHelper.registerKeyBinding(TOGGLE_KEY);
		WingKey.init(TOGGLE_KEY);
		WingButton.init();

		LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof PlayerRenderer playerRenderer) {
				helper.register(new WingLayer(playerRenderer));
			}
		});
		LivingEntityFeatureRenderEvents.ALLOW_CAPE_RENDER.register(player -> !WingSlot.isWearing(player));
		WorldRenderEvents.START.register(Wearers::frame);
		WorldRenderEvents.AFTER_TRANSLUCENT.register(TrailRenderer::render);

		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(Wearers::clear));
		ClientTickEvents.END_CLIENT_TICK.register(ElementalWingsClient::tick);
		// Opened a tick later: the chat closes itself, and any screen, after a command.
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registries) -> dispatcher.register(
				ClientCommandManager.literal("wingtrail").executes(context -> {
					openSettings = true;
					return 1;
				})));
	}

	private static void tick(Minecraft client) {
		if (openSettings) {
			openSettings = false;
			client.setScreen(new TrailSettingsScreen(null));
		}
		Wearers.tick(client);
		WingKey.refresh(client);
		while (WingKey.consume()) {
			if (client.player != null && ClientPlayNetworking.canSend(ToggleWings.TYPE)) {
				ClientPlayNetworking.send(ToggleWings.INSTANCE);
			}
		}
	}
}

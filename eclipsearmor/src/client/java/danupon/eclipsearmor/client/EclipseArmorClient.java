package danupon.eclipsearmor.client;

import danupon.eclipsearmor.Element;
import danupon.eclipsearmor.ModItems;
import danupon.eclipsearmor.Payloads;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.ArmorRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import org.lwjgl.glfw.GLFW;

public class EclipseArmorClient implements ClientModInitializer {
	public static final KeyMapping SKILL_KEY = new KeyMapping("key.eclipsearmor.skill", GLFW.GLFW_KEY_R, "key.categories.eclipsearmor");
	private static boolean openSoundSettings;

	@Override
	public void onInitializeClient() {
		SoundSettings.load();
		WingsCompat.init();
		KeyBindingHelper.registerKeyBinding(SKILL_KEY);
		for (Element element : Element.values()) {
			Item[] items = new Item[ModItems.TYPES.length];
			for (int i = 0; i < items.length; i++) {
				ArmorItem.Type type = ModItems.TYPES[i];
				items[i] = ModItems.get(element, type);
			}
			ArmorRenderer.register(new SetArmorRenderer(element), items);
		}

		ClientPlayNetworking.registerGlobalReceiver(Payloads.Cooldown.TYPE, (payload, context) -> ClientState.setCooldown(payload.remaining(), payload.total()));
		ClientPlayNetworking.registerGlobalReceiver(Payloads.Shadow.TYPE, (payload, context) -> ClientState.setShadow(payload.entityId(), payload.ticks()));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientState.clear());
		ClientTickEvents.END_CLIENT_TICK.register(EclipseArmorClient::tick);
		HudRenderCallback.EVENT.register((graphics, delta) -> SetHud.renderSkill(graphics));

		// Opened a tick later: the chat closes itself, and any screen, after a command.
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registries) -> dispatcher.register(
				ClientCommandManager.literal("armorsound").executes(context -> {
					openSoundSettings = true;
					return 1;
				})));
		ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
			if (screen instanceof SoundOptionsScreen) {
				// "Done" is 200 wide in the middle of the footer.
				int buttonWidth = Math.min(110, width / 2 - 100 - 12);
				if (buttonWidth >= 20) {
					Screens.getButtons(screen).add(Button.builder(Component.translatable("options.eclipsearmor.button"),
							button -> client.setScreen(new SoundSettingsScreen(screen))).bounds(6, height - 26, buttonWidth, 20).build());
				}
			}
		});
	}

	private static void tick(Minecraft client) {
		if (openSoundSettings) {
			openSoundSettings = false;
			client.setScreen(new SoundSettingsScreen(null));
		}
		if (!client.isPaused()) {
			ClientState.tick();
		}
		while (SKILL_KEY.consumeClick()) {
			if (client.player != null && Element.wornBy(client.player) != null && ClientPlayNetworking.canSend(Payloads.UseSkill.TYPE)) {
				ClientPlayNetworking.send(Payloads.UseSkill.INSTANCE);
			}
		}
	}
}

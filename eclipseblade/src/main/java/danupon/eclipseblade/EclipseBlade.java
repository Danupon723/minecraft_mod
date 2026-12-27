package danupon.eclipseblade;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.resources.ResourceLocation;

public class EclipseBlade implements ModInitializer {
	public static final String MOD_ID = "eclipseblade";

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		ModRegistry.init();
		Payloads.init();
		Imprisoned.init();
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			ComboManager.tick(server);
			ActiveSkills.tickAll();
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> ComboManager.clear(handler.player.getUUID()));
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			ComboManager.clearAll();
			ActiveSkills.clearAll();
		});
	}
}

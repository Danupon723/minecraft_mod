package danupon.elementalwings;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.EntityElytraEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.gameevent.GameEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ElementalWings implements ModInitializer {
	public static final String MOD_ID = "elementalwings";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		WingItem.init();
		WingSlot.init();
		WingsCommand.init();
		PayloadTypeRegistry.playC2S().register(ToggleWings.TYPE, ToggleWings.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ToggleWings.TYPE, (payload, context) -> WingSlot.toggle(context.player()));

		// Asked on both sides, so the client may start gliding and the server agrees.
		EntityElytraEvents.CUSTOM.register((entity, tickElytra) -> {
			if (!WingSlot.isWearing(entity)) {
				return false;
			}
			// Same vibration as a vanilla elytra, but nothing to wear out.
			if (tickElytra && !entity.level().isClientSide && (entity.getFallFlyingTicks() + 1) % 10 == 0) {
				entity.gameEvent(GameEvent.ELYTRA_GLIDE);
			}
			return true;
		});
	}
}

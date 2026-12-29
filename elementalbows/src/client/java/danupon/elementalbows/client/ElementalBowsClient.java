package danupon.elementalbows.client;

import danupon.elementalbows.ElementalArrow;
import danupon.elementalbows.ElementalBowItem;
import danupon.elementalbows.GaleArrow;
import danupon.elementalbows.ModRegistry;
import danupon.elementalbows.Payloads;
import danupon.elementalbows.Phoenix;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;

public class ElementalBowsClient implements ClientModInitializer {
	private int ticks;

	@Override
	public void onInitializeClient() {
		BowSettings.load();
		BowModels.init();
		registerPull();

		EntityRendererRegistry.register(ModRegistry.ARROW, ArrowRenderers.Arrow::new);
		EntityRendererRegistry.register(ModRegistry.GALE_ARROW, ArrowRenderers.Gale::new);
		EntityRendererRegistry.register(ModRegistry.PHOENIX, ArrowRenderers.PhoenixBird::new);
		EntityRendererRegistry.register(ModRegistry.SKILL_ZONE, SkillZoneRenderer::new);

		ParticleFactoryRegistry.getInstance().register(ModRegistry.MOTE, sprites -> {
			Motes.sprites = sprites;
			return (type, level, x, y, z, vx, vy, vz) -> new Mote(level, x, y, z, vx, vy, vz, 0xFFFFFF, 0.06F, 12, 0.0F, sprites);
		});
		ElementalArrow.clientTick = Motes::arrow;
		GaleArrow.clientTick = Motes::gale;
		Phoenix.clientTick = Motes::phoenix;
		ElementalBowItem.cooldownView = ClientCooldowns::remaining;

		ClientPlayNetworking.registerGlobalReceiver(Payloads.Cooldown.TYPE, (payload, context) -> ClientCooldowns.set(payload.element(), payload.remaining(), payload.total()));
		ClientPlayNetworking.registerGlobalReceiver(Payloads.Burst.TYPE, (payload, context) -> Motes.burst(context.client(), payload));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
			ClientCooldowns.clear();
			DrawSounds.clear();
			HeldEffect.clear();
		}));
		ClientTickEvents.END_CLIENT_TICK.register(this::tick);
		HudRenderCallback.EVENT.register(ClientCooldowns::renderBar);
		SettingsEntryPoints.init();
	}

	/** The item models ask for these two, as with the vanilla bow but with each bow's own draw time. */
	static void registerPull() {
		for (ElementalBowItem bow : ModRegistry.bows()) {
			ItemProperties.register(bow, ResourceLocation.withDefaultNamespace("pull"), (stack, level, entity, seed) ->
					entity == null || entity.getUseItem() != stack ? 0.0F : (float) entity.getTicksUsingItem() / bow.element.drawTicks);
			ItemProperties.register(bow, ResourceLocation.withDefaultNamespace("pulling"), (stack, level, entity, seed) ->
					entity != null && entity.isUsingItem() && entity.getUseItem() == stack ? 1.0F : 0.0F);
		}
	}

	private void tick(Minecraft client) {
		SettingsEntryPoints.tick(client);
		if (client.isPaused()) {
			return;
		}
		ClientCooldowns.tick();
		DrawSounds.tick(client);
		Motes.tick();
		if (++this.ticks % 200 == 0) {
			HeldEffect.forgetOld();
		}
	}
}

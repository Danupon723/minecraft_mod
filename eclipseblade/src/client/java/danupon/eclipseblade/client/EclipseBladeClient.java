package danupon.eclipseblade.client;

import danupon.eclipseblade.ComboStep;
import danupon.eclipseblade.ComboSwordItem;
import danupon.eclipseblade.ModRegistry;
import danupon.eclipseblade.Payloads;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;

public class EclipseBladeClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ParticleFactoryRegistry particles = ParticleFactoryRegistry.getInstance();
		SlashParticle.register(ModRegistry.ECLIPSE_SMASH);
		for (ComboSwordItem sword : ModRegistry.SWORDS) {
			SlashParticle.register(sword.effects().slash());
			particles.register(sword.effects().hit(), sprites -> (type, level, x, y, z, xd, yd, zd) -> new HitParticle(level, x, y, z, sprites));
		}
		particles.register(ModRegistry.BLOOD_DROP, sprites -> (type, level, x, y, z, xd, yd, zd) -> new BloodDropParticle(level, x, y, z, sprites));

		SkillModels.init();
		EntityRendererRegistry.register(ModRegistry.STONE_SPIKE, StoneSpikeRenderer::new);
		EntityRendererRegistry.register(ModRegistry.FIRE_DRAGON, FireDragonRenderer::new);
		EntityRendererRegistry.register(ModRegistry.WATER_PRISON, WaterPrisonRenderer::new);

		SwordSounds.load();
		SwordSoundEntryPoints.init();

		ClientPlayNetworking.registerGlobalReceiver(Payloads.PlaySwing.TYPE, (payload, context) -> {
			if (context.player().level().getEntity(payload.entityId()) instanceof AbstractClientPlayer player
					&& payload.sword() instanceof ComboSwordItem sword) {
				ClientSwings.start(player, sword, ComboStep.byId(payload.step()));
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(Payloads.PlayWave.TYPE, (payload, context) -> SlashParticle.spawnWave(context.client(), payload));
		ClientPlayNetworking.registerGlobalReceiver(Payloads.PlayBurst.TYPE, (payload, context) -> BurstEffects.play(context.client(), payload));
		ClientPlayNetworking.registerGlobalReceiver(Payloads.PlayDash.TYPE, (payload, context) -> ClientDash.start(payload));

		ClientTickEvents.START_CLIENT_TICK.register(ClientDash::tick);
		ClientTickEvents.END_CLIENT_TICK.register(ClientSwings::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
			ClientSwings.clear();
			ClientDash.clear();
		}));
	}

	/** Sent before the vanilla swing packet, which resets the attack charge on the server. */
	public static void onSwingAtAir(LocalPlayer player) {
		if (player.getMainHandItem().getItem() instanceof ComboSwordItem && ClientPlayNetworking.canSend(Payloads.AirSwing.TYPE)) {
			ClientPlayNetworking.send(new Payloads.AirSwing());
		}
	}
}

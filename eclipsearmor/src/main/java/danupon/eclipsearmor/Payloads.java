package danupon.eclipsearmor;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

public final class Payloads {
	/** Client to server: "I pressed the skill key". Carries nothing, the server decides everything. */
	public record UseSkill() implements CustomPacketPayload {
		public static final UseSkill INSTANCE = new UseSkill();
		public static final Type<UseSkill> TYPE = new Type<>(EclipseArmor.id("use_skill"));
		static final StreamCodec<RegistryFriendlyByteBuf, UseSkill> CODEC = StreamCodec.unit(INSTANCE);

		@Override
		public Type<UseSkill> type() {
			return TYPE;
		}
	}

	/** Server to the owner: cooldown for the HUD. */
	public record Cooldown(int remaining, int total) implements CustomPacketPayload {
		public static final Type<Cooldown> TYPE = new Type<>(EclipseArmor.id("cooldown"));
		static final StreamCodec<RegistryFriendlyByteBuf, Cooldown> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, Cooldown::remaining, ByteBufCodecs.VAR_INT, Cooldown::total, Cooldown::new);

		@Override
		public Type<Cooldown> type() {
			return TYPE;
		}
	}

	/** Server to every viewer: hide this player's set and held items for some ticks (0 shows them again). */
	public record Shadow(int entityId, int ticks) implements CustomPacketPayload {
		public static final Type<Shadow> TYPE = new Type<>(EclipseArmor.id("shadow"));
		static final StreamCodec<RegistryFriendlyByteBuf, Shadow> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, Shadow::entityId, ByteBufCodecs.VAR_INT, Shadow::ticks, Shadow::new);

		@Override
		public Type<Shadow> type() {
			return TYPE;
		}
	}

	private Payloads() {
	}

	static void init() {
		PayloadTypeRegistry.playC2S().register(UseSkill.TYPE, UseSkill.CODEC);
		PayloadTypeRegistry.playS2C().register(Cooldown.TYPE, Cooldown.CODEC);
		PayloadTypeRegistry.playS2C().register(Shadow.TYPE, Shadow.CODEC);
	}

	static void send(ServerPlayer player, CustomPacketPayload payload) {
		if (ServerPlayNetworking.canSend(player, payload.type())) {
			ServerPlayNetworking.send(player, payload);
		}
	}

	static void sendToViewers(ServerPlayer player, CustomPacketPayload payload) {
		send(player, payload);
		for (ServerPlayer viewer : PlayerLookup.tracking(player)) {
			if (viewer != player) {
				send(viewer, payload);
			}
		}
	}
}

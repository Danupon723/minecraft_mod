package danupon.eclipsetools;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** Server to the owner: "you may see ores now". The client looks for the ores itself. */
public record OreSightPayload(int radius, int ticks) implements CustomPacketPayload {
	public static final Type<OreSightPayload> TYPE = new Type<>(EclipseTools.id("ore_sight"));
	static final StreamCodec<RegistryFriendlyByteBuf, OreSightPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, OreSightPayload::radius, ByteBufCodecs.VAR_INT, OreSightPayload::ticks, OreSightPayload::new);

	@Override
	public Type<OreSightPayload> type() {
		return TYPE;
	}

	static void init() {
		PayloadTypeRegistry.playS2C().register(TYPE, CODEC);
	}

	public static void send(ServerPlayer player) {
		if (ServerPlayNetworking.canSend(player, TYPE)) {
			ServerPlayNetworking.send(player, new OreSightPayload(Balance.ORE_SIGHT_RADIUS, Balance.ORE_SIGHT_TICKS));
		}
	}
}

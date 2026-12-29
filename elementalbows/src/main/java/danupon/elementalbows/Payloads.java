package danupon.elementalbows;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Server to client only. The server never trusts the client about skills. */
public final class Payloads {
	private static final double VIEW_DISTANCE = 96.0;

	/** To the owner: how long until this bow's skill is ready. */
	public record Cooldown(int element, int remaining, int total) implements CustomPacketPayload {
		public static final Type<Cooldown> TYPE = new Type<>(ElementalBows.id("cooldown"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Cooldown> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, Cooldown::element, ByteBufCodecs.VAR_INT, Cooldown::remaining, ByteBufCodecs.VAR_INT, Cooldown::total, Cooldown::new);

		@Override
		public Type<Cooldown> type() {
			return TYPE;
		}
	}

	/** To everyone near: a burst of motes. The radius is 0 for an ordinary arrow. */
	public record Burst(int element, double x, double y, double z, float radius) implements CustomPacketPayload {
		public static final Type<Burst> TYPE = new Type<>(ElementalBows.id("burst"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Burst> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, Burst::element, ByteBufCodecs.DOUBLE, Burst::x, ByteBufCodecs.DOUBLE, Burst::y, ByteBufCodecs.DOUBLE, Burst::z,
				ByteBufCodecs.FLOAT, Burst::radius, Burst::new);

		@Override
		public Type<Burst> type() {
			return TYPE;
		}
	}

	private Payloads() {
	}

	static void init() {
		PayloadTypeRegistry.playS2C().register(Cooldown.TYPE, Cooldown.CODEC);
		PayloadTypeRegistry.playS2C().register(Burst.TYPE, Burst.CODEC);
	}

	static void send(ServerPlayer player, CustomPacketPayload payload) {
		if (ServerPlayNetworking.canSend(player, payload.type())) {
			ServerPlayNetworking.send(player, payload);
		}
	}

	static void burst(ServerLevel level, Element element, Vec3 at, float radius) {
		Burst burst = new Burst(element.ordinal(), at.x, at.y, at.z, radius);
		for (ServerPlayer viewer : level.players()) {
			if (viewer.distanceToSqr(at) < VIEW_DISTANCE * VIEW_DISTANCE) {
				send(viewer, burst);
			}
		}
	}
}

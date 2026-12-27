package danupon.eclipseblade;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;

public final class Payloads {
	private static final StreamCodec<RegistryFriendlyByteBuf, Item> ITEM_CODEC = ByteBufCodecs.registry(Registries.ITEM);
	private static final StreamCodec<RegistryFriendlyByteBuf, Vec3> VEC3_CODEC = StreamCodec.composite(
			ByteBufCodecs.DOUBLE, Vec3::x, ByteBufCodecs.DOUBLE, Vec3::y, ByteBufCodecs.DOUBLE, Vec3::z, Vec3::new);

	/** Client to server: "I swung at air". It carries nothing; the server decides the combo step and the charge. */
	public record AirSwing() implements CustomPacketPayload {
		public static final Type<AirSwing> TYPE = new Type<>(EclipseBlade.id("air_swing"));
		public static final StreamCodec<RegistryFriendlyByteBuf, AirSwing> CODEC = StreamCodec.unit(new AirSwing());

		@Override
		public Type<AirSwing> type() {
			return TYPE;
		}
	}

	/** Server to client: play a combo step on a player. */
	public record PlaySwing(int entityId, Item sword, int step) implements CustomPacketPayload {
		public static final Type<PlaySwing> TYPE = new Type<>(EclipseBlade.id("play_swing"));
		public static final StreamCodec<RegistryFriendlyByteBuf, PlaySwing> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, PlaySwing::entityId, ITEM_CODEC, PlaySwing::sword, ByteBufCodecs.VAR_INT, PlaySwing::step, PlaySwing::new);

		@Override
		public Type<PlaySwing> type() {
			return TYPE;
		}
	}

	/** Server to client: draw a crescent wave travelling the given distance (already cut short at walls). */
	public record PlayWave(Item sword, Vec3 start, float yaw, float distance, float roll, float size) implements CustomPacketPayload {
		public static final Type<PlayWave> TYPE = new Type<>(EclipseBlade.id("play_wave"));
		public static final StreamCodec<RegistryFriendlyByteBuf, PlayWave> CODEC = StreamCodec.composite(
				ITEM_CODEC, PlayWave::sword, VEC3_CODEC, PlayWave::start,
				ByteBufCodecs.FLOAT, PlayWave::yaw, ByteBufCodecs.FLOAT, PlayWave::distance,
				ByteBufCodecs.FLOAT, PlayWave::roll, ByteBufCodecs.FLOAT, PlayWave::size, PlayWave::new);

		@Override
		public Type<PlayWave> type() {
			return TYPE;
		}
	}

	/** Server to client: a burst of particles around a point. */
	public record PlayBurst(Item sword, int kind, Vec3 position, float radius) implements CustomPacketPayload {
		public static final int EARTH_SLAM = 0;
		public static final int FIRE_RING = 1;
		public static final int FIRE_EXPLOSION = 2;

		public static final Type<PlayBurst> TYPE = new Type<>(EclipseBlade.id("play_burst"));
		public static final StreamCodec<RegistryFriendlyByteBuf, PlayBurst> CODEC = StreamCodec.composite(
				ITEM_CODEC, PlayBurst::sword, ByteBufCodecs.VAR_INT, PlayBurst::kind, VEC3_CODEC, PlayBurst::position,
				ByteBufCodecs.FLOAT, PlayBurst::radius, PlayBurst::new);

		@Override
		public Type<PlayBurst> type() {
			return TYPE;
		}
	}

	/** Server to the dashing player only: players move themselves in Minecraft, so their client carries out the dash. */
	public record PlayDash(Vec3 velocity, int ticks) implements CustomPacketPayload {
		public static final Type<PlayDash> TYPE = new Type<>(EclipseBlade.id("play_dash"));
		public static final StreamCodec<RegistryFriendlyByteBuf, PlayDash> CODEC = StreamCodec.composite(
				VEC3_CODEC, PlayDash::velocity, ByteBufCodecs.VAR_INT, PlayDash::ticks, PlayDash::new);

		@Override
		public Type<PlayDash> type() {
			return TYPE;
		}
	}

	private Payloads() {
	}

	static void init() {
		PayloadTypeRegistry.playC2S().register(AirSwing.TYPE, AirSwing.CODEC);
		PayloadTypeRegistry.playS2C().register(PlaySwing.TYPE, PlaySwing.CODEC);
		PayloadTypeRegistry.playS2C().register(PlayWave.TYPE, PlayWave.CODEC);
		PayloadTypeRegistry.playS2C().register(PlayBurst.TYPE, PlayBurst.CODEC);
		PayloadTypeRegistry.playS2C().register(PlayDash.TYPE, PlayDash.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(AirSwing.TYPE, (payload, context) -> ComboManager.airSwing(context.player()));
	}

	static void broadcast(ServerPlayer player, CustomPacketPayload payload) {
		send(player, payload);
		for (ServerPlayer viewer : PlayerLookup.tracking(player)) {
			if (viewer != player) {
				send(viewer, payload);
			}
		}
	}

	static void send(ServerPlayer player, CustomPacketPayload payload) {
		if (ServerPlayNetworking.canSend(player, payload.type())) {
			ServerPlayNetworking.send(player, payload);
		}
	}
}

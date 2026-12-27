package danupon.elementalwings;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: take the worn wings off, or put some on. The server decides which. */
public record ToggleWings() implements CustomPacketPayload {
	public static final ToggleWings INSTANCE = new ToggleWings();
	public static final Type<ToggleWings> TYPE = new Type<>(ElementalWings.id("toggle"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ToggleWings> CODEC = StreamCodec.unit(INSTANCE);

	@Override
	public Type<ToggleWings> type() {
		return TYPE;
	}
}

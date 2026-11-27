package fr.copywand;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client -> serveur : action 0 = tourner (delta.x = +1/-1), action 1 = décaler (delta = déplacement). */
public record ControlPayload(int action, BlockPos delta) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ControlPayload> TYPE =
			new CustomPacketPayload.Type<>(CopyWandMod.id("control"));

	public static final StreamCodec<RegistryFriendlyByteBuf, ControlPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, ControlPayload::action,
			BlockPos.STREAM_CODEC, ControlPayload::delta,
			ControlPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}

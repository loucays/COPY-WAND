package fr.copywand;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Serveur -> client : taille de la copie, décalage et rotation (pour l'aperçu). size = 0 : rien de copié. */
public record SyncPayload(BlockPos size, BlockPos offset, int rotation) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<SyncPayload> TYPE =
			new CustomPacketPayload.Type<>(CopyWandMod.id("sync"));

	public static final StreamCodec<RegistryFriendlyByteBuf, SyncPayload> CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, SyncPayload::size,
			BlockPos.STREAM_CODEC, SyncPayload::offset,
			ByteBufCodecs.VAR_INT, SyncPayload::rotation,
			SyncPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}

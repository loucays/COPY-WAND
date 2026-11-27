package fr.copywand;

import net.minecraft.core.BlockPos;

/** Ce que le client sait de la copie (envoyé par le serveur), pour dessiner l'aperçu. */
public final class ClientState {
	public static BlockPos size = BlockPos.ZERO;
	public static BlockPos offset = BlockPos.ZERO;
	public static int rotation = 0;

	public static boolean active() {
		return size.getX() > 0;
	}

	public static void update(SyncPayload p) {
		size = p.size();
		offset = p.offset();
		rotation = p.rotation();
	}

	private ClientState() {
	}
}

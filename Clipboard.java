package fr.copywand;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

/** Sélection + presse-papier de chaque joueur (en mémoire, côté serveur). */
public final class Clipboard {
	public static final int MAX_SIDE = 128;
	public static final int MAX_VOLUME = 262144;

	private static final Map<UUID, Session> SESSIONS = new HashMap<>();

	public static final class Session {
		public BlockPos pos1;
		public BlockPos pos2;
		public int sx, sy, sz;
		public BlockState[] blocks;
		public int rotation;
		public BlockPos offset = BlockPos.ZERO;
		public long lastLeft = -100, lastRight = -100, lastPaste = -100;
	}

	public static Session get(ServerPlayer player) {
		return SESSIONS.computeIfAbsent(player.getUUID(), id -> new Session());
	}

	/** Copie la zone pos1-pos2. Retourne un message d'erreur, ou null si OK. */
	public static String copy(ServerLevel level, Session s) {
		int minX = Math.min(s.pos1.getX(), s.pos2.getX());
		int minY = Math.min(s.pos1.getY(), s.pos2.getY());
		int minZ = Math.min(s.pos1.getZ(), s.pos2.getZ());
		int sx = Math.abs(s.pos1.getX() - s.pos2.getX()) + 1;
		int sy = Math.abs(s.pos1.getY() - s.pos2.getY()) + 1;
		int sz = Math.abs(s.pos1.getZ() - s.pos2.getZ()) + 1;
		if (sx > MAX_SIDE || sy > MAX_SIDE || sz > MAX_SIDE || (long) sx * sy * sz > MAX_VOLUME) {
			return "Zone trop grande (" + sx + "x" + sy + "x" + sz + "). Maximum : " + MAX_SIDE
					+ " par côté et " + MAX_VOLUME + " blocs.";
		}
		BlockState[] arr = new BlockState[sx * sy * sz];
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (int y = 0; y < sy; y++) {
			for (int z = 0; z < sz; z++) {
				for (int x = 0; x < sx; x++) {
					m.set(minX + x, minY + y, minZ + z);
					arr[(y * sz + z) * sx + x] = level.getBlockState(m);
				}
			}
		}
		s.sx = sx;
		s.sy = sy;
		s.sz = sz;
		s.blocks = arr;
		s.rotation = 0;
		s.offset = BlockPos.ZERO;
		return null;
	}

	/** Colle la copie : "base" = coin minimum de la zone collée. Retourne le nombre de blocs posés. */
	public static int paste(ServerLevel level, Session s, BlockPos base) {
		Rotation rot = switch (s.rotation) {
			case 1 -> Rotation.CLOCKWISE_90;
			case 2 -> Rotation.CLOCKWISE_180;
			case 3 -> Rotation.COUNTERCLOCKWISE_90;
			default -> Rotation.NONE;
		};
		int count = 0;
		for (int y = 0; y < s.sy; y++) {
			for (int z = 0; z < s.sz; z++) {
				for (int x = 0; x < s.sx; x++) {
					BlockState st = s.blocks[(y * s.sz + z) * s.sx + x];
					if (st.isAir()) {
						continue; // l'air n'est pas collé : le terrain autour n'est pas effacé
					}
					int nx;
					int nz;
					switch (s.rotation) {
						case 1 -> { nx = s.sz - 1 - z; nz = x; }
						case 2 -> { nx = s.sx - 1 - x; nz = s.sz - 1 - z; }
						case 3 -> { nx = z; nz = s.sx - 1 - x; }
						default -> { nx = x; nz = z; }
					}
					if (level.setBlock(base.offset(nx, y, nz), st.rotate(rot), 2)) {
						count++;
					}
				}
			}
		}
		return count;
	}

	public static void sync(ServerPlayer player, Session s) {
		BlockPos size = s.blocks == null ? BlockPos.ZERO : new BlockPos(s.sx, s.sy, s.sz);
		ServerPlayNetworking.send(player, new SyncPayload(size, s.offset, s.rotation));
	}

	private Clipboard() {
	}
}

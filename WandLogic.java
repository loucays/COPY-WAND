package fr.copywand;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;

public final class WandLogic {

	private static String fmt(BlockPos p) {
		return p.getX() + " " + p.getY() + " " + p.getZ();
	}

	private static void msg(ServerPlayer player, String text) {
		player.sendSystemMessage(Component.literal(text));
	}

	/** Clic droit sur un bloc avec la baguette. */
	public static void onUse(ServerLevel level, ServerPlayer player, BlockHitResult hit) {
		Clipboard.Session s = Clipboard.get(player);
		long now = level.getGameTime();

		if (player.isShiftKeyDown()) {
			// Shift + clic droit : COLLER
			if (now - s.lastPaste < 10) return;
			s.lastPaste = now;
			if (s.blocks == null) {
				msg(player, "Rien à coller : copie d'abord une zone (clic droit puis clic gauche).");
				return;
			}
			BlockPos base = hit.getBlockPos().relative(hit.getDirection()).offset(s.offset);
			int n = Clipboard.paste(level, s, base);
			msg(player, "Collé : " + n + " blocs à partir de " + fmt(base));
		} else {
			// Clic droit : 1er bloc
			if (now - s.lastRight < 4) return;
			s.lastRight = now;
			s.pos1 = hit.getBlockPos().immutable();
			s.pos2 = null;
			msg(player, "1er bloc : " + fmt(s.pos1));
		}
	}

	/** Clic gauche sur un bloc avec la baguette : 2e bloc, puis copie automatique. */
	public static void onAttack(ServerLevel level, ServerPlayer player, BlockPos pos) {
		Clipboard.Session s = Clipboard.get(player);
		long now = level.getGameTime();
		if (now - s.lastLeft < 10) return;
		s.lastLeft = now;

		s.pos2 = pos.immutable();
		msg(player, "2e bloc : " + fmt(s.pos2));
		if (s.pos1 == null) {
			msg(player, "Choisis d'abord le 1er bloc avec un clic droit.");
			return;
		}
		String error = Clipboard.copy(level, s);
		if (error != null) {
			msg(player, error);
			return;
		}
		msg(player, "Zone copiée : " + s.sx + "x" + s.sy + "x" + s.sz
				+ ". Shift + clic droit pour coller, Shift + molette pour tourner, Shift + flèches pour décaler.");
		Clipboard.sync(player, s);
	}

	private WandLogic() {
	}
}

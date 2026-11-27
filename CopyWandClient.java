package fr.copywand;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.lwjgl.glfw.GLFW;

public class CopyWandClient implements ClientModInitializer {
	private static KeyMapping keyForward, keyBack, keyLeft, keyRight, keyUp, keyDown;
	private static int lastSlot = -1;
	private static boolean lastHeldWand = false;
	private static int tickCounter = 0;

	private static KeyMapping reg(String name, int key, KeyMapping.Category cat) {
		return KeyMappingHelper.registerKeyMapping(new KeyMapping(name, InputConstants.Type.KEYSYM, key, cat));
	}

	@Override
	public void onInitializeClient() {
		KeyMapping.Category cat = KeyMapping.Category.register(CopyWandMod.id("main"));
		keyForward = reg("key.copywand.forward", GLFW.GLFW_KEY_UP, cat);
		keyBack = reg("key.copywand.back", GLFW.GLFW_KEY_DOWN, cat);
		keyLeft = reg("key.copywand.left", GLFW.GLFW_KEY_LEFT, cat);
		keyRight = reg("key.copywand.right", GLFW.GLFW_KEY_RIGHT, cat);
		keyUp = reg("key.copywand.up", GLFW.GLFW_KEY_PAGE_UP, cat);
		keyDown = reg("key.copywand.down", GLFW.GLFW_KEY_PAGE_DOWN, cat);

		ClientPlayNetworking.registerGlobalReceiver(SyncPayload.TYPE,
				(payload, context) -> ClientState.update(payload));

		ClientTickEvents.END_CLIENT_TICK.register(CopyWandClient::onTick);
	}

	private static void onTick(Minecraft client) {
		LocalPlayer player = client.player;
		if (player == null || client.level == null) {
			lastSlot = -1;
			return;
		}
		boolean holding = player.getMainHandItem().is(CopyWandMod.WAND);
		boolean shift = player.isShiftKeyDown();

		// --- Shift + flèches : décaler la zone à coller ---
		Direction facing = player.getDirection();
		while (keyForward.consumeClick()) {
			if (holding && shift) move(facing.getStepX(), 0, facing.getStepZ());
		}
		while (keyBack.consumeClick()) {
			if (holding && shift) move(-facing.getStepX(), 0, -facing.getStepZ());
		}
		while (keyLeft.consumeClick()) {
			Direction d = facing.getCounterClockWise();
			if (holding && shift) move(d.getStepX(), 0, d.getStepZ());
		}
		while (keyRight.consumeClick()) {
			Direction d = facing.getClockWise();
			if (holding && shift) move(d.getStepX(), 0, d.getStepZ());
		}
		while (keyUp.consumeClick()) {
			if (holding && shift) move(0, 1, 0);
		}
		while (keyDown.consumeClick()) {
			if (holding && shift) move(0, -1, 0);
		}

		// --- Shift + molette : tourner (on annule le changement de slot) ---
		int slot = player.getInventory().getSelectedSlot();
		if (lastSlot != -1 && slot != lastSlot && lastHeldWand && shift) {
			int d = Math.floorMod(slot - lastSlot, 9);
			if (d == 1 || d == 8) {
				player.getInventory().setSelectedSlot(lastSlot);
				slot = lastSlot;
				ClientPlayNetworking.send(new ControlPayload(0, new BlockPos(d == 1 ? 1 : -1, 0, 0)));
			}
		}
		lastSlot = slot;
		lastHeldWand = player.getMainHandItem().is(CopyWandMod.WAND);

		// --- Aperçu de la zone (contour en particules) ---
		tickCounter++;
		if (tickCounter % 8 == 0 && lastHeldWand && ClientState.active()
				&& client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
			drawPreview(client.level, hit);
		}
	}

	private static void move(int x, int y, int z) {
		ClientPlayNetworking.send(new ControlPayload(1, new BlockPos(x, y, z)));
	}

	private static void drawPreview(ClientLevel level, BlockHitResult hit) {
		boolean odd = ClientState.rotation % 2 == 1;
		int dx = odd ? ClientState.size.getZ() : ClientState.size.getX();
		int dz = odd ? ClientState.size.getX() : ClientState.size.getZ();
		int dy = ClientState.size.getY();
		BlockPos base = hit.getBlockPos().relative(hit.getDirection()).offset(ClientState.offset);

		double x0 = base.getX(), y0 = base.getY(), z0 = base.getZ();
		double x1 = x0 + dx, y1 = y0 + dy, z1 = z0 + dz;
		ParticleOptions p = ParticleTypes.END_ROD;

		// 4 arêtes le long de X, 4 le long de Y, 4 le long de Z
		for (double y : new double[] {y0, y1}) {
			for (double z : new double[] {z0, z1}) {
				line(level, x0, y, z, x1, y, z, p);
			}
		}
		for (double x : new double[] {x0, x1}) {
			for (double z : new double[] {z0, z1}) {
				line(level, x, y0, z, x, y1, z, p);
			}
		}
		for (double x : new double[] {x0, x1}) {
			for (double y : new double[] {y0, y1}) {
				line(level, x, y, z0, x, y, z1, p);
			}
		}

		// Coin d'origine de la copie (pour voir l'orientation) : arête verticale en flammes
		double cx = (ClientState.rotation == 1 || ClientState.rotation == 2) ? x1 : x0;
		double cz = (ClientState.rotation == 2 || ClientState.rotation == 3) ? z1 : z0;
		line(level, cx, y0, cz, cx, y1, cz, ParticleTypes.FLAME);
	}

	private static void line(ClientLevel level, double ax, double ay, double az,
			double bx, double by, double bz, ParticleOptions p) {
		double len = Math.sqrt((bx - ax) * (bx - ax) + (by - ay) * (by - ay) + (bz - az) * (bz - az));
		int n = (int) Math.max(1, Math.min(24, Math.ceil(len)));
		for (int i = 0; i <= n; i++) {
			double t = i / (double) n;
			level.addParticle(p, ax + (bx - ax) * t, ay + (by - ay) * t, az + (bz - az) * t, 0, 0, 0);
		}
	}
}

package fr.copywand;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;

public class CopyWandMod implements ModInitializer {
	public static final String MOD_ID = "copywand";

	private static final ResourceKey<Item> WAND_KEY = ResourceKey.create(Registries.ITEM, id("copy_wand"));

	public static final Item WAND = Registry.register(BuiltInRegistries.ITEM, WAND_KEY,
			new Item(new Item.Properties().setId(WAND_KEY).stacksTo(1)));

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
				.register(tab -> tab.accept(WAND));

		PayloadTypeRegistry.clientboundPlay().register(SyncPayload.TYPE, SyncPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ControlPayload.TYPE, ControlPayload.CODEC);

		// Clic droit sur un bloc avec la baguette (s'exécute côté client ET serveur)
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			if (hand != InteractionHand.MAIN_HAND || !player.getMainHandItem().is(WAND)) {
				return InteractionResult.PASS;
			}
			if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer sp) {
				WandLogic.onUse(serverLevel, sp, hit);
			}
			return InteractionResult.SUCCESS;
		});

		// Clic gauche sur un bloc avec la baguette : ne casse pas le bloc
		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
			if (!player.getMainHandItem().is(WAND)) {
				return InteractionResult.PASS;
			}
			if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer sp) {
				WandLogic.onAttack(serverLevel, sp, pos);
			}
			return InteractionResult.FAIL;
		});

		// Rotation / décalage demandés par le client
		ServerPlayNetworking.registerGlobalReceiver(ControlPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			if (!player.getMainHandItem().is(WAND)) return;
			Clipboard.Session s = Clipboard.get(player);
			if (s.blocks == null) return;
			BlockPos d = payload.delta();
			if (payload.action() == 0) {
				s.rotation = Math.floorMod(s.rotation + Integer.signum(d.getX()), 4);
				player.sendSystemMessage(Component.literal("Rotation : " + (s.rotation * 90) + "°"));
			} else {
				int x = Math.max(-256, Math.min(256, s.offset.getX() + Math.max(-16, Math.min(16, d.getX()))));
				int y = Math.max(-256, Math.min(256, s.offset.getY() + Math.max(-16, Math.min(16, d.getY()))));
				int z = Math.max(-256, Math.min(256, s.offset.getZ() + Math.max(-16, Math.min(16, d.getZ()))));
				s.offset = new BlockPos(x, y, z);
				player.sendSystemMessage(Component.literal("Décalage : " + x + " " + y + " " + z));
			}
			Clipboard.sync(player, s);
		});
	}
}

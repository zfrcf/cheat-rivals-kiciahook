package fr.antoine.trollmenu.client;

import com.mojang.blaze3d.platform.InputConstants;

import fr.antoine.trollmenu.TrollNet;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.permissions.Permissions;

public class TrollMenuClient implements ClientModInitializer {
	public static KeyMapping OPEN_KEY;

	/** Dernier retour du serveur, affiché en bas du menu. */
	public static String lastFeedback = "";
	public static boolean lastFeedbackOk = true;
	public static long lastFeedbackTime = 0;

	/** Joueurs Bedrock (Geyser/Floodgate) : UUID dont la moitié haute vaut 0. */
	public static boolean isBedrock(java.util.UUID uuid) { return uuid != null && uuid.getMostSignificantBits() == 0L; }

	@Override
	public void onInitializeClient() {
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playC2S().register(TrollNet.Request.TYPE, TrollNet.Request.CODEC);
		net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry.playS2C().register(TrollNet.Feedback.TYPE, TrollNet.Feedback.CODEC);
		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("trollmenu", "main"));
		OPEN_KEY = KeyBindingHelper.registerKeyBinding(new KeyMapping("key.trollmenu.open", InputConstants.Type.KEYSYM, InputConstants.KEY_F10, category));

		ClientPlayNetworking.registerGlobalReceiver(TrollNet.Feedback.TYPE, (payload, context) -> {
			lastFeedback = payload.message();
			lastFeedbackOk = payload.ok();
			lastFeedbackTime = System.currentTimeMillis();
			Minecraft mc = context.client();
			if (!(mc.screen instanceof TrollScreen) && mc.player != null) {
				mc.player.displayClientMessage(Component.literal(payload.message()), true);
			}
		});

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (OPEN_KEY.consumeClick()) {
				if (mc.player == null || mc.screen != null) continue;
				if (!ClientPlayNetworking.canSend(TrollNet.Request.TYPE)) {
					mc.player.displayClientMessage(Component.literal("§cCe serveur n'a pas le mod Menu Troll."), true);
				} else if (!mc.player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
					mc.player.displayClientMessage(Component.literal("§cMenu troll réservé aux opérateurs du serveur."), true);
				} else {
					mc.setScreen(new TrollScreen());
				}
			}
		});
	}
}

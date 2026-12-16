package fr.antoine.trollmenu.client;

import com.mojang.blaze3d.platform.InputConstants;
import fr.antoine.trollmenu.TrollMenu;
import fr.antoine.trollmenu.TrollNet;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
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

	@Override
	public void onInitializeClient() {
		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(TrollMenu.MOD_ID, "main"));
		OPEN_KEY = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.trollmenu.open", InputConstants.Type.KEYBOARD, InputConstants.KEY_F10, category));

		ClientPlayNetworking.registerGlobalReceiver(TrollNet.Feedback.TYPE, (payload, context) -> {
			lastFeedback = payload.message();
			lastFeedbackOk = payload.ok();
			lastFeedbackTime = System.currentTimeMillis();
			Minecraft mc = context.client();
			if (!(mc.gui.screen() instanceof TrollScreen) && mc.player != null) {
				mc.player.sendOverlayMessage(Component.literal(payload.message()));
			}
		});

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (OPEN_KEY.consumeClick()) {
				if (mc.player == null || mc.gui.screen() != null) continue;
				if (!ClientPlayNetworking.canSend(TrollNet.Request.TYPE)) {
					mc.player.sendOverlayMessage(Component.literal("§cCe serveur n'a pas le mod Menu Troll."));
				} else if (!mc.player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
					mc.player.sendOverlayMessage(Component.literal("§cMenu troll réservé aux opérateurs du serveur."));
				} else {
					mc.gui.setScreen(new TrollScreen());
				}
			}
		});
	}
}

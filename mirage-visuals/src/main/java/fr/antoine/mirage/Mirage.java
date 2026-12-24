package fr.antoine.mirage;

import com.mojang.blaze3d.platform.InputConstants;
import fr.antoine.mirage.gui.MenuMirage;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Mirage implements ClientModInitializer {
	public static final Logger LOG = LoggerFactory.getLogger("mirage");
	private static final KeyMapping.Category CATEGORIE = KeyMapping.Category.register(id("main"));
	public static KeyMapping MENU, PAIEMENT, SKELLY, RECETTE_AUTO, RECETTE_UNE, TP_AUTO, TP_UNE;

	public static Identifier id(String chemin) { return Identifier.fromNamespaceAndPath("mirage", chemin); }

	private static KeyMapping touche(String nom, int code) {
		return KeyBindingHelper.registerKeyBinding(new KeyMapping("key.mirage." + nom, InputConstants.Type.KEYSYM, code, CATEGORIE));
	}

	/** Solo, réseau local ou serveur à adresse privée : terrain de jeu personnel. */
	public static boolean terrainPrive() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.getSingleplayerServer() != null) return true;
		ServerData s = mc.getCurrentServer();
		if (s == null) return false;
		if (s.isLan()) return true;
		String h = s.ip.toLowerCase(java.util.Locale.ROOT);
		if (h.startsWith("[")) return h.startsWith("[::1]") || h.startsWith("[fe80") || h.startsWith("[fd");
		h = h.split(":")[0];
		return h.equals("localhost") || h.endsWith(".local") || h.matches("(127|10)\\.\\d+\\.\\d+\\.\\d+|192\\.168\\.\\d+\\.\\d+|172\\.(1[6-9]|2\\d|3[01])\\.\\d+\\.\\d+");
	}

	/** Un faux montant est affiché sur un serveur public : on le signale à l'écran. */
	public static boolean badgeRequis() {
		Cfg c = Cfg.c;
		return !terrainPrive() && (c.solde || c.paiement || c.recettes || c.stats || c.butin || c.skelly);
	}

	public static void info(String texte) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) mc.player.displayClientMessage(Component.literal(texte), true);
	}

	@Override
	public void onInitializeClient() {
		Cfg.charger();
		Schemas.preparerDossier();
		MENU = touche("menu", InputConstants.KEY_RSHIFT);
		PAIEMENT = touche("paiement", InputConstants.KEY_O);
		SKELLY = touche("skelly", InputConstants.UNKNOWN.getValue());
		RECETTE_AUTO = touche("recette_auto", InputConstants.KEY_K);
		RECETTE_UNE = touche("recette_une", InputConstants.KEY_J);
		TP_AUTO = touche("tp_auto", InputConstants.KEY_I);
		TP_UNE = touche("tp_une", InputConstants.KEY_U);

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (MENU.consumeClick()) if (mc.player != null && mc.screen == null) mc.setScreen(new MenuMirage());
			while (PAIEMENT.consumeClick()) { Cfg.c.paiement ^= true; Cfg.enregistrer(); info("Faux /pay : " + (Cfg.c.paiement ? "§aactivé" : "§ccoupé")); }
			while (SKELLY.consumeClick()) { Cfg.c.skelly ^= true; Cfg.enregistrer(); info("Faux spawners : " + (Cfg.c.skelly ? "§aactivés" : "§ccoupés")); }
			while (RECETTE_AUTO.consumeClick()) Simulation.basculerRecettes();
			while (RECETTE_UNE.consumeClick()) Simulation.recette();
			while (TP_AUTO.consumeClick()) Simulation.basculerTp();
			while (TP_UNE.consumeClick()) Simulation.demandeTp();
			if (mc.player == null || mc.level == null) return;
			Simulation.tick();
			Fantomes.tick(mc.player);
			Vol.tick(mc.player);
			Blocs.tick(mc.level);
		});
		ClientSendMessageEvents.ALLOW_COMMAND.register(Argent::commande);
		ClientChunkEvents.CHUNK_LOAD.register(Blocs::chunkCharge);
		ClientPlayConnectionEvents.JOIN.register((h, s, mc) -> toutOublier());
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(Mirage::toutOublier));
		HudElementRegistry.addLast(id("hud"), (g, delta) -> Hud.rendre(g));
	}

	private static void toutOublier() {
		Blocs.oublier();
		Fantomes.vider();
		Vol.oublier();
		Simulation.arreter();
		Apparences.vider();
		Argent.payes.clear();
	}
}

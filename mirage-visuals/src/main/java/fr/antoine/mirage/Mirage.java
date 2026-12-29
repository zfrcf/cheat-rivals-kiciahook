package fr.antoine.mirage;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import fr.antoine.mirage.gui.MenuMirage;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Mirage implements ClientModInitializer {
	public static final Logger LOG = LoggerFactory.getLogger("mirage");
	private static final KeyMapping.Category CATEGORIE = KeyMapping.Category.register(id("main"));
	public static KeyMapping MENU, PAIEMENT, SKELLY, RECETTE_AUTO, RECETTE_UNE, TP_AUTO, TP_UNE, BASE, SUIVANTE;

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
		// Les deux touches à droite du L : « M » et « ù » sur un clavier AZERTY.
		BASE = touche("base", InputConstants.KEY_SEMICOLON);
		SUIVANTE = touche("suivante", InputConstants.KEY_APOSTROPHE);

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (MENU.consumeClick()) if (mc.player != null && mc.screen == null) mc.setScreen(new MenuMirage());
			while (PAIEMENT.consumeClick()) { Cfg.c.paiement ^= true; Cfg.enregistrer(); info("Faux /pay : " + (Cfg.c.paiement ? "§aactivé" : "§ccoupé")); }
			while (SKELLY.consumeClick()) { Cfg.c.skelly ^= true; Cfg.enregistrer(); info("Faux spawners : " + (Cfg.c.skelly ? "§aactivés" : "§ccoupés")); }
			while (RECETTE_AUTO.consumeClick()) if (Cfg.c.recettes) Simulation.basculerRecettes();
			while (RECETTE_UNE.consumeClick()) Simulation.recette();
			while (TP_AUTO.consumeClick()) if (Cfg.c.tp) Simulation.basculerTp();
			while (TP_UNE.consumeClick()) Simulation.demandeTp();
			while (BASE.consumeClick()) if (mc.player != null && mc.level != null) Blocs.basculer();
			while (SUIVANTE.consumeClick()) if (mc.player != null && mc.level != null) Blocs.suivante();
			Cfg.tick();
			if (mc.player == null || mc.level == null) return;
			Simulation.tick();
			Stats.tick(mc.player);
			Fantomes.tick(mc.player);
			Vol.tick(mc.player);
			Blocs.tick(mc.level);
			Regear.tick();
			Decor.tick(mc.level, mc.player);
		});
		ClientSendMessageEvents.ALLOW_COMMAND.register(Argent::commande);
		ClientChunkEvents.CHUNK_LOAD.register(Blocs::chunkCharge);
		ClientPlayConnectionEvents.JOIN.register((h, s, mc) -> { toutOublier(); Simulation.plusTard(Schemas::prechauffer); });
		WorldRenderEvents.BEFORE_ENTITIES.register(Vague::rendre);
		ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((mc, monde) -> { Vol.oublier(); Corps.oublier(); Blocs.changerDeMonde(monde); });
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(Mirage::toutOublier));
		ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> Cfg.vidanger());
		AttackEntityCallback.EVENT.register((j, l, m, e, h) -> { Stats.attaque(e); return InteractionResult.PASS; });
		ClientLifecycleEvents.CLIENT_STARTED.register(Mirage::cederTouches);
		ClientCommandRegistrationCallback.EVENT.register((d, acces) -> d.register(ClientCommandManager.literal("mirage")
			.executes(x -> ouvrir(""))
			.then(ClientCommandManager.literal("menu").executes(x -> ouvrir("")))
			.then(ClientCommandManager.literal("stop").executes(x -> { toutCouper(); info("Mirage : §ctout est coupé§r, le jeu est normal."); return 1; }))
			.then(ClientCommandManager.literal("solde").executes(x -> ouvrir("solde")))
			.then(ClientCommandManager.literal("spawner").executes(x -> spawners(64))
				.then(ClientCommandManager.argument("nombre", IntegerArgumentType.integer(1, 100_000)).executes(x -> spawners(IntegerArgumentType.getInteger(x, "nombre")))))
			.then(ClientCommandManager.literal("voler").executes(x -> { Cfg.c.elytre = true; Cfg.enregistrer(); Vol.decoller(Minecraft.getInstance().player); return 1; }))
			.then(ClientCommandManager.literal("regear").executes(x -> { Regear.surPlace(); return 1; })
				.then(ClientCommandManager.literal("rendre").executes(x -> { Regear.rendre(); info("§aTon vrai inventaire est de nouveau affiché."); return 1; })))
			.then(ClientCommandManager.literal("base").executes(x -> ouvrir("schema"))
				.then(ClientCommandManager.literal("ici").executes(x -> Schemas.apparaitre(Cfg.c.fichier) ? 1 : 0))
				.then(ClientCommandManager.literal("suivante").executes(x -> { Blocs.suivante(); return 1; }))
				.then(ClientCommandManager.literal("entrer").executes(x -> Schemas.arriver(Cfg.c.fichier) ? 1 : 0))
				.then(ClientCommandManager.literal("sortir").executes(x -> { Corps.revenir(Minecraft.getInstance().player); return 1; }))
				.then(ClientCommandManager.literal("retirer").executes(x -> { Blocs.faireDisparaitre(); return 1; }))
				.then(ClientCommandManager.argument("nom", StringArgumentType.greedyString())
					.suggests((x, b) -> { for (String n : Schemas.fichiers()) { String s = n.replaceAll("\\.(schem|litematic|nbt)$", ""); if (s.toLowerCase(java.util.Locale.ROOT).contains(b.getRemainingLowerCase())) b.suggest(s); } return b.buildFuture(); })
					.executes(x -> base(StringArgumentType.getString(x, "nom")))))
			.then(ClientCommandManager.literal("paiements").executes(x -> { Simulation.basculerRecettes(); return 1; }))
			.then(ClientCommandManager.literal("tp").executes(x -> { Simulation.basculerTp(); return 1; }))));
		HudElementRegistry.addLast(id("hud"), (g, delta) -> Hud.rendre(g));
	}

	public static int spawners(int n) {
		Cfg.c.skelly = true;
		Cfg.enregistrer();
		boolean ok = Interactions.poserPile(Minecraft.getInstance().player, n);
		info(ok ? "§a" + n + " faux spawners posés. Clic droit pour ouvrir." : "§cPas de place devant toi.");
		return ok ? 1 : 0;
	}

	private static int base(String nom) {
		Minecraft mc = Minecraft.getInstance();
		String f = Schemas.fichiers().stream().filter(n -> n.equalsIgnoreCase(nom) || n.toLowerCase(java.util.Locale.ROOT).startsWith(nom.toLowerCase(java.util.Locale.ROOT) + ".")).findFirst().orElse(null);
		if (f == null) { info("§cBase inconnue : " + nom); return 0; }
		try {
			Cfg.c.schema = true;
			Cfg.c.fichier = f;
			int n = Schemas.poser(mc.level, mc.player, f, true);
			Cfg.enregistrer();
			info("§a" + Schemas.titre(f) + " : " + n + " blocs.");
			return 1;
		} catch (java.io.IOException e) { info("§cFichier illisible : " + e.getMessage()); return 0; }
	}

	/** Le chat se ferme juste après la commande : on ouvre le menu au tour suivant. */
	private static int ouvrir(String page) {
		Simulation.plusTard(() -> { if (!page.isEmpty()) MenuMirage.allerA(page); Minecraft.getInstance().setScreen(new MenuMirage()); });
		return 1;
	}

	/** Bouton panique : plus aucun effet du mod à l'écran. */
	public static void toutCouper() {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player != null) Vol.arreter(mc.player);
		Simulation.arreter();
		Fantomes.vider();
		Blocs.toutEnlever(mc.level);
		Cfg.c.toutCouper();
		Cfg.enregistrer();
	}

	/** Un raccourci par défaut déjà pris par un autre mod (Iris utilise O et K) lui est laissé. */
	private static void cederTouches(Minecraft mc) {
		boolean change = false;
		// La 1.1.0 retirait Maj droite à cause d'un raccourci Xaero sans conflit réel.
		if (Cfg.ancienne < 3 && MENU.isUnbound()) { MENU.setKey(MENU.getDefaultKey()); change = true; }
		if (Cfg.ancienne < 3) Cfg.enregistrer();
		for (KeyMapping k : new KeyMapping[]{PAIEMENT, RECETTE_AUTO, RECETTE_UNE, TP_AUTO, TP_UNE, BASE, SUIVANTE}) {
			if (k.isUnbound() || !k.isDefault()) continue;
			for (KeyMapping autre : mc.options.keyMappings) if (autre != k && !autre.isUnbound() && !autre.getName().startsWith("key.debug.") && autre.same(k)) {
				LOG.info("Touche {} déjà utilisée par {} : raccourci Mirage retiré", k.saveString(), autre.getName());
				k.setKey(InputConstants.UNKNOWN);
				change = true;
				break;
			}
		}
		if (change) { KeyMapping.resetMapping(); mc.options.save(); }
	}

	private static void toutOublier() {
		Blocs.oublierTout();
		Fantomes.vider();
		Vol.oublier();
		Corps.oublier();
		Simulation.arreter();
		Apparences.vider();
		Argent.payes.clear();
		Encheres.oublier();
		fr.antoine.mirage.gui.Marche.oublier();
	}
}

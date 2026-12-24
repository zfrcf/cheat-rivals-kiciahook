package fr.antoine.mirage.test;

import fr.antoine.mirage.Apparences;
import fr.antoine.mirage.Blocs;
import fr.antoine.mirage.Cfg;
import fr.antoine.mirage.Fantomes;
import fr.antoine.mirage.Mirage;
import fr.antoine.mirage.Simulation;
import fr.antoine.mirage.Schemas;
import fr.antoine.mirage.Vol;
import fr.antoine.mirage.gui.FauxCoffre;
import fr.antoine.mirage.gui.MenuMirage;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Parcours complet du mod en jeu, avec captures. Choix de la partie : -Dmirage.test=menu|jeu|serveur. */
public class TestMirage implements FabricClientGameTest {
	private interface Etape { void faire() throws Exception; }
	private final List<String> echecs = new ArrayList<>();
	private ClientGameTestContext x;

	private void etape(String nom, Etape e) {
		try { e.faire(); System.out.println("[MIRAGE-TEST] ok " + nom); }
		catch (Throwable t) { echecs.add(nom + " : " + t); System.out.println("[MIRAGE-TEST] ÉCHEC " + nom); t.printStackTrace(System.out); }
	}
	private void verifier(String quoi, Predicate<Minecraft> p) { if (!x.computeOnClient(p::test)) throw new AssertionError(quoi); }
	private void photo(String nom) { x.takeScreenshot(nom); }
	private void commande(String c) { x.runOnClient(mc -> mc.player.connection.sendCommand(c)); x.waitTicks(2); }
	/** Passe par l'écran de chat, comme un joueur. */
	private void taper(String t) {
		x.getInput().pressKey(o -> o.keyChat);
		x.waitTicks(2);
		x.getInput().typeChars(t);
		x.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN);
		x.waitTicks(4);
	}
	private void fermer() { x.setScreen(() -> null); x.waitTicks(2); }

	@Override public void runTest(ClientGameTestContext ctx) {
		x = ctx;
		x.runOnClient(mc -> { mc.options.guiScale().set(2); mc.options.hideGui = false; mc.options.renderDistance().set(6); mc.options.menuBackgroundBlurriness().set(0); });
		// Rendu logiciel lent : sans cela le serveur, toujours en retard, ne charge plus le terrain.
		x.getInput().resizeWindow(320, 240);
		etape("installation neuve : rien d'actif", () -> verifier("tout coupé", mc -> !Cfg.c.butin && !Cfg.c.solde && !Cfg.c.paiement && !Cfg.c.stats && !Cfg.c.skelly && Apparences.montrer(new ItemStack(Items.REDSTONE)).is(Items.REDSTONE)));
		toutActiver();
		String partie = System.getProperty("mirage.test", "jeu");
		if (partie.equals("serveur")) serveur();
		else try (TestSingleplayerContext m = x.worldBuilder().create()) {
			m.getClientWorld().waitForChunksRender();
			grand();
			if (partie.equals("menu")) francais();
			if (partie.equals("menu")) menu(); else jeu(m.getServer());
		}
		System.out.println("[MIRAGE-TEST] bilan : " + (echecs.isEmpty() ? "tout est bon" : echecs));
		if (!echecs.isEmpty()) throw new AssertionError(String.join("\n", echecs));
	}

	private void grand() { x.getInput().resizeWindow(1280, 760); x.waitTicks(3); }

	private void clic(double px, double py) { x.getInput().setCursorPos(px, py); x.waitTicks(2); x.getInput().pressMouse(0); x.waitTicks(3); }

	private void francais() {
		x.runOnClient(mc -> { mc.getLanguageManager().setSelected("fr_fr"); mc.options.languageCode = "fr_fr"; mc.getLanguageManager().onResourceManagerReload(mc.getResourceManager()); });
		x.waitTicks(3);
	}

	private void toutActiver() {
		x.runOnClient(mc -> { Cfg k = Cfg.c; k.butin = k.solde = k.paiement = k.majSolde = k.stats = k.skelly = k.elytre = k.schema = k.recettes = k.tp = true; Cfg.enregistrer(); });
	}

	private void menu() {
		etape("/mirage", () -> {
			taper("/mirage");
			x.waitTicks(4);
			verifier("menu ouvert par la commande", mc -> mc.screen instanceof MenuMirage);
			fermer();
			x.waitTicks(4);
			taper("/mirage stop");
			x.waitTicks(4);
			verifier("tout coupé par la commande", mc -> !Cfg.c.butin && !Cfg.c.stats && !Cfg.c.skelly);
			toutActiver();
			x.runOnClient(mc -> mc.setScreen(new MenuMirage()));
			x.waitTicks(3);
			clic(180, 318);
			verifier("tout coupé par le bouton", mc -> !Cfg.c.butin && !Cfg.c.stats && !Cfg.c.skelly);
			photo("tout_coupe");
			fermer();
			toutActiver();
		});
		etape("temps de calcul", () -> x.runOnClient(mc -> {
			ItemStack p = new ItemStack(Items.REDSTONE, 64);
			for (int k = 0; k < 3; k++) {
				long t = System.nanoTime();
				for (int i = 0; i < 200_000; i++) Apparences.montrer(p);
				System.out.println("[MIRAGE-TEST] remplacement d'objet : " + (System.nanoTime() - t) / 200_000 + " ns");
			}
		}));
		etape("ouverture au clavier", () -> {
			x.getInput().pressKey(Mirage.MENU);
			x.waitTicks(15);
			verifier("menu ouvert", mc -> mc.screen instanceof MenuMirage);
			photo("menu_butin");
		});
		etape("souris et clavier", () -> {
			clic(657, 416);
			verifier("module activé au clic", mc -> Cfg.c.media);
			clic(657, 416);
			verifier("module coupé au clic", mc -> !Cfg.c.media);
			clic(400, 118); // carte « Faux butin »
			clic(960, 144); x.getInput().typeChars("cobblestone"); x.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN);
			clic(960, 209); x.getInput().typeChars("beacon"); x.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN);
			clic(960, 274); x.getInput().typeChars("2.5M");
			photo("saisie");
			clic(864, 317);
			verifier("échange ajouté", mc -> Cfg.c.echanges.stream().anyMatch(e -> e.de.equals("minecraft:cobblestone") && e.vers.equals("minecraft:beacon") && e.prix == 2.5e6));
			photo("ajoute");
			clic(180, 116); x.getInput().typeChars("vol");
			x.waitTicks(3);
			photo("recherche");
			for (int i = 0; i < 3; i++) x.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_BACKSPACE);
			x.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN);
			x.waitTicks(2);
		});
		for (String p : List.of("solde", "paiement", "maj", "stats", "media", "skelly", "elytre", "schema", "retouche", "commandes", "recettes", "tp", "reglages", "avatar", "theme"))
			etape("page " + p, () -> { x.runOnClient(mc -> MenuMirage.allerA(p)); x.waitTicks(6); photo("menu_" + p); });
		etape("bas de la page stats", () -> {
			x.runOnClient(mc -> { MenuMirage.allerA("stats"); for (int i = 0; i < 4; i++) Simulation.recette(); fr.antoine.mirage.Argent.payer("LoupTest", 5e6); });
			x.getInput().setCursorPos(1000, 500);
			x.waitTicks(2);
			for (int i = 0; i < 30; i++) x.getInput().scroll(-1);
			x.waitTicks(4);
			photo("stats_bas");
		});
		for (String t : List.of("quartz", "bulle", "cerisier", "aurore", "perle"))
			etape("thème " + t, () -> { x.runOnClient(mc -> { Cfg.c.theme = t; MenuMirage.allerA("solde"); }); x.waitTicks(4); photo("theme_" + t); });
		etape("mode larp", () -> {
			x.runOnClient(mc -> { Cfg.c.theme = "or"; Cfg.c.modeLarp = true; Cfg.c.chapeau = "couronne"; Cfg.c.aura = "theme"; MenuMirage.allerA("avatar"); });
			x.waitTicks(6);
			photo("avatar_larp");
			x.runOnClient(mc -> { Cfg.c.modeLarp = false; Cfg.c.chapeau = "dragon"; Cfg.c.animation = "danse"; });
			x.waitTicks(6);
			photo("avatar_dragon");
		});
		etape("petites et grandes échelles", () -> {
			for (int s : new int[]{1, 3}) {
				x.runOnClient(mc -> { mc.options.guiScale().set(s); mc.resizeDisplay(); MenuMirage.allerA("butin"); });
				x.waitTicks(6);
				photo("echelle_" + s);
			}
			x.runOnClient(mc -> { mc.options.guiScale().set(2); mc.resizeDisplay(); });
		});
		etape("fermeture", () -> { x.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE); x.waitTicks(3); verifier("menu fermé", mc -> mc.screen == null); });
	}

	private void preparer(TestServerContext s) {
		s.runCommand("gamemode survival @a");
		s.runCommand("time set 6000");
		s.runCommand("give @a minecraft:diamond 5");
		s.runCommand("give @a minecraft:redstone 64");
		s.runCommand("give @a minecraft:spruce_log 64");
		s.runCommand("give @a minecraft:sand 3");
		s.runCommand("give @a minecraft:firework_rocket 16");
		s.runCommand("item replace entity @a armor.chest with minecraft:copper_chestplate");
		s.runCommand("tp @a 0.5 -60 0.5 0 35");
		x.waitTicks(20);
	}

	private void jeu(TestServerContext s) {
		preparer(s);
		etape("tableau et objets", () -> {
			photo("jeu_hud");
			verifier("diamant vu en netherite", mc -> Apparences.montrer(new ItemStack(Items.DIAMOND)).is(Items.NETHERITE_INGOT));
			verifier("plastron vu en elytra", mc -> Apparences.montrer(mc.player.getInventory().getItem(38)).is(Items.ELYTRA));
		});
		etape("inventaire et infobulle", () -> {
			x.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
			x.waitTicks(4);
			x.getInput().setCursorPos(640 + (8 + 8 - 88) * 2, 380 + (142 + 8 - 83) * 2);
			x.waitTicks(4);
			photo("jeu_inventaire");
			fermer();
		});
		etape("troisième personne", () -> {
			x.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
			x.waitTicks(6);
			photo("jeu_dos");
			x.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
		});
		etape("commandes d'argent", () -> {
			double avant = x.computeOnClient(mc -> Cfg.c.montant);
			taper("/bal");
			taper("/pay LoupTest 1.5B");
			taper("/bal LoupTest");
			taper("/pay LoupTest abc");
			x.waitTicks(4);
			photo("jeu_argent");
			double apres = x.computeOnClient(mc -> Cfg.c.montant);
			if (Math.abs(avant - apres - 1.53e9) > 1) throw new AssertionError("solde attendu -1,53 G, obtenu " + (avant - apres));
		});
		etape("pluies", () -> {
			x.runOnClient(mc -> { for (int i = 0; i < 4; i++) Simulation.recette(); Simulation.demandeTp(); Simulation.demandeTp(); });
			x.waitTicks(3);
			photo("jeu_pluies");
			x.getInput().pressKey(Mirage.RECETTE_AUTO);
			x.waitTicks(3);
			verifier("pluie lancée au clavier", mc -> Simulation.recettesActives());
			x.getInput().pressKey(Mirage.RECETTE_AUTO);
			x.waitTicks(3);
			verifier("pluie arrêtée", mc -> !Simulation.recettesActives());
		});
		etape("/stats", () -> { taper("/stats"); x.waitTicks(3); verifier("écran stats", mc -> mc.screen instanceof FauxCoffre); photo("jeu_stats"); fermer(); });
		etape("/sell", () -> {
			taper("/sell");
			x.waitTicks(3);
			verifier("écran vente", mc -> mc.screen instanceof FauxCoffre);
			double avant = x.computeOnClient(mc -> Cfg.c.montant);
			x.runOnClient(mc -> {
				var m = ((FauxCoffre) mc.screen).getMenu();
				System.out.println("[MIRAGE-TEST] cases du coffre de vente : " + m.slots.size());
			});
			photo("jeu_vente");
			// Maj + clic sur la première case de la barre rapide
			x.getInput().setCursorPos(caseX(0), caseY(0));
			x.waitTicks(2);
			x.getInput().holdShift();
			x.getInput().pressMouse(0);
			x.getInput().releaseShift();
			x.waitTicks(3);
			photo("jeu_vente_remplie");
			x.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
			x.waitTicks(12);
			x.waitTicks(3);
			photo("jeu_vente_finie");
			double apres = x.computeOnClient(mc -> Cfg.c.montant);
			System.out.println("[MIRAGE-TEST] vente : +" + (apres - avant));
			if (apres - avant < 1e6) throw new AssertionError("la vente n'a rien rapporté");
			int reel = x.computeOnClient(mc -> mc.player.getInventory().getItem(0).getCount());
			if (reel != 5) throw new AssertionError("les vrais diamants ont bougé : " + reel);
		});
		etape("stats vivantes", () -> {
			x.runOnClient(mc -> { Cfg.c.morts = "1411"; fr.antoine.mirage.Stats.profil(2); fr.antoine.mirage.Argent.crediter(250e6); });
			x.waitTicks(4);
			photo("stats_gain");
			s.runCommand("gamerule minecraft:immediate_respawn true");
			s.runCommand("gamerule minecraft:keep_inventory true");
			s.runCommand("kill @a");
			x.waitTicks(20);
			x.runOnClient(mc -> { if (mc.player.isDeadOrDying()) mc.player.respawn(); });
			x.waitTicks(20);
			verifier("une mort de plus", mc -> Cfg.c.morts.equals("1412"));
			fermer();
			x.runOnClient(mc -> { Cfg.c.tailleStats = 1.5; Cfg.c.hauteurStats = .3; Cfg.c.sEquipe = true; });
			x.waitTicks(3);
			photo("stats_grandes");
			x.runOnClient(mc -> { Cfg.c.tailleStats = 1; Cfg.c.hauteurStats = .5; Cfg.c.sEquipe = false; });
		});
		etape("spawner", () -> {
			x.runOnClient(mc -> { mc.player.getInventory().setSelectedSlot(2); });
			s.runCommand("tp @a 0.5 -60 0.5 0 45");
			x.waitTicks(6);
			photo("spawner_en_main");
			x.getInput().pressMouse(1);
			x.waitTicks(10);
			BlockPos p = x.computeOnClient(mc -> { for (BlockPos q : BlockPos.betweenClosed(-3, -61, -3, 3, -58, 4)) if (Blocs.pile(q) != null) return q.immutable(); return null; });
			if (p == null) throw new AssertionError("aucun spawner posé");
			verifier("spawner affiché", mc -> mc.level.getBlockState(p).is(Blocks.SPAWNER));
			String vrai = s.computeOnServer(sv -> sv.overworld().getBlockState(p).toString());
			System.out.println("[MIRAGE-TEST] bloc réel : " + vrai);
			for (int i = 0; i < 3; i++) { x.getInput().pressMouse(1); x.waitTicks(6); }
			photo("spawner_pose");
			verifier("pile de 4", mc -> Blocs.pile(p).nombre == 4);
			x.runOnClient(mc -> { Blocs.pile(p).nombre = 128; Blocs.pile(p).dernier -= 600_000; mc.player.getInventory().setSelectedSlot(8); });
			x.waitTicks(3);
			x.getInput().pressMouse(1);
			x.waitTicks(6);
			verifier("écran spawners", mc -> mc.screen instanceof FauxCoffre);
			photo("spawner_ecran");
			fermer();
			// Casser le faux spawner rend bien le vrai bloc
			x.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(8));
			x.getInput().holdMouseFor(0, 80);
			x.waitTicks(10);
			photo("spawner_casse");
			verifier("spawner retiré", mc -> Blocs.pile(p) == null);
		});
		etape("fausse base", () -> {
			s.runCommand("tp @a 0.5 -60 30.5 0 -10");
			x.waitTicks(4);
			x.runOnClient(mc -> Blocs.placer(Schemas.charger(mc.level, "palais_amethyste.schem", new BlockPos(0, -60, 40))));
			x.waitTicks(40);
			System.out.println("[MIRAGE-TEST] blocs du schéma : " + x.computeOnClient(mc -> Blocs.nombreSchema()));
			photo("base_posee");
			s.runCommand("tp @a 28 -30 -4 35 28");
			s.runCommand("gamemode spectator @a");
			x.waitTicks(20);
			photo("base_haut");
			boolean air = s.computeOnServer(sv -> { for (BlockPos q : BlockPos.betweenClosed(-22, -60, 19, 22, -34, 61)) if (!sv.overworld().getBlockState(q).isAir()) return false; return true; });
			if (!air) throw new AssertionError("le serveur a reçu des blocs");
			x.runOnClient(mc -> Blocs.enleverSchema(mc.level));
			x.waitTicks(10);
			photo("base_retiree");
			verifier("base retirée", mc -> { for (BlockPos q : BlockPos.betweenClosed(-22, -60, 19, 22, -34, 61)) if (!mc.level.getBlockState(q).isAir()) return false; return true; });
			s.runCommand("gamemode survival @a");
		});
		vol(s, true);
	}

	private double caseX(int colonne) { return 640 + (8 + 8 + 18 * colonne - 88) * 2; }
	private double caseY(int ligneDuBas) { return 380 + hauteur() / 2.0 * 2 - 24 * 2 + 8 * 2; }
	private int hauteur() { return x.computeOnClient(mc -> 114 + ((FauxCoffre) mc.screen).getMenu().getRowCount() * 18); }

	private void vol(TestServerContext s, boolean solo) {
		etape("vol", () -> {
			s.runCommand("tp @a 0.5 -60 0.5 180 -25");
			x.waitTicks(20);
			int rang = x.computeOnClient(mc -> { for (int i = 0; i < 9; i++) if (mc.player.getInventory().getItem(i).is(Items.FIREWORK_ROCKET)) return i; return -1; });
			x.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(rang));
			Vec3 depart = x.computeOnClient(mc -> mc.player.position());
			x.getInput().holdKeyFor(o -> o.keyJump, 2);
			x.waitTicks(5);
			x.getInput().holdKeyFor(o -> o.keyJump, 2);
			x.waitTicks(1);
			verifier("vol démarré", mc -> Vol.actif());
			x.getInput().pressMouse(1);
			x.waitTicks(8);
			x.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
			x.waitTicks(6);
			photo("vol_" + (solo ? "solo" : "serveur"));
			double haut = x.computeOnClient(mc -> mc.player.getY()) - depart.y;
			System.out.println("[MIRAGE-TEST] altitude gagnée : " + haut);
			if (haut < 5) throw new AssertionError("la fusée ne pousse pas : " + haut);
			x.runOnClient(mc -> mc.player.setXRot(20));
			for (int i = 0; i < 12 && x.computeOnClient(mc -> Vol.actif()); i++) {
				x.waitTicks(20);
				if (!solo) {
					Vec3 reel = s.computeOnServer(sv -> sv.getPlayerList().getPlayers().get(0).position());
					if (reel.distanceTo(depart) > .6) throw new AssertionError("le corps réel a bougé : " + reel);
				}
			}
			verifier("vol terminé", mc -> !Vol.actif());
			x.waitTicks(10);
			verifier("toujours connecté et en vie", mc -> mc.player != null && mc.player.isAlive() && mc.player.getHealth() > 19);
			Vec3 fin = x.computeOnClient(mc -> mc.player.position());
			System.out.println("[MIRAGE-TEST] départ " + depart + " arrivée " + fin);
			if (!solo && fin.distanceTo(depart) > .6) throw new AssertionError("pas de retour au départ : " + fin);
			x.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
		});
	}

	private final List<String> recues = new java.util.concurrent.CopyOnWriteArrayList<>();

	/** Un serveur avec une vraie économie : /pay et /bal existent et notent ce qu'ils reçoivent. */
	private void commandesServeur(TestServerContext s) {
		s.runOnServer(sv -> {
			var mot = com.mojang.brigadier.arguments.StringArgumentType.greedyString();
			for (String n : List.of("pay", "bal")) sv.getCommands().getDispatcher().register(net.minecraft.commands.Commands.literal(n).then(net.minecraft.commands.Commands.argument("a", mot).executes(c -> {
				recues.add(c.getInput());
				if (n.equals("bal")) c.getSource().sendSystemMessage(net.minecraft.network.chat.Component.literal("LoupTest has $1M"));
				return 1;
			})));
			sv.getPlayerList().getPlayers().forEach(sv.getCommands()::sendCommands);
		});
		x.waitTicks(10);
	}

	private void economie(TestServerContext s) {
		etape("économie du serveur", () -> {
			recues.clear();
			taper("/pay LoupTest 5M");
			taper("/bal");
			if (!recues.isEmpty()) throw new AssertionError("envoyé au serveur : " + recues);
			taper("/bal LoupTest");
			x.waitTicks(8);
			photo("serveur_bal");
			if (recues.size() != 1) throw new AssertionError("/bal Joueur doit interroger le serveur : " + recues);
			verifier("solde complété", mc -> ((fr.antoine.mirage.test.mixin.ChatAcces) mc.gui.getChat()).mirage$messages().stream().anyMatch(m -> m.content().getString().contains("LoupTest has $6M")));
			x.runOnClient(mc -> Cfg.c.paiement = false);
			taper("/pay LoupTest 5M");
			x.waitTicks(6);
			if (recues.size() != 1) throw new AssertionError("vrai /pay parti sans confirmation : " + recues);
			photo("serveur_alerte");
			taper("/pay LoupTest 5M");
			x.waitTicks(6);
			if (recues.size() != 2) throw new AssertionError("vrai /pay confirmé non envoyé : " + recues);
			x.runOnClient(mc -> Cfg.c.paiement = true);
		});
		etape("faux média", () -> {
			x.runOnClient(mc -> { Cfg.c.media = true; Cfg.c.pseudoMedia = "StarMirage"; Cfg.c.badge = "MEDIA"; });
			taper("salut tout le monde");
			x.waitTicks(6);
			x.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
			x.getInput().holdKey(o -> o.keyPlayerList);
			x.waitTicks(6);
			photo("serveur_media");
			x.getInput().releaseKey(o -> o.keyPlayerList);
			x.runOnClient(mc -> { mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); Cfg.c.media = false; });
		});
		etape("serveur public", () -> {
			String ip = x.computeOnClient(mc -> { String a = mc.getCurrentServer().ip; mc.getCurrentServer().ip = "play.exemple.net"; return a; });
			verifier("badge requis", mc -> Mirage.badgeRequis());
			x.getInput().holdKeyFor(o -> o.keyJump, 2);
			x.waitTicks(5);
			x.getInput().holdKeyFor(o -> o.keyJump, 2);
			x.waitTicks(2);
			verifier("vol refusé", mc -> !Vol.actif());
			photo("serveur_public");
			x.runOnClient(mc -> mc.getCurrentServer().ip = ip);
		});
	}

	private void serveur() {
		java.util.Properties p = new java.util.Properties();
		p.setProperty("level-type", "minecraft:flat");
		p.setProperty("allow-flight", "false");
		p.setProperty("spawn-protection", "0");
		try (TestDedicatedServerContext s = x.worldBuilder().createServer(p); TestServerConnection c = s.connect()) {
			c.getClientWorld().waitForChunksRender();
			grand();
			commandesServeur(s);
			preparer(s);
			etape("terrain privé", () -> { verifier("127.0.0.1 = privé", mc -> Mirage.terrainPrive() && !Mirage.badgeRequis()); photo("serveur_hud"); });
			vol(s, false);
			economie(s);
			etape("spawner sur serveur", () -> {
				x.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(2));
				s.runCommand("tp @a 0.5 -60 0.5 0 45");
				x.waitTicks(10);
				x.getInput().pressMouse(1);
				x.waitTicks(20);
				verifier("spawner encore là après la réponse du serveur", mc -> { for (BlockPos q : BlockPos.betweenClosed(-3, -61, -3, 3, -58, 4)) if (Blocs.pile(q) != null && mc.level.getBlockState(q).is(Blocks.SPAWNER)) return true; return false; });
				photo("serveur_spawner");
			});
		}
	}
}

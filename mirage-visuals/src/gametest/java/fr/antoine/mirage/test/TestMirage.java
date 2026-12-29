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
import net.minecraft.client.gui.screens.Screen;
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

	/** Pour ne rejouer que quelques étapes : -Petapes=<expression régulière>. */
	private static final String ETAPES = System.getProperty("mirage.etapes", "");

	private void etape(String nom, Etape e) {
		if (!ETAPES.isEmpty() && !nom.matches(ETAPES)) return;
		try { e.faire(); System.out.println("[MIRAGE-TEST] ok " + nom); }
		catch (Throwable t) { echecs.add(nom + " : " + t); System.out.println("[MIRAGE-TEST] ÉCHEC " + nom); t.printStackTrace(System.out); try { fermer(); } catch (Throwable u) { System.out.println("[MIRAGE-TEST] écran non fermé"); } }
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
		cobayes(true);
		toutActiver();
		String partie = System.getProperty("mirage.test", "jeu");
		if (partie.equals("serveur")) serveur();
		else if (partie.equals("base")) base();
		else try (TestSingleplayerContext m = x.worldBuilder().adjustSettings(TestMirage::sol).create()) {
			m.getClientWorld().waitForChunksRender();
			grand();
			if (partie.equals("menu")) francais();
			if (partie.equals("menu")) menu(); else if (partie.equals("galerie")) galerie(m.getServer()); else if (partie.equals("vague")) vague(m.getServer()); else if (partie.equals("apercus")) apercus(m.getServer()); else if (partie.equals("film")) film(m.getServer()); else jeu(m.getServer());
		}
		cobayes(false);
		System.out.println("[MIRAGE-TEST] bilan : " + (echecs.isEmpty() ? "tout est bon" : echecs));
		if (!echecs.isEmpty()) throw new AssertionError(String.join("\n", echecs));
	}

	/** Petites bases figées : les parcours de collision ne dépendent pas des constructions livrées. */
	private static final List<String> COBAYES = List.of("t_bunker.schem", "t_villa_moderne.schem", "t_base_copper.schem", "t_salle_de_stockage.schem", "t_palais_amethyste.schem");

	private static void cobayes(boolean installer) {
		try {
			java.nio.file.Files.createDirectories(Schemas.DOSSIER);
			for (String b : COBAYES) {
				if (installer) try (var f = TestMirage.class.getResourceAsStream("/essais/" + b)) { java.nio.file.Files.copy(f, Schemas.DOSSIER.resolve(b), java.nio.file.StandardCopyOption.REPLACE_EXISTING); }
				else java.nio.file.Files.deleteIfExists(Schemas.DOSSIER.resolve(b));
			}
		} catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
	}

	private void grand() { x.getInput().resizeWindow(1280, 760); x.waitTicks(3); }

	private void clic(double px, double py) { x.getInput().setCursorPos(px, py); x.waitTicks(2); x.getInput().pressMouse(0); x.waitTicks(3); }

	private void francais() {
		x.runOnClient(mc -> { mc.getLanguageManager().setSelected("fr_fr"); mc.options.languageCode = "fr_fr"; mc.getLanguageManager().onResourceManagerReload(mc.getResourceManager()); });
		x.waitTicks(3);
	}

	private void toutActiver() {
		x.runOnClient(mc -> { Cfg k = Cfg.c; k.butin = k.solde = k.paiement = k.majSolde = k.stats = k.skelly = k.elytre = k.schema = k.recettes = k.tp = true; k.vague = false; Cfg.enregistrer(); });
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
			clic(828, 194);
			verifier("pack ajouté", mc -> Cfg.c.echanges.stream().anyMatch(e -> e.vers.equals("minecraft:diamond_block")));
			x.runOnClient(mc -> Cfg.c.echanges.removeIf(e -> !List.of("minecraft:copper_chestplate", "minecraft:diamond", "minecraft:redstone", "minecraft:sand").contains(e.de)));
			x.waitTicks(3);
			clic(960, 259); x.getInput().typeChars("cobblestone"); x.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN);
			clic(960, 324); x.getInput().typeChars("beacon"); x.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN);
			clic(960, 389); x.getInput().typeChars("2.5M");
			photo("saisie");
			clic(864, 432);
			verifier("échange ajouté", mc -> Cfg.c.echanges.stream().anyMatch(e -> e.de.equals("minecraft:cobblestone") && e.vers.equals("minecraft:beacon") && e.prix == 2.5e6));
			photo("ajoute");
			clic(180, 116); x.getInput().typeChars("vol");
			x.waitTicks(3);
			photo("recherche");
			for (int i = 0; i < 3; i++) x.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_BACKSPACE);
			x.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN);
			x.waitTicks(2);
		});
		for (String p : List.of("solde", "paiement", "maj", "stats", "media", "skelly", "elytre", "schema", "regear", "retouche", "commandes", "recettes", "tp", "reglages", "avatar", "theme"))
			etape("page " + p, () -> { x.runOnClient(mc -> MenuMirage.allerA(p)); x.waitTicks(6); photo("menu_" + p); });
		etape("une image par base", () -> {
			String sans = x.computeOnClient(mc -> Schemas.fichiers().stream().filter(f -> Schemas.rubrique(f) != 3 && mc.getResourceManager().getResource(Mirage.id("textures/apercu/" + f.replaceAll("[.](schem|litematic)$", "") + ".png")).isEmpty()).toList().toString());
			if (!sans.equals("[]")) throw new AssertionError("sans image : " + sans);
			String createur = x.computeOnClient(mc -> Schemas.fichiers().stream().filter(f -> Schemas.rubrique(f) == 2).findFirst().orElse(""));
			if (createur.isEmpty()) return;
			String avant = x.computeOnClient(mc -> { String f = Cfg.c.fichier; Cfg.c.fichier = createur; MenuMirage.allerA("schema"); return f; });
			x.waitTicks(6);
			photo("menu_createur");
			x.runOnClient(mc -> Cfg.c.fichier = avant);
		});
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
			x.runOnClient(mc -> { fr.antoine.mirage.Stats.profil(2); Cfg.c.morts = "1411"; fr.antoine.mirage.Argent.crediter(250e6); });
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
		etape("effets en un clic", () -> {
			s.runCommand("tp @a 0.5 -60 0.5 0 0");
			x.waitTicks(6);
			essayer("skelly");
			verifier("64 spawners posés", mc -> { for (BlockPos q : BlockPos.betweenClosed(-4, -62, -4, 4, -57, 5)) if (Blocs.pile(q) != null && Blocs.pile(q).nombre == 64) return true; return false; });
			photo("clic_spawners");
			x.runOnClient(mc -> Blocs.toutEnlever(mc.level));
			essayer("solde");
			verifier("/bal affiché", mc -> ((fr.antoine.mirage.test.mixin.ChatAcces) mc.gui.getChat()).mirage$messages().getFirst().content().getString().startsWith("Tu as $"));
			x.runOnClient(mc -> { mc.setScreen(new MenuMirage()); MenuMirage.allerA("butin"); });
			x.waitTicks(4);
			clic(960, 125);
			fermer();
			verifier("faux objets donnés", mc -> { int n = 0; for (int i = 0; i < 36; i++) if (Fantomes.a(i)) n++; return n >= 3; });
			x.runOnClient(mc -> Fantomes.vider());
			s.runCommand("item replace entity @a armor.chest with air");
			x.waitTicks(4);
			essayer("elytre");
			x.waitTicks(10);
			verifier("pas de vol sans plastron en cuivre", mc -> !Vol.actif() && mc.player.getY() < -59.9);
			s.runCommand("item replace entity @a armor.chest with minecraft:iron_chestplate");
			x.waitTicks(4);
			essayer("elytre");
			x.waitTicks(10);
			verifier("pas de vol avec un autre plastron", mc -> !Vol.actif() && mc.player.getY() < -59.9);
			s.runCommand("item replace entity @a armor.chest with minecraft:copper_chestplate");
			x.waitTicks(4);
			x.runOnClient(mc -> { Cfg.c.butin = false; Cfg.enregistrer(); });
			verifier("apparence des élytres sans le faux butin", mc -> Apparences.montrer(mc.player.getInventory().getItem(38)).is(Items.ELYTRA) && !Apparences.montrer(new ItemStack(Items.IRON_CHESTPLATE)).is(Items.ELYTRA));
			x.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
			x.waitTicks(4);
			x.getInput().setCursorPos(640 + (8 + 8 - 88) * 2, 380 + (26 + 8 - 83) * 2);
			x.waitTicks(4);
			photo("plastron_elytres");
			fermer();
			essayer("elytre");
			x.waitTicks(10);
			x.runOnClient(mc -> { Cfg.c.butin = true; Cfg.enregistrer(); });
			verifier("décollage avec le plastron en cuivre", mc -> Vol.actif() && mc.player.getY() > -58);
			x.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
			x.waitTicks(4);
			photo("clic_vol");
			x.runOnClient(mc -> { Vol.arreter(mc.player); mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); });
			s.runCommand("item replace entity @a armor.chest with minecraft:copper_chestplate");
			s.runCommand("tp @a 0.5 -60 0.5 0 45");
			x.waitTicks(20);
		});
		etape("nouveautés des modules", () -> {
			x.runOnClient(mc -> { Fantomes.vider(); Cfg.c.commandes = true; Cfg.c.soldes.put("louptest", 2.5e9); Cfg.enregistrer(); fr.antoine.mirage.Argent.payes.clear(); });
			taper("/bal LoupTest");
			verifier("solde choisi", mc -> dernier(mc).equals("LoupTest a $ 2.5B"));
			taper("/baltop");
			photo("module_baltop");
			verifier("classement", mc -> dernier(mc).startsWith("#"));
			taper("/stats LoupTest");
			x.waitTicks(3);
			verifier("stats d'un autre", mc -> mc.screen instanceof FauxCoffre f && f.getTitle().getString().equals("Stats de LoupTest"));
			fermer();
			taper("/order");
			x.waitTicks(3);
			photo("module_ordres");
			var voulu = x.computeOnClient(mc -> ((FauxCoffre) mc.screen).getMenu().getSlot(0).getItem().getItem());
			x.runOnClient(mc -> Fantomes.mettre(mc.player.getInventory(), 8, new ItemStack(voulu, 1)));
			double avant = x.computeOnClient(mc -> Cfg.c.montant);
			x.getInput().setCursorPos(640 + (8 + 8 - 88) * 2, 380 - hauteur() + (18 + 8) * 2);
			x.waitTicks(2);
			x.getInput().pressMouse(0);
			x.waitTicks(4);
			verifier("ordre livré", mc -> Cfg.c.montant > avant && dernier(mc).startsWith("Tu as livré"));
			fermer();
			x.runOnClient(mc -> { Cfg.c.commandes = false; Cfg.c.typeSkelly = "blaze"; mc.player.setXRot(20); });
			s.runCommand("tp @a 0.5 -60 0.5 0 20");
			x.waitTicks(6);
			x.runOnClient(mc -> Mirage.spawners(256));
			x.waitTicks(4);
			BlockPos q = x.computeOnClient(mc -> { for (BlockPos a : BlockPos.betweenClosed(-4, -62, -4, 4, -57, 5)) if (Blocs.pile(a) != null) return a.immutable(); return null; });
			regarder(q);
			x.runOnClient(mc -> { Blocs.pile(q).dernier -= 600_000; mc.player.getInventory().setSelectedSlot(7); });
			x.getInput().pressMouse(1);
			x.waitTicks(5);
			verifier("spawner blaze", mc -> mc.screen instanceof FauxCoffre f && f.getTitle().getString().equals("256 SPAWNERS BLAZE") && f.getMenu().getSlot(0).getItem().is(Items.BLAZE_ROD));
			photo("module_blaze");
			fermer();
			x.runOnClient(mc -> { Cfg.c.typeSkelly = "squelette"; Blocs.toutEnlever(mc.level); mc.player.getInventory().setSelectedSlot(0); mc.setScreen(new MenuMirage()); MenuMirage.allerA("retouche"); });
			x.waitTicks(4);
			clic(1174, 294);
			clic(960, 380);
			photo("module_retouche");
			fermer();
			verifier("enchantements", mc -> Fantomes.a(0));
			x.runOnClient(mc -> { Fantomes.vider(); Cfg.c.soldes.clear(); });
			x.waitTicks(3);
		});
		etape("prix sous le nom des faux objets", () -> {
			x.runOnClient(mc -> { Fantomes.vider(); Cfg.c.butin = true; Fantomes.mettre(mc.player.getInventory(), 4, new ItemStack(Items.TOTEM_OF_UNDYING)); Fantomes.mettre(mc.player.getInventory(), 5, fr.antoine.mirage.Kits.shulker(Items.PURPLE_SHULKER_BOX)); });
			x.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
			for (int i : new int[]{4, 5}) {
				x.waitTicks(3);
				x.getInput().setCursorPos(640 + (8 + 8 + 18 * i - 88) * 2, 380 + (142 + 8 - 83) * 2);
				x.waitTicks(4);
				photo("prix_objet_" + i);
				verifier("prix juste sous le nom", mc -> {
					ItemStack p = Fantomes.voir(i, ItemStack.EMPTY);
					Apparences.survolFaux = true;
					var l = Screen.getTooltipFromItem(mc, p);
					System.out.println("[MIRAGE-TEST] infobulle : " + l.stream().map(net.minecraft.network.chat.Component::getString).limit(3).toList());
					return l.size() > 1 && l.get(1).getString().matches("\\$ [0-9.]+[KMBT]?");
				});
			}
			x.runOnClient(mc -> Cfg.c.prixIcone = true);
			x.getInput().setCursorPos(20, 20);
			x.waitTicks(3);
			photo("prix_icones");
			x.runOnClient(mc -> Cfg.c.prixIcone = false);
			fermer();
			verifier("un vrai objet n'a pas de prix ajouté", mc -> { Apparences.survolFaux = false; return Apparences.infobulle(new ItemStack(Items.STICK), List.of(net.minecraft.network.chat.Component.literal("Bâton"))).size() == 1; });
			x.runOnClient(mc -> Fantomes.vider());
		});
		etape("fausses enchères", () -> {
			x.runOnClient(mc -> { Cfg.c.commandes = true; Cfg.c.solde = true; Cfg.c.montant = 67e12; });
			taper("/ah");
			x.waitTicks(3);
			verifier("page d'enchères pleine", mc -> mc.screen instanceof FauxCoffre f && f.getTitle().getString().contains("Page 1") && f.getMenu().getSlot(44).hasItem() && f.getMenu().getSlot(53).hasItem());
			photo("module_ah");
			double avant = x.computeOnClient(mc -> Cfg.c.montant);
			x.getInput().setCursorPos(640 + (8 + 8 - 88) * 2, 380 - hauteur() + (18 + 8) * 2);
			x.waitTicks(4);
			photo("module_ah_prix");
			x.getInput().pressMouse(0);
			x.waitTicks(4);
			verifier("confirmation", mc -> mc.screen instanceof FauxCoffre f && f.getMenu().getRowCount() == 3 && f.getMenu().getSlot(15).hasItem());
			photo("module_ah_confirmer");
			x.getInput().setCursorPos(640 + (8 + 8 + 18 * 6 - 88) * 2, 380 - hauteur() + (18 + 8 + 18) * 2);
			x.waitTicks(2);
			x.getInput().pressMouse(0);
			x.waitTicks(4);
			fermer();
			verifier("objet acheté", mc -> { boolean o = false; for (int i = 0; i < 36; i++) o |= Fantomes.a(i); return o && Cfg.c.montant < avant && dernier(mc).startsWith("Tu as acheté"); });
			x.runOnClient(mc -> { Fantomes.vider(); mc.player.getInventory().setSelectedSlot(6); Fantomes.mettre(mc.player.getInventory(), 6, new ItemStack(Items.TOTEM_OF_UNDYING)); });
			taper("/ah sell 11k");
			verifier("mise en vente", mc -> dernier(mc).startsWith("Tu as mis en vente") && dernier(mc).contains("$ 11K") && Fantomes.voir(6, ItemStack.EMPTY).isEmpty());
			photo("module_ah_vente");
			x.runOnClient(mc -> { Fantomes.vider(); mc.player.getInventory().setSelectedSlot(0); Cfg.c.commandes = false; });
		});
		etape("Q et F ne touchent pas aux vrais objets", () -> {
			java.util.function.Supplier<String> vrais = () -> s.computeOnServer(sv -> { var inv = sv.getPlayerList().getPlayers().get(0).getInventory(); return inv.getItem(0).getCount() + " " + inv.getItem(0).getItem() + " / " + inv.getItem(40).getItem(); });
			String avant = vrais.get();
			x.runOnClient(mc -> { Fantomes.vider(); mc.player.getInventory().setSelectedSlot(0); Fantomes.mettre(mc.player.getInventory(), 0, new ItemStack(Items.NETHERITE_INGOT, 64)); });
			x.waitTicks(3);
			x.getInput().pressKey(o -> o.keyDrop);
			x.waitTicks(4);
			verifier("un faux lingot de moins", mc -> Fantomes.voir(0, ItemStack.EMPTY).getCount() == 63);
			x.getInput().pressKey(o -> o.keySwapOffhand);
			x.waitTicks(4);
			verifier("échange visuel", mc -> Fantomes.voir(40, ItemStack.EMPTY).is(Items.NETHERITE_INGOT) && Fantomes.voir(0, ItemStack.EMPTY).isEmpty());
			if (!vrais.get().equals(avant)) throw new AssertionError("vrais objets touchés : " + avant + " → " + vrais.get());
			x.runOnClient(mc -> Fantomes.vider());
			// Sans faux objet, la touche marche comme d'habitude.
			x.getInput().pressKey(o -> o.keyDrop);
			x.waitTicks(4);
			if (vrais.get().equals(avant)) throw new AssertionError("le vrai jet ne marche plus : " + vrais.get());
			s.runCommand("item replace entity @a hotbar.0 with minecraft:diamond 5");
			s.runCommand("kill @e[type=item]");
			x.waitTicks(4);
		});
		etape("auto regear sans base", () -> {
			taper("/mirage regear");
			x.waitTicks(60);
			verifier("kit complet", mc -> Fantomes.a(36) && Fantomes.a(39) && Fantomes.voir(40, ItemStack.EMPTY).is(Items.TOTEM_OF_UNDYING) && Fantomes.a(0) && Fantomes.a(35) && Fantomes.armure(mc.player, 0) == 20);
			photo("regear_seul");
			x.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
			x.waitTicks(6);
			photo("regear_dos");
			x.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
			taper("/mirage regear rendre");
			verifier("vrai inventaire rendu", mc -> !Fantomes.a(0) && !Fantomes.a(39));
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
		etape("changement de dimension", () -> {
			s.runCommand("tp @a 0.5 -60 0.5 0 0");
			x.waitTicks(15);
			x.runOnClient(mc -> { Blocs.enleverSchema(mc.level); Mirage.spawners(32); });
			x.waitTicks(3);
			long pile = x.computeOnClient(mc -> { for (BlockPos p : BlockPos.betweenClosed(-6, -62, -2, 6, -56, 8)) if (Blocs.pile(p) != null && Blocs.pile(p).nombre == 32) return p.asLong(); return 0L; });
			if (pile == 0) throw new AssertionError("pile introuvable");
			x.runOnClient(mc -> Schemas.arriver("t_bunker.schem"));
			x.waitTicks(15);
			verifier("dans la base", mc -> fr.antoine.mirage.Corps.decale());
			s.runCommand("execute in minecraft:the_end run tp @a 0.5 90 0.5");
			x.waitFor(mc -> mc.level != null && mc.level.dimension() == net.minecraft.world.level.Level.END && mc.player != null, 400);
			x.waitTicks(20);
			verifier("rien n'a suivi dans l'End", mc -> !Blocs.actif && !Blocs.posee() && !fr.antoine.mirage.Corps.decale() && !Blocs.enferme() && Blocs.pile(BlockPos.of(pile)) == null);
			s.runCommand("execute in minecraft:overworld run tp @a 0.5 -60 0.5 0 0");
			x.waitFor(mc -> mc.level != null && mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD && mc.player != null, 400);
			x.waitTicks(40);
			verifier("les faux spawners sont toujours là au retour", mc -> Blocs.pile(BlockPos.of(pile)) != null && Blocs.pile(BlockPos.of(pile)).nombre == 32 && mc.level.getBlockState(BlockPos.of(pile)).is(Blocks.SPAWNER) && !Blocs.posee());
			x.runOnClient(mc -> Blocs.toutEnlever(mc.level));
		});
		etape("fausse base", () -> {
			s.runCommand("tp @a 0.5 -60 30.5 0 -10");
			x.waitTicks(4);
			x.runOnClient(mc -> Blocs.placer(new Schemas.Plan(Schemas.charger(mc.level, "t_palais_amethyste.schem", new BlockPos(0, -60, 40), net.minecraft.world.level.block.Rotation.NONE), List.of(), List.of()), net.minecraft.world.level.block.Rotation.NONE));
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

	private static String dernier(Minecraft mc) { return ((fr.antoine.mirage.test.mixin.ChatAcces) mc.gui.getChat()).mirage$messages().getFirst().content().getString(); }

	/** Ouvre la page d'un module et clique sur son gros bouton. */
	private void essayer(String page) {
		x.runOnClient(mc -> { mc.setScreen(new MenuMirage()); MenuMirage.allerA(page); });
		x.waitTicks(4);
		clic(960, 125);
		x.waitTicks(6);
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
				if (vrai(s).distanceTo(depart) > .6) throw new AssertionError("le corps réel a bougé : " + vrai(s));
			}
			verifier("vol terminé", mc -> !Vol.actif());
			x.waitTicks(10);
			verifier("toujours connecté et en vie", mc -> mc.player != null && mc.player.isAlive() && mc.player.getHealth() > 19);
			Vec3 fin = x.computeOnClient(mc -> mc.player.position());
			System.out.println("[MIRAGE-TEST] départ " + depart + " arrivée " + fin);
			if (fin.distanceTo(depart) > .6) throw new AssertionError("pas de retour au départ : " + fin);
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
			x.getInput().holdKeyFor(o -> o.keyJump, 2);
			x.waitTicks(5);
			x.getInput().holdKeyFor(o -> o.keyJump, 2);
			x.waitTicks(2);
			verifier("vol démarré", mc -> Vol.actif());
			Vec3 d = vrai(s);
			x.runOnClient(mc -> mc.player.setXRot(-20));
			for (int i = 0; i < 6; i++) { x.runOnClient(mc -> Vol.fusee(mc.player, new ItemStack(Items.FIREWORK_ROCKET))); x.waitTicks(25); }
			photo("serveur_public");
			Vec3 v = vu();
			System.out.println("[MIRAGE-TEST] vol public : vu " + v + " / réel " + vrai(s));
			if (Math.hypot(v.x - d.x, v.z - d.z) > 41 || v.y - d.y > 42) throw new AssertionError("trop loin du corps : " + v);
			if (Math.hypot(v.x - d.x, v.z - d.z) < 20) throw new AssertionError("le vol n'avance pas : " + v);
			if (vrai(s).distanceTo(d) > .6) throw new AssertionError("le corps réel a bougé");
			if (Math.abs(vrai(s).y + 60) > .001) throw new AssertionError("corps réel pas posé au sol : " + vrai(s));
			x.runOnClient(mc -> Vol.arreter(mc.player));
			x.waitTicks(10);
			if (vu().distanceTo(d) > .6) throw new AssertionError("pas de retour : " + vu());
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
			etape("terrain privé", () -> { verifier("127.0.0.1 = privé", mc -> Mirage.terrainPrive()); photo("serveur_hud"); });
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

	// ───────── Fausse base sur un vrai serveur ─────────

	private Vec3 vu() { return x.computeOnClient(mc -> mc.player.position()); }
	private Vec3 vrai(TestServerContext s) { return s.computeOnServer(sv -> sv.getPlayerList().getPlayers().get(0).position()); }
	private void regarder(BlockPos p) { x.runOnClient(mc -> mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(p))); x.waitTicks(3); }
	private void poser(String f, boolean devant) throws java.io.IOException { x.runOnClient(mc -> Schemas.poser(mc.level, mc.player, f + ".schem", devant)); x.waitTicks(12); }

	private void base() {
		java.util.Properties p = new java.util.Properties();
		p.setProperty("level-type", "minecraft:flat");
		p.setProperty("allow-flight", "false");
		p.setProperty("spawn-protection", "0");
		try (TestDedicatedServerContext s = x.worldBuilder().createServer(p); TestServerConnection c = s.connect()) {
			c.getClientWorld().waitForChunksRender();
			grand();
			s.runCommand("gamemode survival @a");
			s.runCommand("time set 6000");
			etape("murs solides", () -> {
				s.runCommand("tp @a 0.5 -60 0.5 0 0");
				x.waitTicks(15);
				poser("t_bunker", true);
				photo("base_devant");
				// On avance contre le mur, à côté de l'entrée
				x.runOnClient(mc -> { mc.player.setYRot(0); });
				x.getInput().holdKeyFor(o -> o.keyRight, 14);
				x.getInput().holdKeyFor(o -> o.keyUp, 40);
				Vec3 v = vu();
				System.out.println("[MIRAGE-TEST] arrêté par le mur en " + v);
				verifier("dans le mur", mc -> mc.level.noCollision(mc.player));
				if (v.z > 6) throw new AssertionError("mur traversé : " + v);
			});
			etape("entrée et coffre", () -> {
				BlockPos q = x.computeOnClient(mc -> { for (BlockPos a : BlockPos.betweenClosed(-20, -59, 4, 20, -59, 50)) { var e = mc.level.getBlockState(a); if (e.getBlock() instanceof net.minecraft.world.level.block.ChestBlock) { var f = e.getValue(net.minecraft.world.level.block.ChestBlock.FACING); if (mc.level.getBlockState(a.relative(f, 1)).isAir() && mc.level.getBlockState(a.relative(f, 2)).isAir() && mc.level.getBlockState(a.relative(f, 2).above()).isAir()) return a.immutable(); } } return null; });
				BlockPos d = x.computeOnClient(mc -> q.relative(mc.level.getBlockState(q).getValue(net.minecraft.world.level.block.ChestBlock.FACING), 2));
				s.runCommand("tp @a " + (d.getX() + .5) + " -60 " + (d.getZ() + .5));
				x.waitTicks(12);
				regarder(q);
				x.getInput().pressMouse(1);
				x.waitTicks(8);
				verifier("coffre ouvert", mc -> mc.screen instanceof FauxCoffre f && f.getMenu().getRowCount() == 6);
				photo("base_coffre");
				int plein = x.computeOnClient(mc -> { int n = 0; for (int i = 0; i < 54; i++) if (((FauxCoffre) mc.screen).getMenu().getSlot(i).hasItem()) n++; return n; });
				if (plein < 20) throw new AssertionError("coffre presque vide : " + plein);
				x.getInput().setCursorPos(640 + (8 + 8 - 88) * 2, 380 - hauteur() + (18 + 8) * 2);
				x.waitTicks(2);
				x.getInput().pressMouse(0);
				x.waitTicks(3);
				verifier("objet pris (visuel)", mc -> { for (int i = 0; i < 36; i++) if (!Fantomes.voir(i, mc.player.getInventory().getItem(i)).isEmpty()) return true; return false; });
				int reels = s.computeOnServer(sv -> { int n = 0; for (ItemStack a : sv.getPlayerList().getPlayers().get(0).getInventory()) n += a.getCount(); return n; });
				if (reels != 0) throw new AssertionError("le serveur a donné des objets : " + reels);
				x.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
				x.waitTicks(5);
				verifier("coffre fermé", mc -> mc.screen == null);
			});
			etape("escalier et étage", () -> {
				x.runOnClient(mc -> Blocs.enleverSchema(mc.level));
				s.runCommand("tp @a 0.5 -60 0.5 0 0");
				x.waitTicks(15);
				poser("t_villa_moderne", true);
				BlockPos m = x.computeOnClient(mc -> { BlockPos b = null; for (BlockPos a : BlockPos.betweenClosed(-25, -60, 0, 25, -60, 45)) if (mc.level.getBlockState(a).is(Blocks.QUARTZ_STAIRS) && mc.level.getBlockState(a.above().south()).is(Blocks.QUARTZ_STAIRS) && (b == null || a.getZ() < b.getZ())) b = a.immutable(); return b; });
				System.out.println("[MIRAGE-TEST] première marche : " + m);
				s.runCommand("tp @a " + (m.getX() + .5) + " -60 " + (m.getZ() - 1.2) + " 0 0");
				x.waitTicks(12);
				x.getInput().holdKeyFor(o -> o.keyUp, 45);
				Vec3 v = vu(), r = vrai(s);
				System.out.println("[MIRAGE-TEST] vu " + v + " / réel " + r);
				photo("base_etage");
				if (v.y < -55.01) throw new AssertionError("pas monté : " + v);
				if (r.distanceTo(new Vec3(m.getX() + .5, -60, m.getZ() - 1.2)) > .3) throw new AssertionError("le personnage a bougé : " + r);
				x.waitTicks(130);
				verifier("toujours connecté après 6 s à l'étage", mc -> mc.player != null && mc.getConnection() != null && mc.player.getY() > -55.01);
			});
			etape("entrer, se promener, ressortir", () -> {
				x.runOnClient(mc -> Blocs.enleverSchema(mc.level));
				s.runCommand("tp @a 0.5 -60 0.5 0 0");
				x.waitTicks(15);
				poser("t_base_copper", true);
				x.getInput().holdKeyFor(o -> o.keyUp, 80);
				Vec3 v = vu(), r = vrai(s);
				float tete = s.computeOnServer(sv -> sv.getPlayerList().getPlayers().get(0).getYRot());
				System.out.println("[MIRAGE-TEST] promenade : vu " + v + " / réel " + r);
				photo("base_promenade");
				verifier("extérieur caché", mc -> Blocs.enferme() && Blocs.trou(mc.level) == null);
				if (v.z < 12) throw new AssertionError("pas entré : " + v);
				if (r.z > 3.6 || Math.abs(r.y + 60) > .01) throw new AssertionError("le personnage est entré : " + r);
				x.runOnClient(mc -> mc.player.setYRot(120));
				x.getInput().holdKeyFor(o -> o.keyJump, 20);
				x.waitTicks(20);
				if (vrai(s).distanceTo(r) > .01) throw new AssertionError("le personnage a bougé : " + vrai(s));
				if (s.computeOnServer(sv -> sv.getPlayerList().getPlayers().get(0).getYRot()) != tete) throw new AssertionError("le personnage a tourné la tête");
				boolean touches = s.computeOnServer(sv -> sv.getPlayerList().getPlayers().get(0).getLastClientInput().jump());
				if (touches) throw new AssertionError("touches envoyées au serveur");
				x.runOnClient(mc -> mc.player.setYRot(180));
				for (int i = 0; i < 12 && vu().z > 2.9; i++) x.getInput().holdKeyFor(o -> o.keyUp, 15);
				x.waitTicks(10);
				System.out.println("[MIRAGE-TEST] ressorti : vu " + vu() + " / réel " + vrai(s));
				if (vu().distanceTo(vrai(s)) > .1) throw new AssertionError("pas réunis à la sortie : " + vu() + " " + vrai(s));
				if (vu().z > 3.6) throw new AssertionError("pas sorti : " + vu());
				verifier("dehors de nouveau visible", mc -> !Blocs.enferme() && mc.level.getBlockState(new BlockPos(0, -55, 2)).isAir() && mc.level.getBlockState(new BlockPos(-30, -61, 20)).is(Blocks.GRASS_BLOCK));
			});
			etape("spawner de la base : même interface", () -> {
				x.runOnClient(mc -> Blocs.enleverSchema(mc.level));
				s.runCommand("tp @a 0.5 -60 0.5 0 0");
				x.waitTicks(15);
				poser("t_base_copper", true);
				x.getInput().holdKeyFor(o -> o.keyUp, 42);
				x.waitTicks(20);
				BlockPos q = x.computeOnClient(mc -> { BlockPos b = null; for (BlockPos a : BlockPos.betweenClosed(-25, -58, 0, 25, -58, 45)) if (mc.level.getBlockState(a).is(Blocks.SPAWNER) && (b == null || a.distToCenterSqr(mc.player.position()) < b.distToCenterSqr(mc.player.position()))) b = a.immutable(); return b; });
				x.runOnClient(mc -> mc.player.setPos(q.getX() + .5, -60, q.getZ() - 2.6));
				regarder(q);
				x.getInput().pressMouse(1);
				x.waitTicks(6);
				verifier("écran spawners", mc -> mc.screen instanceof FauxCoffre f && f.getTitle().getString().contains("SPAWNERS") && f.getMenu().getSlot(0).hasItem());
				photo("base_spawner_ui");
				x.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
				x.waitTicks(4);
				int avant = x.computeOnClient(mc -> Blocs.pileOuverte(q).nombre);
				x.runOnClient(mc -> { mc.player.getInventory().setSelectedSlot(3); Fantomes.mettre(mc.player.getInventory(), 3, new ItemStack(Items.SPAWNER, 10)); });
				x.waitTicks(3);
				x.getInput().pressMouse(1);
				x.waitTicks(4);
				verifier("empilé", mc -> Blocs.pileOuverte(q).nombre == avant + 1 && Fantomes.voir(3, ItemStack.EMPTY).getCount() == 9);
			});
			etape("poser et casser dans la base", () -> {
				x.runOnClient(mc -> { mc.player.setPos(.5, -60, 9.5); mc.player.setYRot(0); mc.player.setXRot(60); Fantomes.vider(); mc.player.getInventory().setSelectedSlot(0); });
				x.waitTicks(4);
				BlockPos sol = x.computeOnClient(mc -> ((net.minecraft.world.phys.BlockHitResult) mc.hitResult).getBlockPos());
				var vraiSol = s.computeOnServer(sv -> sv.overworld().getBlockState(sol));
				var etat = x.computeOnClient(mc -> mc.level.getBlockState(sol));
				System.out.println("[MIRAGE-TEST] vise " + sol + " " + etat);
				x.runOnClient(mc -> fr.antoine.mirage.Chantier.prelever(sol));
				verifier("64 blocs en main", mc -> Fantomes.voir(0, ItemStack.EMPTY).getCount() == 64);
				x.getInput().pressMouse(1);
				x.waitTicks(4);
				verifier("bloc posé", mc -> mc.level.getBlockState(sol.above()).is(etat.getBlock()) && Fantomes.voir(0, ItemStack.EMPTY).getCount() == 63);
				photo("base_pose");
				x.getInput().holdMouseFor(0, 40);
				x.waitTicks(4);
				verifier("bloc cassé", mc -> mc.level.getBlockState(sol.above()).isAir());
				x.getInput().holdMouseFor(0, 40);
				x.waitTicks(4);
				photo("base_casse");
				verifier("sol percé, roche dessous", mc -> mc.level.getBlockState(sol).isAir() && mc.level.getBlockState(sol.below()).isSolidRender() && !mc.level.getBlockState(sol.below()).is(Blocks.DIRT));
				if (s.computeOnServer(sv -> sv.overworld().getBlockState(sol)) != vraiSol) throw new AssertionError("le vrai sol a changé");
				if (s.computeOnServer(sv -> !sv.overworld().getBlockState(sol.above()).isAir())) throw new AssertionError("bloc posé pour de vrai");
				// Les changements s'enregistrent, orientation comprise
				x.runOnClient(mc -> {
					Schemas.tourner(mc.level);
				});
				x.waitTicks(20);
				x.runOnClient(mc -> {
					String f = Schemas.enregistrer(mc.level);
					int a = Schemas.charger(mc.level, "t_base_copper.schem", BlockPos.ZERO, net.minecraft.world.level.block.Rotation.NONE).size();
					var o = new java.util.HashSet<>(Schemas.charger(mc.level, "t_base_copper.schem", BlockPos.ZERO, net.minecraft.world.level.block.Rotation.NONE));
					var n = new java.util.HashSet<>(Schemas.charger(mc.level, f, BlockPos.ZERO, net.minecraft.world.level.block.Rotation.NONE));
					java.nio.file.Files.delete(Schemas.DOSSIER.resolve(f));
					if (!o.equals(n)) { var d = new java.util.HashSet<>(o); d.removeAll(n); throw new AssertionError("base enregistrée différente : " + a + " / " + n.size() + " ex. " + d.stream().limit(3).toList()); }
				});
				for (int i = 0; i < 3; i++) { x.runOnClient(mc -> Schemas.tourner(mc.level)); x.waitTicks(20); }
				// Paroi incassable
				verifier("paroi incassable", mc -> { BlockPos r = null; for (BlockPos a : BlockPos.betweenClosed(-2, -58, -4, 2, -57, 6)) if (Blocs.estSchema(a) && mc.level.getBlockState(a).is(Blocks.DEEPSLATE)) r = a.immutable(); return r != null && !fr.antoine.mirage.Chantier.frapper(r); });
				// Coffre posé à la main : vide ; porte : deux moitiés
				x.runOnClient(mc -> { mc.player.setPos(.5, -60, 7.5); mc.player.setXRot(55); Fantomes.mettre(mc.player.getInventory(), 0, new ItemStack(Items.CHEST, 2)); });
				x.waitTicks(4);
				x.getInput().pressMouse(1);
				x.waitTicks(4);
				x.getInput().pressMouse(1);
				x.waitTicks(6);
				verifier("coffre neuf vide", mc -> mc.screen instanceof FauxCoffre f && !f.getMenu().getSlot(0).hasItem() && f.getMenu().getRowCount() == 3);
				x.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
				x.waitTicks(4);
				int objets = s.computeOnServer(sv -> { int n = 0; for (ItemStack a : sv.getPlayerList().getPlayers().get(0).getInventory()) if (!a.is(Items.COPPER_CHESTPLATE)) n += a.getCount(); return n; });
				if (objets != 0) throw new AssertionError("vrais objets : " + objets);
			});
			etape("carte et coordonnées cachées", () -> {
				x.runOnClient(mc -> mc.debugEntries.setOverlayVisible(true));
				x.waitTicks(6);
				photo("base_f3");
				var pos = net.minecraft.client.gui.components.debug.DebugScreenEntries.PLAYER_POSITION;
				verifier("F3 sans position", mc -> Blocs.positionCachee() && !mc.debugEntries.getCurrentlyEnabled().contains(pos));
				x.runOnClient(mc -> fr.antoine.mirage.Corps.revenir(mc.player));
				x.runOnClient(mc -> Blocs.enleverSchema(mc.level));
				x.waitTicks(6);
				verifier("F3 rendu dehors", mc -> !Blocs.positionCachee() && mc.debugEntries.getCurrentlyEnabled().contains(pos));
				photo("dehors_f3");
				x.runOnClient(mc -> { mc.debugEntries.setOverlayVisible(false); Fantomes.vider(); });
			});
			etape("terrain et animaux qui dépassent", () -> {
				x.runOnClient(mc -> Blocs.enleverSchema(mc.level));
				s.runCommand("tp @a 0.5 -60 0.5 0 0");
				s.runCommand("fill -4 -60 14 4 -50 20 minecraft:oak_log");
				s.runCommand("summon minecraft:cow 0 -60 25 {NoAI:1b}");
				x.waitTicks(15);
				poser("t_salle_de_stockage", true);
				verifier("colline effacée", mc -> mc.level.getBlockState(new BlockPos(0, -55, 16)).isAir());
				x.getInput().holdKeyFor(o -> o.keyUp, 80);
				System.out.println("[MIRAGE-TEST] à travers la colline : vu " + vu() + " / réel " + vrai(s));
				if (vu().z < 14) throw new AssertionError("arrêté par le vrai terrain : " + vu());
				photo("base_sans_terrain");
				verifier("vache cachée", mc -> { for (var e : mc.level.entitiesForRendering()) if (e instanceof net.minecraft.world.entity.animal.cow.Cow) return !mc.getEntityRenderDispatcher().shouldRender(e, new net.minecraft.client.renderer.culling.Frustum(new org.joml.Matrix4f(), new org.joml.Matrix4f()), 0, 0, 0); return false; });
				x.runOnClient(mc -> { fr.antoine.mirage.Corps.revenir(mc.player); Blocs.enleverSchema(mc.level); });
				x.waitTicks(10);
				verifier("colline rendue", mc -> mc.level.getBlockState(new BlockPos(0, -55, 16)).is(Blocks.OAK_LOG));
				s.runCommand("fill -4 -60 14 4 -50 20 minecraft:air");
				s.runCommand("kill @e[type=cow]");
				s.runCommand("tp @a 0.5 -60 0.5 0 0");
				x.waitTicks(15);
				poser("t_base_copper", true);
			});
			etape("dégâts : retour au personnage", () -> {
				x.runOnClient(mc -> mc.player.setYRot(0));
				x.getInput().holdKeyFor(o -> o.keyUp, 70);
				Vec3 v = vu();
				s.runCommand("damage @a[limit=1] 3");
				x.waitTicks(8);
				System.out.println("[MIRAGE-TEST] frappé : vu " + v + " puis " + vu() + " / réel " + vrai(s));
				if (v.distanceTo(vrai(s)) < 5 || vu().distanceTo(vrai(s)) > .5) throw new AssertionError("pas revenu");
				s.runCommand("effect give @a minecraft:instant_health 1 5");
				x.waitTicks(10);
				x.runOnClient(mc -> Blocs.enleverSchema(mc.level));
				s.runCommand("tp @a 0.5 -60 0.5 0 0");
				x.waitTicks(15);
				poser("t_villa_moderne", true);
			});
			etape("décoller depuis l'étage de la fausse base", () -> {
				BlockPos m = x.computeOnClient(mc -> { for (BlockPos a : BlockPos.betweenClosed(-25, -56, 0, 25, -54, 45)) if (mc.level.getBlockState(a).is(Blocks.SPRUCE_PLANKS) && mc.level.getBlockState(a.above()).isAir()) return a.immutable(); return null; });
				System.out.println("[MIRAGE-TEST] étage : " + m);
				// Montée par l'escalier, puis envol
				BlockPos e = x.computeOnClient(mc -> { BlockPos b = null; for (BlockPos a : BlockPos.betweenClosed(-25, -60, 0, 25, -60, 45)) if (mc.level.getBlockState(a).is(Blocks.QUARTZ_STAIRS) && mc.level.getBlockState(a.above().south()).is(Blocks.QUARTZ_STAIRS) && (b == null || a.getZ() < b.getZ())) b = a.immutable(); return b; });
				s.runCommand("tp @a " + (e.getX() + .5) + " -60 " + (e.getZ() - 1.2) + " 0 0");
				x.waitTicks(12);
				x.getInput().holdKeyFor(o -> o.keyUp, 45);
				Vec3 haut = vu(), sol = vrai(s);
				s.runCommand("item replace entity @a armor.chest with minecraft:copper_chestplate");
				x.waitTicks(5);
				x.runOnClient(mc -> { Cfg.c.elytre = true; Cfg.enregistrer(); Vol.decoller(mc.player); });
				x.waitTicks(14);
				verifier("en vol", mc -> Vol.actif());
				x.waitTicks(100);
				System.out.println("[MIRAGE-TEST] pendant : vu " + vu() + " / réel " + vrai(s) + " (départ " + haut + " / " + sol + ")");
				if (Math.abs(vrai(s).y + 60) > .01) throw new AssertionError("corps réel en l'air : " + vrai(s));
				x.runOnClient(mc -> Vol.arreter(mc.player));
				x.waitTicks(10);
				if (vu().distanceTo(haut) > .8) throw new AssertionError("pas revenu à l'étage : " + vu());
				x.waitTicks(90);
				verifier("toujours connecté", mc -> mc.player != null && mc.getConnection() != null);
				x.runOnClient(mc -> { Cfg.c.elytre = false; Cfg.enregistrer(); });
			});
			etape("serveur public : pas d'expulsion", () -> {
				String ip = x.computeOnClient(mc -> { String a = mc.getCurrentServer().ip; mc.getCurrentServer().ip = "play.exemple.net"; return a; });
				BlockPos m = x.computeOnClient(mc -> { BlockPos b = null; for (BlockPos a : BlockPos.betweenClosed(-25, -60, 0, 25, -60, 45)) if (mc.level.getBlockState(a).is(Blocks.QUARTZ_STAIRS) && mc.level.getBlockState(a.above().south()).is(Blocks.QUARTZ_STAIRS) && (b == null || a.getZ() < b.getZ())) b = a.immutable(); return b; });
				s.runCommand("tp @a " + (m.getX() + .5) + " -60 " + (m.getZ() - 1.2) + " 0 0");
				x.waitTicks(12);
				x.getInput().holdKeyFor(o -> o.keyUp, 45);
				Vec3 v = vu(), r = vrai(s);
				System.out.println("[MIRAGE-TEST] public : vu " + v + " / réel " + r);
				if (v.y < -55.01 || r.distanceTo(new Vec3(m.getX() + .5, -60, m.getZ() - 1.2)) > .3) throw new AssertionError("inattendu : " + v + " " + r);
				x.waitTicks(110);
				verifier("toujours connecté", mc -> mc.player != null && mc.getConnection() != null);
				x.runOnClient(mc -> mc.getCurrentServer().ip = ip);
			});
			etape("autour de moi : remonté au sec", () -> {
				x.runOnClient(mc -> Blocs.enleverSchema(mc.level));
				s.runCommand("tp @a 0.5 -60 0.5 0 0");
				x.waitTicks(15);
				poser("t_palais_amethyste", false);
				verifier("pas coincé", mc -> mc.level.noCollision(mc.player, mc.player.getBoundingBox().deflate(.01)));
				System.out.println("[MIRAGE-TEST] centre : vu " + vu() + " / réel " + vrai(s));
				photo("base_palais");
				if (vrai(s).distanceTo(new Vec3(.5, -60, .5)) > .1) throw new AssertionError("le personnage a bougé : " + vrai(s));
				// Sortir : on revient d'abord au personnage, au centre, puis la base se laisse traverser.
				x.runOnClient(mc -> mc.player.setYRot(90));
				for (int i = 0; i < 25 && Blocs.actif && x.computeOnClient(mc -> Blocs.dansLaBase(mc.player.position(), .3)); i++) { x.getInput().holdKey(o -> o.keyJump); x.getInput().holdKeyFor(o -> o.keyUp, 20); x.getInput().releaseKey(o -> o.keyJump); }
				x.runOnClient(mc -> { if (fr.antoine.mirage.Corps.decale()) fr.antoine.mirage.Corps.revenir(mc.player); });
				x.waitTicks(3);
				for (int i = 0; i < 12 && x.computeOnClient(mc -> Blocs.dansLaBase(mc.player.position(), .3)); i++) x.getInput().holdKeyFor(o -> o.keyUp, 20);
				x.waitTicks(10);
				System.out.println("[MIRAGE-TEST] sorti du palais : vu " + vu() + " / réel " + vrai(s));
				if (vu().distanceTo(vrai(s)) > .3 || x.computeOnClient(mc -> Blocs.dansLaBase(mc.player.position(), 0))) throw new AssertionError("coincé : " + vu() + " " + vrai(s));
			});
			etape("correction du serveur", () -> {
				s.runCommand("tp @a 3.5 -60 3.5");
				x.waitTicks(10);
				if (vu().distanceTo(vrai(s)) > .3) throw new AssertionError("téléportation ignorée : " + vu() + " " + vrai(s));
			});
			etape("tourner et décaler", () -> {
				x.runOnClient(mc -> { Schemas.tourner(mc.level); Schemas.decaler(mc.level, 1); });
				x.waitTicks(15);
				verifier("toujours affichée", mc -> Blocs.nombreSchema() > 5000);
				x.runOnClient(mc -> Blocs.enleverSchema(mc.level));
				x.waitTicks(10);
				verifier("retirée", mc -> Blocs.nombreSchema() == 0);
			});
			etape("stash : entrée, carte cachée, regear", () -> {
				x.runOnClient(mc -> { Blocs.enleverSchema(mc.level); Fantomes.vider(); Cfg.c.fichier = "stash_quartz.schem"; mc.options.hideGui = false; });
				s.runCommand("tp @a 0.5 -60 0.5 0 0");
				x.waitTicks(15);
				Vec3 corps = vrai(s);
				int vrais = s.computeOnServer(sv -> { int n = 0; for (ItemStack a : sv.getPlayerList().getPlayers().get(0).getInventory()) n += a.getCount(); return n; });
				taper("/mirage base entrer");
				x.waitFor(mc -> Blocs.enferme() && !fr.antoine.mirage.Fondu.actif(), 400);
				verifier("arrivé à l'entrée, face à la salle", mc -> Blocs.positionCachee() && fr.antoine.mirage.Decor.nombre() > 20 && mc.player.position().distanceTo(corps) > 8 && Math.abs(mc.player.getYRot()) < 1);
				photo("stash_arrivee");
				x.getInput().holdKeyFor(o -> o.keyUp, 30);
				if (vrai(s).distanceTo(corps) > .01) throw new AssertionError("le personnage a bougé : " + vrai(s));
				if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("xaeroworldmap")) {
					// Simple Voice Chat prend aussi la touche M : on la laisse à la carte.
					x.runOnClient(mc -> { for (var k : mc.options.keyMappings) if (k.getName().contains("microphone") || k.getName().contains("voice")) k.setKey(com.mojang.blaze3d.platform.InputConstants.UNKNOWN); net.minecraft.client.KeyMapping.resetMapping(); });
					x.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_M);
					x.waitTicks(8);
					photo("stash_carte");
					verifier("grande carte Xaero fermée", mc -> mc.screen == null);
				}
				// Un coffre annoncé par son cadre contient ce qu'il montre
				var cadre = x.computeOnClient(mc -> fr.antoine.mirage.Decor.liste().stream().filter(e -> e instanceof net.minecraft.world.entity.decoration.ItemFrame).min(java.util.Comparator.comparingDouble(e -> e.distanceTo(mc.player))).map(e -> (net.minecraft.world.entity.decoration.ItemFrame) e).orElseThrow());
				BlockPos coffre = x.computeOnClient(mc -> cadre.getPos().relative(cadre.getDirection().getOpposite()));
				x.runOnClient(mc -> { var d = cadre.getDirection(); mc.player.setPos(cadre.getPos().getX() + .5 + d.getStepX() * 2.2, -60, cadre.getPos().getZ() + .5 + d.getStepZ() * 2.2); });
				x.runOnClient(mc -> fr.antoine.mirage.Coffres.utiliser(mc.level, coffre, mc.level.getBlockState(coffre)));
				x.waitTicks(4);
				photo("stash_coffre");
				verifier("contenu assorti au cadre", mc -> mc.screen instanceof FauxCoffre f && f.getMenu().getSlot(0).getItem().is(cadre.getItem().getItem()));
				x.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
				x.waitTicks(4);
				// Frapper le cadre : l'objet tombe, puis on le ramasse
				x.runOnClient(mc -> mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, cadre.position()));
				x.waitTicks(3);
				verifier("cadre visé", mc -> mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult h && h.getEntity() == cadre);
				x.getInput().pressMouse(0);
				x.waitTicks(3);
				verifier("objet décroché", mc -> cadre.getItem().isEmpty());
				// Auto regear : on frappe le bloc musical
				BlockPos note = x.computeOnClient(mc -> { for (BlockPos a : BlockPos.betweenClosed(-25, -60, -40, 25, -55, 40)) if (mc.level.getBlockState(a).is(Blocks.NOTE_BLOCK) && fr.antoine.mirage.Regear.station(mc.level, a)) return a.immutable(); return null; });
				x.runOnClient(mc -> { Fantomes.vider(); mc.player.setPos(note.getX() + .5, -60, note.getZ() - 1.6); mc.player.setYRot(0); mc.player.setXRot(0); });
				regarder(note);
				photo("stash_station");
				x.getInput().pressMouse(0);
				x.waitTicks(3);
				verifier("station en marche, bloc musical intact", mc -> fr.antoine.mirage.Regear.enCours() && mc.level.getBlockState(note).is(Blocks.NOTE_BLOCK));
				x.waitTicks(70);
				photo("stash_regear");
				verifier("rééquipé", mc -> Fantomes.a(36) && Fantomes.a(37) && Fantomes.a(38) && Fantomes.a(39) && Fantomes.voir(40, ItemStack.EMPTY).is(Items.TOTEM_OF_UNDYING) && Fantomes.a(0) && Fantomes.a(35) && Fantomes.armure(mc.player, 0) == 20);
				x.getInput().pressKey(o -> o.keyDrop);
				x.getInput().pressKey(o -> o.keySwapOffhand);
				x.waitTicks(4);
				// Échange avec un présentoir d'armure
				var stand = x.computeOnClient(mc -> fr.antoine.mirage.Decor.liste().stream().filter(e -> e instanceof net.minecraft.world.entity.decoration.ArmorStand).map(e -> (net.minecraft.world.entity.decoration.ArmorStand) e).filter(e -> e.getY() < -59.5).findFirst().orElseThrow());
				var porte = x.computeOnClient(mc -> stand.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).copy());
				x.runOnClient(mc -> { Fantomes.vider(); mc.player.setPos(stand.getX(), -60, stand.getZ() + 2); mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, stand.position().add(0, 1.2, 0)); });
				x.waitTicks(4);
				x.getInput().pressMouse(1);
				x.waitTicks(4);
				photo("stash_armure");
				verifier("armure échangée", mc -> Fantomes.a(38) && ItemStack.isSameItemSameComponents(Fantomes.voir(38, ItemStack.EMPTY), porte));
				int apres = s.computeOnServer(sv -> { int n = 0; for (ItemStack a : sv.getPlayerList().getPlayers().get(0).getInventory()) n += a.getCount(); return n; });
				if (vrais != apres || vrai(s).distanceTo(corps) > .01) throw new AssertionError("le vrai joueur a changé : " + vrais + " / " + apres);
				// Enregistrée puis relue : décor et caves compris
				int decor = x.computeOnClient(mc -> fr.antoine.mirage.Decor.nombre());
				x.runOnClient(mc -> { String f = Schemas.enregistrer(mc.level); var p1 = Schemas.lire(mc.level, f); java.nio.file.Files.delete(Schemas.DOSSIER.resolve(f)); if (Math.abs(p1.entites().size() - decor) > 1 || p1.sol() != 1) throw new AssertionError("décor perdu : " + p1.entites().size() + " / " + decor + ", sol " + p1.sol()); });
				x.runOnClient(mc -> { Fantomes.vider(); fr.antoine.mirage.Corps.revenir(mc.player); Blocs.enleverSchema(mc.level); });
				x.waitTicks(10);
				verifier("tout est parti", mc -> fr.antoine.mirage.Decor.nombre() == 0 && !Blocs.enferme() && mc.player.position().distanceTo(corps) < .2);
				if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("xaeroworldmap")) {
					x.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_M);
					x.waitTicks(10);
					verifier("la carte s'ouvre dehors", mc -> mc.screen != null && mc.screen.getClass().getName().contains("GuiMap"));
					fermer();
				}
			});
			etape("la base pousse autour du joueur, gestes dans la base", () -> {
				x.runOnClient(mc -> { Blocs.enleverSchema(mc.level); Fantomes.vider(); Cfg.c.vague = true; Cfg.c.fichier = "cathedrale.schem"; });
				s.runCommand("tp @a 0.5 -60 0.5 20 5");
				// Sous la base, l'herbe va regagner cette terre : le mod doit rendre le monde tel qu'il est devenu.
				s.runCommand("fill -14 -61 -14 14 -61 -4 minecraft:dirt");
				x.waitTicks(15);
				Vec3 corps = vrai(s);
				int[] avant = x.computeOnClient(mc -> releve(mc.level));
				s.runCommand("gamerule random_tick_speed 300");
				x.getInput().pressKey(Mirage.BASE);
				x.waitTick();
				verifier("la vague part", mc -> fr.antoine.mirage.Vague.monte() && Blocs.positionCachee());
				suivre("serveur", 0);
				x.waitTicks(4);
				if (vrai(s).distanceTo(corps) > .01 || vu().distanceTo(corps) > .01) throw new AssertionError("quelqu'un a bougé : " + vrai(s) + " / " + vu());
				photo("cathedrale_serveur");
				// Coffre de l'Ender : trois rangées de boîtes, et le même contenu dans tous
				for (int k = 0; k < 2; k++) {
					int n = k;
					BlockPos e = x.computeOnClient(mc -> { List<BlockPos> l = new ArrayList<>(); for (BlockPos a : BlockPos.betweenClosed(mc.player.blockPosition().offset(-40, 0, -40), mc.player.blockPosition().offset(40, 3, 40))) if (mc.level.getBlockState(a).is(Blocks.ENDER_CHEST)) l.add(a.immutable()); return l.get(n * (l.size() - 1)); });
					x.runOnClient(mc -> { var d = mc.level.getBlockState(e).getValue(net.minecraft.world.level.block.EnderChestBlock.FACING); mc.player.setPos(e.getX() + .5 + d.getStepX() * 2.4, -60, e.getZ() + .5 + d.getStepZ() * 2.4); });
					x.waitTicks(3);
					regarder(e);
					x.getInput().pressMouse(1);
					x.waitTicks(8);
					verifier("coffre de l'Ender ouvert", mc -> mc.screen instanceof FauxCoffre f && f.getMenu().getRowCount() == 3 && f.getMenu().getSlot(0).getItem().is(n == 0 ? Items.BLACK_SHULKER_BOX : Items.DIRT));
					if (k == 0) { photo("coffre_ender"); x.runOnClient(mc -> ((FauxCoffre) mc.screen).getMenu().getSlot(0).set(new ItemStack(Items.DIRT))); }
					x.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
					x.waitTicks(4);
				}
				x.runOnClient(mc -> fr.antoine.mirage.Coffres.refaire());
				// Bougie : éteinte puis rallumée à la main
				BlockPos b = x.computeOnClient(mc -> { for (BlockPos a : BlockPos.betweenClosed(mc.player.blockPosition().offset(-40, 0, -60), mc.player.blockPosition().offset(40, 0, 60))) if (mc.level.getBlockState(a).is(Blocks.CANDLE)) for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) if (mc.level.getBlockState(a.relative(d)).isAir() && mc.level.getBlockState(a.relative(d, 2)).isAir() && mc.level.getBlockState(a.relative(d, 2).above()).isAir() && mc.level.getBlockState(a.relative(d, 2).below()).isSolidRender()) { mc.player.setPos(a.getX() + .5 + d.getStepX() * 2, -60, a.getZ() + .5 + d.getStepZ() * 2); return a.immutable(); } return null; });
				x.waitTicks(3);
				for (int k = 0; k < 2; k++) {
					boolean allumee = k == 1;
					x.runOnClient(mc -> mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, new Vec3(b.getX() + .5, b.getY() + .2, b.getZ() + .5)));
					x.waitTicks(3);
					x.getInput().pressMouse(1);
					x.waitTicks(4);
					verifier(allumee ? "bougie rallumée" : "bougie éteinte", mc -> mc.level.getBlockState(b).getValue(net.minecraft.world.level.block.CandleBlock.LIT) == allumee);
				}
				// Panneau : posé, écrit, relu ; le serveur n'en sait rien
				x.runOnClient(mc -> { Fantomes.mettre(mc.player.getInventory(), mc.player.getInventory().getSelectedSlot(), new ItemStack(Items.PALE_OAK_SIGN, 3)); mc.player.setXRot(55); });
				x.waitTicks(3);
				BlockPos q = x.computeOnClient(mc -> ((net.minecraft.world.phys.BlockHitResult) mc.hitResult).getBlockPos().above());
				x.getInput().pressMouse(1);
				x.waitTicks(4);
				verifier("éditeur de panneau", mc -> mc.screen instanceof net.minecraft.client.gui.screens.inventory.SignEditScreen);
				x.getInput().typeChars("Coucou");
				x.waitTicks(2);
				photo("panneau_editeur");
				x.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
				x.waitTicks(4);
				verifier("texte gardé", mc -> mc.screen == null && mc.level.getBlockEntity(q) instanceof net.minecraft.world.level.block.entity.SignBlockEntity e && e.getFrontText().getMessage(0, false).getString().equals("Coucou"));
				if (!s.computeOnServer(sv -> sv.overworld().getBlockState(q).isAir() && sv.getPlayerList().getPlayers().size() == 1)) throw new AssertionError("le serveur a vu le panneau");
				photo("panneau_pose");
				// Retour : même place, même regard, même terrain
				x.getInput().pressKey(Mirage.BASE);
				x.waitTick();
				suivre("serveur_retour", 0);
				x.waitTicks(20);
				if (vrai(s).distanceTo(corps) > .05 || vu().distanceTo(corps) > .05) throw new AssertionError("pas revenu : " + vrai(s) + " / " + vu());
				verifier("regard rendu", mc -> Math.abs(mc.player.getYRot() - 20) < .1 && !Blocs.posee() && !Blocs.positionCachee());
				s.runCommand("gamerule random_tick_speed 3");
				x.waitTicks(20);
				verifier("plus aucun faux bloc", mc -> !Blocs.actif);
				if (memeTerrain(s, avant) == 0) throw new AssertionError("l'herbe n'a pas repoussé : essai sans valeur");
				x.runOnClient(mc -> { Cfg.c.vague = false; Fantomes.vider(); });
			});
			etape("/tpaccept mène à la fausse base", () -> {
				x.runOnClient(mc -> { Cfg.c.tp = true; Cfg.c.tpVersBase = true; Simulation.demandeTp(); });
				x.waitTicks(3);
				photo("tp_demande");
				taper("/tpaccept");
				x.waitFor(mc -> Blocs.enferme() && !fr.antoine.mirage.Fondu.actif(), 400);
				photo("tp_arrivee");
				x.runOnClient(mc -> { Cfg.c.tp = false; fr.antoine.mirage.Corps.revenir(mc.player); Blocs.enleverSchema(mc.level); });
				x.waitTicks(10);
			});
			etape("tableau du serveur", () -> {
				String[][] l = {{"$ ", "green", "Money ", "1.2M"}, {"★ ", "light_purple", "Shards ", "100"}, {"🗡 ", "red", "Kills ", "3"}, {"☠ ", "gold", "Deaths ", "4"}, {"⌛ ", "aqua", "Keyall ", "23m 4s"}, {"⌚ ", "yellow", "Playtime ", "2d 3h"}, {"🪓 ", "blue", "Team ", "VraieTeam"}};
				s.runCommand("scoreboard objectives add t dummy {text:\"SMP Test\",color:\"aqua\",bold:true}");
				s.runCommand("scoreboard objectives setdisplay sidebar t");
				s.runCommand("scoreboard objectives modify t numberformat blank");
				for (int i = 0; i < l.length; i++) {
					s.runCommand("scoreboard players set l" + i + " t " + (20 - i));
					s.runCommand("scoreboard players display name l" + i + " t [{text:\"" + l[i][0] + "\",color:\"" + l[i][1] + "\"},{text:\"" + l[i][2] + "\",color:\"white\"},{text:\"" + l[i][3] + "\",color:\"" + l[i][1] + "\"}]");
				}
				x.waitTicks(8);
				photo("tableau_vrai");
				x.runOnClient(mc -> { Cfg.c.stats = true; Cfg.c.montant = 67e12; });
				x.waitTicks(90);
				photo("tableau_faux");
				x.runOnClient(mc -> {
					String[][] cas = {{"$ Money 1.2M", "$ Money 67T"}, {"★ Shards 100", "★ Shards 14K"}, {"☠ Deaths: 4", "☠ Deaths: 1411"}, {"⌚ Playtime 2d 3h", "⌚ Playtime 87d 4h"}, {"⌛ Keyall 23m", "⌛ Keyall 23m"}, {"ᴋɪʟʟꜱ 3", "ᴋɪʟʟꜱ 1234"}, {"Argent : $1,250.50", "Argent : $67T"}, {"play.serveur.net", "play.serveur.net"}, {"24/12/26", "24/12/26"}};
					for (String[] k : cas) {
						String r = fr.antoine.mirage.Tableau.ligne(net.minecraft.network.chat.Component.literal(k[0])).getString();
						if (!r.equals(k[1])) throw new AssertionError(k[0] + " → " + r + " (attendu " + k[1] + ")");
					}
					var glyphe = net.minecraft.network.chat.Component.literal("\uE123 ").withStyle(net.minecraft.ChatFormatting.GOLD).append(net.minecraft.network.chat.Component.literal("4").withStyle(net.minecraft.ChatFormatting.WHITE));
					String r = fr.antoine.mirage.Tableau.ligne(glyphe).getString();
					if (!r.equals("\uE123 1411")) throw new AssertionError("icône de pack : " + r);
				});
			});
		}
	}

	/** Hauteur des pieds dans le monde de la galerie : assez de terre dessous pour les caves. */
	private static final int G = 1;

	private static void sol(net.minecraft.client.gui.screens.worldselection.WorldCreationUiState ui) {
		boolean plage = System.getProperty("mirage.test", "").equals("vague") || System.getProperty("mirage.test", "").equals("film");
		if (!plage && !System.getProperty("mirage.test", "").equals("galerie") && !System.getProperty("mirage.test", "").equals("apercus")) return;
		ui.updateDimensions((r, d) -> {
			var g = net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings.getDefault(r.lookupOrThrow(net.minecraft.core.registries.Registries.BIOME), r.lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET), r.lookupOrThrow(net.minecraft.core.registries.Registries.PLACED_FEATURE));
			g.getLayersInfo().clear();
			if (plage) g.getLayersInfo().addAll(List.of(new net.minecraft.world.level.levelgen.flat.FlatLayerInfo(1, Blocks.BEDROCK), new net.minecraft.world.level.levelgen.flat.FlatLayerInfo(57, Blocks.STONE), new net.minecraft.world.level.levelgen.flat.FlatLayerInfo(3, Blocks.SANDSTONE), new net.minecraft.world.level.levelgen.flat.FlatLayerInfo(4, Blocks.SAND)));
			else g.getLayersInfo().addAll(List.of(new net.minecraft.world.level.levelgen.flat.FlatLayerInfo(1, Blocks.BEDROCK), new net.minecraft.world.level.levelgen.flat.FlatLayerInfo(60, Blocks.STONE), new net.minecraft.world.level.levelgen.flat.FlatLayerInfo(3, Blocks.DIRT), new net.minecraft.world.level.levelgen.flat.FlatLayerInfo(1, Blocks.GRASS_BLOCK)));
			g.updateLayers();
			return d.replaceOverworldGenerator(r, new net.minecraft.world.level.levelgen.FlatLevelSource(g));
		});
	}

	private static final int LARGE = 62, HAUT = 90;

	/** Tous les blocs autour du départ, colonne par colonne. */
	private static int[] releve(net.minecraft.world.level.Level l) {
		int bas = l.getMinY(), i = 0;
		int[] r = new int[(2 * LARGE + 1) * (2 * LARGE + 1) * (HAUT - bas)];
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int a = -LARGE; a <= LARGE; a++) for (int b = -LARGE; b <= LARGE; b++) for (int y = bas; y < HAUT; y++) r[i++] = net.minecraft.world.level.block.Block.getId(l.getBlockState(p.set(a, y, b)));
		return r;
	}

	/** Le terrain doit être rendu à l'identique, sauf là où le serveur l'a vraiment changé entre-temps (herbe broutée, plante qui pousse). */
	private int memeTerrain(TestServerContext s, int[] avant) {
		int[] apres = x.computeOnClient(mc -> releve(mc.level));
		if (java.util.Arrays.equals(avant, apres)) return 0;
		int[] vrai = s.computeOnServer(sv -> releve(sv.overworld()));
		int bas = x.computeOnClient(mc -> mc.level.getMinY()), h = HAUT - bas, changes = 0, faux = 0;
		StringBuilder l = new StringBuilder();
		for (int i = 0; i < apres.length; i++) {
			if (apres[i] == avant[i]) continue;
			boolean normal = apres[i] == vrai[i];
			if (normal) changes++; else faux++;
			if (normal ? changes > 6 : faux > 12) continue;
			l.append(normal ? "\n  changé par le serveur " : "\n  FAUX ").append(i / h / (2 * LARGE + 1) - LARGE).append(' ').append(i % h + bas).append(' ').append(i / h % (2 * LARGE + 1) - LARGE).append(" : ");
			for (int e : new int[]{avant[i], apres[i], vrai[i]}) l.append(net.minecraft.world.level.block.Block.stateById(e)).append(" / ");
		}
		System.out.println("[MIRAGE-TEST] terrain : " + changes + " cases changées par le serveur, " + faux + " mal rendues (avant / après / serveur)" + l);
		if (faux > 0) throw new AssertionError(faux + " cases du terrain mal rendues");
		return changes;
	}

	private int suivre(String nom, int photos) {
		int n = 0;
		for (; n < 400 && x.computeOnClient(mc -> fr.antoine.mirage.Vague.active()); n++) { if (n < photos) photo(String.format("vague_%s_%02d", nom, n)); if (Boolean.getBoolean("mirage.trace")) System.out.println("[MIRAGE-TEST] " + n + " " + x.computeOnClient(mc -> mc.levelRenderer.getSectionStatistics() + " vide " + mc.levelRenderer.hasRenderedAllSections() + " " + fr.antoine.mirage.Vague.etat())); x.waitTick(); }
		if (n >= 400) throw new AssertionError("la vague ne finit pas");
		return n;
	}

	/** La scène de la vidéo : une plage, la base qui pousse autour du joueur vu de face, puis qui s'en va. */
	private void vague(TestServerContext s) {
		s.runCommand("gamemode survival @a");
		s.runCommand("time set 6000");
		s.runCommand("gamerule random_tick_speed 0");
		s.runCommand("tp @a 0.5 " + G + " 0.5 35 8");
		x.waitTicks(10);
		int[][] arbres = {{-14, 16}, {-6, 21}, {3, 18}, {12, 22}, {19, 12}, {-21, 8}, {8, -16}, {-10, -19}, {24, -4}, {-26, -8}, {0, 30}, {16, 32}, {-18, 30}, {30, 22}, {-34, 20}};
		for (int[] a : arbres) s.runCommand("place feature minecraft:" + (a[0] % 2 == 0 ? "mega_jungle_tree " : "jungle_tree ") + a[0] + " " + G + " " + a[1]);
		s.runCommand("fill -9 1 6 -4 1 9 minecraft:sandstone");
		s.runCommand("kill @e[type=item]");
		x.runOnClient(mc -> { Cfg.c.toutCouper(); Cfg.c.vague = true; Cfg.enregistrer(); mc.options.renderDistance().set(8); });
		x.waitTicks(30);
		String fichier = System.getProperty("mirage.bases", "stash_quartz");
		for (String f : fichier.split("[|]")) for (var camera : !fichier.contains("|") ? net.minecraft.client.CameraType.values() : new net.minecraft.client.CameraType[]{net.minecraft.client.CameraType.THIRD_PERSON_FRONT}) etape(f + " " + camera, () -> {
			String nom = f + "_" + camera.ordinal();
			boolean photos = camera == net.minecraft.client.CameraType.THIRD_PERSON_FRONT && !fichier.contains("|");
			s.runCommand("tp @a 0.5 " + G + " 0.5 35 8");
			x.waitTicks(6);
			x.runOnClient(mc -> { mc.options.setCameraType(camera); Cfg.c.fichier = Schemas.fichiers().stream().filter(n -> n.startsWith(f + ".")).findFirst().orElseThrow(); });
			x.waitTicks(4);
			int[] avant = x.computeOnClient(mc -> releve(mc.level));
			photo("vague_" + nom + "_avant");
			Vec3 v0 = vu();
			long t = System.nanoTime();
			x.getInput().pressKey(Mirage.BASE);
			x.waitTick();
			System.out.println("[MIRAGE-TEST] " + nom + " : premier tour en " + (System.nanoTime() - t) / 1_000_000 + " ms");
			verifier("la vague part", mc -> fr.antoine.mirage.Vague.monte());
			int n = suivre(nom + "_monte", photos ? 40 : 0);
			System.out.println("[MIRAGE-TEST] " + nom + " : montée en " + n + " tours, au pire " + fr.antoine.mirage.Vague.pire + " µs par tour et " + fr.antoine.mirage.Vague.pireImage + " µs par image");
			x.waitTicks(3);
			photo("vague_" + nom + "_pleine");
			Vec3 v1 = vu();
			if (v1.distanceTo(v0) > .01) throw new AssertionError("le joueur a bougé : " + v0 + " → " + v1);
			verifier("pas de fondu noir", mc -> !fr.antoine.mirage.Fondu.actif() && Blocs.posee());
			boolean devant = x.computeOnClient(mc -> !fr.antoine.mirage.Corps.decale());
			if (devant) { System.out.println("[MIRAGE-TEST] " + nom + " : sans salle, posée devant"); if (!f.startsWith("creer_")) throw new AssertionError("le personnage n'est pas dans la base"); }
			String trou = x.computeOnClient(mc -> Blocs.enferme() + " " + Blocs.trou(mc.level));
			if (!devant && !trou.equals("true null")) throw new AssertionError("extérieur visible : " + trou);
			// On se promène, puis la même touche rend le terrain.
			if (!devant) x.getInput().holdKeyFor(o -> o.keyUp, 25);
			x.runOnClient(mc -> mc.player.setYRot(mc.player.getYRot() + 70));
			x.waitTicks(2);
			photo("vague_" + nom + "_promenade");
			double loin = vu().distanceTo(v0);
			x.getInput().pressKey(Mirage.BASE);
			x.waitTick();
			verifier("la vague redescend", mc -> fr.antoine.mirage.Vague.active() && !fr.antoine.mirage.Vague.monte());
			float cap = x.computeOnClient(mc -> mc.player.getYRot());
			if (vu().distanceTo(v0) > .3 || loin > .7 && Math.abs(cap - 35) > .1) throw new AssertionError("pas revenu au personnage : " + vu() + " cap " + cap + " (promenade " + loin + ")");
			n = suivre(nom + "_descend", photos ? 40 : 0);
			System.out.println("[MIRAGE-TEST] " + nom + " : promenade de " + String.format("%.1f", loin) + " blocs, descente en " + n + " tours, au pire " + fr.antoine.mirage.Vague.pire + " µs par tour et " + fr.antoine.mirage.Vague.pireImage + " µs par image");
			x.waitTicks(3);
			photo("vague_" + nom + "_apres");
			verifier("plus rien d'affiché", mc -> !Blocs.actif && !Blocs.posee() && fr.antoine.mirage.Decor.nombre() == 0 && !fr.antoine.mirage.Corps.decale());
			memeTerrain(s, avant);
			if (vu().distanceTo(v0) > .3) throw new AssertionError("le joueur est tombé : " + vu());
		});
		x.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
	}

	/** Démonstration image par image : la plage, la base qui pousse, un tour d'horizon, le terrain rendu. Format vertical. */
	private void film(TestServerContext s) {
		s.runCommand("gamemode survival @a");
		s.runCommand("time set 6000");
		s.runCommand("gamerule random_tick_speed 0");
		s.runCommand("tp @a 0.5 " + G + " 0.5 35 8");
		x.waitTicks(10);
		int[][] arbres = {{-14, 16}, {-6, 21}, {3, 18}, {12, 22}, {19, 12}, {-21, 8}, {8, -16}, {-10, -19}, {24, -4}, {-26, -8}, {0, 30}, {16, 32}, {-18, 30}, {30, 22}, {-34, 20}, {4, -24}, {13, -26}, {-3, -30}, {20, -19}, {-19, -27}};
		for (int[] a : arbres) s.runCommand("place feature minecraft:" + (a[0] % 2 == 0 ? "mega_jungle_tree " : "jungle_tree ") + a[0] + " " + G + " " + a[1]);
		s.runCommand("kill @e[type=item]");
		x.getInput().resizeWindow(720, 1280);
		String[] f = System.getProperty("mirage.bases", "cathedrale").split("[|]");
		x.runOnClient(mc -> { Cfg.c.toutCouper(); Cfg.c.vague = true; Cfg.c.dureeVague = 1.2; Cfg.c.reculCamera = 5; Cfg.c.fichier = f[0] + ".schem"; Cfg.enregistrer(); mc.options.renderDistance().set(8); mc.options.fov().set(105); mc.options.guiScale().set(3); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT); });
		x.waitTicks(60);
		int[] n = {0};
		Runnable image = () -> photo(String.format("film_%04d", n[0]++));
		// Une image = 1/30 s de vague, puis on laisse le moteur de rendu finir : c'est ce qu'affiche une machine qui suit.
		Runnable pas = () -> {
			x.runOnClient(mc -> fr.antoine.mirage.Vague.cadence = 1000 / 30.0);
			x.waitTick();
			x.runOnClient(mc -> fr.antoine.mirage.Vague.cadence = 0);
			x.waitTicks(3);
			x.waitFor(mc -> mc.levelRenderer.hasRenderedAllSections(), 400);
			image.run();
		};
		image.run();
		for (int k = 0; k < f.length; k++) {
			x.runOnClient(mc -> fr.antoine.mirage.Vague.cadence = 0);
			if (k > 0) { String g = f[k] + ".schem"; x.runOnClient(mc -> Blocs.faireDisparaitre()); while (x.computeOnClient(mc -> fr.antoine.mirage.Vague.active())) pas.run(); x.runOnClient(mc -> Schemas.apparaitre(g)); }
			else x.getInput().pressKey(Mirage.BASE);
			x.waitTick();
			while (x.computeOnClient(mc -> fr.antoine.mirage.Vague.active())) pas.run();
			System.out.println("[MIRAGE-TEST] montée finie à l'image " + n[0]);
			x.waitTicks(5);
			for (int i = 0; i < 66; i++) { int p = i; x.runOnClient(mc -> { float a = p / 65f, e = a * a * (3 - 2 * a); mc.player.setYRot(35 + 360 * e); mc.player.setXRot(8 - 18 * (float) Math.sin(Math.PI * e)); mc.player.setOldPosAndRot(); mc.player.yBodyRot = mc.player.yBodyRotO = mc.player.yHeadRot = mc.player.yHeadRotO = mc.player.getYRot(); }); image.run(); }
			x.runOnClient(mc -> { mc.player.setYRot(35); mc.player.setXRot(8); });
			System.out.println("[MIRAGE-TEST] tour fini à l'image " + n[0]);
		}
		x.getInput().pressKey(Mirage.BASE);
		x.waitTick();
		while (x.computeOnClient(mc -> fr.antoine.mirage.Vague.active())) pas.run();
		x.waitTicks(10);
		image.run();
		x.runOnClient(mc -> fr.antoine.mirage.Vague.cadence = -1);
		System.out.println("[MIRAGE-TEST] film : " + n[0] + " images");
	}

	/** Images du menu : une vue par base, cadrée à la main (avance, hauteur, tangage), « dehors » pour celles qui se voient mieux de l'extérieur. */
	private void apercus(TestServerContext s) {
		s.runCommand("gamemode spectator @a");
		s.runCommand("time set 6000");
		x.getInput().resizeWindow(1152, 648);
		x.runOnClient(mc -> { Cfg.c.toutCouper(); Cfg.enregistrer(); mc.options.hideGui = true; mc.options.renderDistance().set(8); mc.options.fov().set(88); });
		java.util.Map<String, double[]> cadres = new java.util.HashMap<>();
		cadres.put("bunker", new double[]{0, 1, 4}); cadres.put("coffre_fort", new double[]{0, .6, 0}); cadres.put("ferme_a_spawners", new double[]{0, 1.5, 4}); cadres.put("salle_de_stockage", new double[]{0, .4, 0}); cadres.put("temple_cerisier", new double[]{0, 1, -4});
		cadres.put("cathedrale", new double[]{0, 2, -9});
		cadres.put("creer_deepdark", new double[]{0, .4, 2}); cadres.put("creer_farex", new double[]{0, .2, 0}); cadres.put("creer_tuf", new double[]{0, 1, 4}); cadres.put("creer_blanc", new double[]{0, 1, 4});
		for (String f : x.computeOnClient(mc -> Schemas.fichiers())) if (java.util.Arrays.stream(System.getProperty("mirage.bases", "").split("[|]")).anyMatch(f::startsWith)) etape(f, () -> {
			String n = f.replaceAll("[.](schem|litematic)$", "");
			s.runCommand("tp @a 0.5 " + G + " 0.5 0 0");
			x.waitTicks(4);
			if (List.of("chateau", "pyramide", "tour_de_mage", "villa_moderne", "chalet", "creer_speedyrko", "creer_regear_drdonut", "creer_regear_ice", "creer_regear_imain", "creer_regear_mini").contains(n)) {
				x.runOnClient(mc -> Schemas.poser(mc.level, mc.player, f, true));
				x.waitTicks(10);
				String vue = x.computeOnClient(mc -> {
					int[] m = {99, 99, 99, -99, -99, -99};
					for (int i = -50; i <= 50; i++) for (int j = G; j <= G + 70; j++) for (int k = 0; k <= 96; k++) if (Blocs.estSchema(new BlockPos(i, j, k))) { m[0] = Math.min(m[0], i); m[1] = Math.min(m[1], j); m[2] = Math.min(m[2], k); m[3] = Math.max(m[3], i); m[4] = Math.max(m[4], j); m[5] = Math.max(m[5], k); }
					double w = m[3] - m[0], h = m[4] - G, p = m[5] - m[2], cx = (m[0] + m[3]) / 2.0, cz = (m[2] + m[5]) / 2.0, e = Math.max(w, Math.max(p, h));
					double X = cx - w * .42 - e * .1, Y = G + h * .5 + e * .08, Z = m[2] - e * .14 - 2, dx = cx + w * .04 - X, dy = G + h * .36 - Y, dz = cz - p * .1 - Z;
					return String.format(java.util.Locale.ROOT, "tp @a %.1f %.1f %.1f %.1f %.1f", X, Y - 1.6, Z, Math.toDegrees(Math.atan2(-dx, dz)), -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
				});
				s.runCommand(vue);
			} else {
				x.runOnClient(mc -> { if (!Schemas.arriver(f)) throw new AssertionError("illisible"); });
				x.waitTicks(8);
				double[] c = cadres.getOrDefault(n, n.startsWith("stash_") ? new double[]{0, 2, -7} : new double[]{4, 4, 9});
				x.runOnClient(mc -> { avancer(mc, 1, (int) c[0]); mc.player.setPos(mc.player.getX(), mc.player.getY() + c[1], mc.player.getZ()); mc.player.setOldPosAndRot(); mc.player.setXRot((float) c[2]); });
			}
			x.waitTicks(12);
			x.waitFor(mc -> !fr.antoine.mirage.Fondu.actif() && mc.levelRenderer.hasRenderedAllSections(), 1200);
			x.waitTicks(10);
			x.waitFor(mc -> mc.levelRenderer.hasRenderedAllSections(), 1200);
			photo("apercu_" + n);
			x.runOnClient(mc -> { fr.antoine.mirage.Corps.revenir(mc.player); Blocs.enleverSchema(mc.level); });
			x.waitTicks(3);
		});
	}

	private void galerie(TestServerContext s) {
		s.runCommand("gamemode spectator @a");
		s.runCommand("time set 6000");
		x.runOnClient(mc -> { Cfg.c.toutCouper(); Cfg.enregistrer(); mc.options.hideGui = true; mc.options.renderDistance().set(8); });
		List<String> l = x.computeOnClient(mc -> Schemas.fichiers());
		String filtre = System.getProperty("mirage.bases", "");
		boolean dehors = Boolean.getBoolean("mirage.dehors");
		if (filtre.isEmpty() && l.size() < 17) throw new AssertionError("bases manquantes : " + l);
		for (String f : l) if (java.util.Arrays.stream(filtre.split("[|]")).anyMatch(f::startsWith)) etape(f, () -> {
			String n = f.replaceAll("[.](schem|litematic|nbt)$", "").replace('/', '_');
			s.runCommand("tp @a 0.5 " + G + " 0.5 0 0");
			x.waitTicks(4);
			if (dehors) {
				x.runOnClient(mc -> Schemas.poser(mc.level, mc.player, f, true));
				x.waitTicks(10);
				// De trois quarts, à une distance qui dépend de la taille.
				String vue = x.computeOnClient(mc -> {
					int[] m = {99, 99, 99, -99, -99, -99};
					for (int i = -50; i <= 50; i++) for (int j = G - 30; j <= G + 70; j++) for (int k = 0; k <= 96; k++) if (Blocs.estSchema(new BlockPos(i, j, k))) { m[0] = Math.min(m[0], i); m[1] = Math.min(m[1], j); m[2] = Math.min(m[2], k); m[3] = Math.max(m[3], i); m[4] = Math.max(m[4], j); m[5] = Math.max(m[5], k); }
					double w = m[3] - m[0], h = m[4] - G, p = m[5] - m[2], cx = (m[0] + m[3]) / 2.0, cz = (m[2] + m[5]) / 2.0, e = Math.max(w, p);
					double X = cx - w * .5 - e * .12 - 3, Y = G + h * .72 + e * .16 + 3, Z = m[2] - e * .2 - 3, dx = cx + w * .02 - X, dy = G + h * .32 - Y - 1.6, dz = cz - p * .16 - Z;
					return String.format(java.util.Locale.ROOT, "tp @a %.1f %.1f %.1f %.1f %.1f", X, Y, Z, Math.toDegrees(Math.atan2(-dx, dz)), -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz))));
				});
				s.runCommand(vue);
				x.waitTicks(25);
				photo("ext_" + n);
				verifier("façade visible du dehors", mc -> !Blocs.enferme());
				s.runCommand("tp @a 0.5 " + G + " 0.5 0 0");
				x.waitTicks(3);
			}
			x.runOnClient(mc -> { if (!Schemas.arriver(f)) throw new AssertionError("illisible"); });
			x.waitTicks(8);
			verifier("extérieur caché", mc -> Blocs.enferme());
			x.waitFor(mc -> !fr.antoine.mirage.Fondu.actif(), 400);
			String bilan = x.computeOnClient(mc -> {
				int coffres = 0, distrib = 0;
				for (BlockPos p : BlockPos.betweenClosed(-50, G - 30, -50, 50, G + 60, 50)) if (Blocs.estSchema(p)) { var b = mc.level.getBlockState(p); if (b.is(Blocks.CHEST) || b.is(Blocks.BARREL)) coffres++; if (b.getBlock() instanceof net.minecraft.world.level.block.DispenserBlock) distrib++; }
				return Blocs.nombreSchema() + " blocs, " + coffres + " coffres, " + distrib + " distributeurs, décor " + fr.antoine.mirage.Decor.nombre() + ", arrivée " + mc.player.blockPosition().toShortString() + " cap " + (int) mc.player.getYRot();
			});
			System.out.println("[MIRAGE-TEST] " + n + " : " + bilan);
			String trou = x.computeOnClient(mc -> String.valueOf(Blocs.trou(mc.level)));
			if (!trou.equals("null")) throw new AssertionError("on voit dehors par " + trou);
			photo("a_" + n);
			// Au milieu de la salle, en hauteur, puis demi-tour depuis le fond.
			x.runOnClient(mc -> { avancer(mc, .35, 40); monter(mc, 9); mc.player.setXRot(24); });
			x.waitTicks(4);
			photo("b_" + n);
			x.runOnClient(mc -> { avancer(mc, 1, 60); mc.player.setYRot(mc.player.getYRot() + 180); mc.player.setXRot(6); });
			x.waitTicks(4);
			photo("c_" + n);
			BlockPos t = x.computeOnClient(mc -> {
				BlockPos mieux = null;
				for (BlockPos p : BlockPos.betweenClosed(-50, G - 30, -50, 50, G + 60, 50)) {
					var b = mc.level.getBlockState(p).getBlock();
					if ((b instanceof net.minecraft.world.level.block.NoteBlock || b instanceof net.minecraft.world.level.block.ButtonBlock) && Blocs.estSchema(p) && fr.antoine.mirage.Regear.station(mc.level, p)) { mieux = p.immutable(); if (b instanceof net.minecraft.world.level.block.ButtonBlock) break; }
				}
				return mieux;
			});
			if (t != null) {
				x.runOnClient(mc -> { mc.options.hideGui = false; Fantomes.vider(); fr.antoine.mirage.Coffres.utiliser(mc.level, t, mc.level.getBlockState(t)); });
				x.waitTicks(24);
				x.runOnClient(mc -> {
					// Un endroit libre d'où l'on voit vraiment le déclencheur.
					net.minecraft.world.phys.Vec3 cible = net.minecraft.world.phys.Vec3.atCenterOf(t), mieux = null;
					for (BlockPos q : BlockPos.betweenClosed(t.offset(-5, -2, -5), t.offset(5, 2, 5))) {
						net.minecraft.world.phys.Vec3 o = net.minecraft.world.phys.Vec3.atCenterOf(q);
						if (!mc.level.getBlockState(q).isAir() || o.distanceTo(cible) < 1.9) continue;
						var h = mc.level.clip(new net.minecraft.world.level.ClipContext(o, cible, net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, mc.player));
						if (h.getBlockPos().equals(t) && (mieux == null || Math.abs(o.distanceTo(cible) - 3.2) < Math.abs(mieux.distanceTo(cible) - 3.2))) mieux = o;
					}
					if (mieux == null) return;
					net.minecraft.world.phys.Vec3 v = cible.subtract(mieux);
					mc.player.setPos(mieux.x, mieux.y - mc.player.getEyeHeight(), mieux.z);
					mc.player.setOldPosAndRot();
					mc.player.setYRot((float) Math.toDegrees(Math.atan2(-v.x, v.z)));
					mc.player.setXRot((float) -Math.toDegrees(Math.atan2(v.y, Math.hypot(v.x, v.z))));
				});
				x.waitTicks(40);
				photo("r_" + n);
				verifier("auto regear", mc -> Fantomes.a(36) && Fantomes.a(37) && Fantomes.a(38) && Fantomes.a(39) && Fantomes.voir(40, ItemStack.EMPTY).is(Items.TOTEM_OF_UNDYING) && Fantomes.a(0) && Fantomes.a(35));
				x.runOnClient(mc -> {
					mc.options.hideGui = true;
					Fantomes.vider();
					// La salle de la station, vue de loin et d'un peu plus haut.
					var mieux = net.minecraft.core.Direction.NORTH;
					int long_ = 0;
					for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) { int k = 1; while (k < 24 && mc.level.getBlockState(t.relative(d, k)).getCollisionShape(mc.level, t).isEmpty() && mc.level.getBlockState(t.relative(d, k).above()).getCollisionShape(mc.level, t).isEmpty()) k++; if (k > long_) { long_ = k; mieux = d; } }
					BlockPos q = t.relative(mieux, Math.max(1, long_ - 2));
					int h = 0;
					while (h < 2 && mc.level.getBlockState(q.above(h + 2)).isAir()) h++;
					mc.player.setPos(q.getX() + .5, q.getY() - .6 + h, q.getZ() + .5);
					mc.player.setOldPosAndRot();
					mc.player.setYRot(mieux.getOpposite().toYRot());
					mc.player.setXRot(10);
				});
				x.waitTicks(3);
				photo("s_" + n);
			} else System.out.println("[MIRAGE-TEST] " + n + " : pas de station");
			x.runOnClient(mc -> Blocs.enleverSchema(mc.level));
			x.waitTicks(3);
		});
	}

	/** Avance d'une fraction de la salle devant soi, sans traverser de mur. */
	private static void avancer(Minecraft mc, double part, int max) {
		var d = net.minecraft.core.Direction.fromYRot(mc.player.getYRot());
		BlockPos p = mc.player.blockPosition();
		int n = 0;
		while (n < max && mc.level.getBlockState(p.relative(d, n + 1)).getCollisionShape(mc.level, p).isEmpty() && mc.level.getBlockState(p.relative(d, n + 1).above()).getCollisionShape(mc.level, p).isEmpty() && Blocs.dansLaBase(net.minecraft.world.phys.Vec3.atCenterOf(p.relative(d, n + 2)), 0)) n++;
		n = (int) (n * part);
		mc.player.setPos(p.getX() + .5 + d.getStepX() * n, p.getY(), p.getZ() + .5 + d.getStepZ() * n);
		mc.player.setOldPosAndRot();
	}

	private static void monter(Minecraft mc, int max) {
		BlockPos p = mc.player.blockPosition();
		int n = 0;
		while (n < max && mc.level.getBlockState(p.above(n + 2)).getCollisionShape(mc.level, p).isEmpty() && mc.level.getBlockState(p.above(n + 3)).getCollisionShape(mc.level, p).isEmpty()) n++;
		mc.player.setPos(mc.player.getX(), mc.player.getY() + n, mc.player.getZ());
		mc.player.setOldPosAndRot();
	}
}

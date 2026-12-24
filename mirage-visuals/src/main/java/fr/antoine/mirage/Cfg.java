package fr.antoine.mirage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Réglages, enregistrés dans config/mirage.json. */
public class Cfg {
	public static class Echange {
		public String de, vers;
		public double prix;
		public Echange() {}
		public Echange(String de, String vers, double prix) { this.de = de; this.vers = vers; this.prix = prix; }
	}

	// Modules
	public boolean butin = true, solde = true, paiement = true, majSolde = true, stats = true, media = false, skelly = true;
	public boolean elytre = true, schema = true, commandes = false, recettes = true, tp = true;

	// Butin
	public List<Echange> echanges = new ArrayList<>(List.of(
		new Echange("minecraft:copper_chestplate", "minecraft:elytra", 685e6),
		new Echange("minecraft:diamond", "minecraft:netherite_ingot", 18e6),
		new Echange("minecraft:redstone", "minecraft:elytra", 685e6),
		new Echange("minecraft:sand", "minecraft:ancient_debris", 7.7e6)));
	public boolean fauxVendre = true;

	// Argent
	public double montant = 25.8e9;
	public double taxe = 2;
	public boolean alerteVraiPay = true;
	public boolean cadreSolde = true;

	// Statistiques
	public String nom = "", eclats = "14K", eliminations = "1234", morts = "1411", temps = "87j", equipe = "Mirage", region = "EU";
	public boolean sArgent = true, sEclats = true, sEliminations = true, sMorts = true, sTemps = true, sEquipe = false, sCommande = true;

	// Média
	public String pseudoMedia = "", badge = "MEDIA";
	public boolean etiquette = true;

	// Spawners
	public String objetSkelly = "minecraft:spruce_log", nomSkelly = "";
	public double prixSkelly = 1000, debitSkelly = 0.05;

	// Vol
	public boolean fuseeConsommee = true;

	// Schematic
	public String fichier = "palais_amethyste.schem";
	public boolean collisions = true;

	// Commandes (orders)
	public String pseudoCommandes = "";

	// Paiements reçus / demandes de TP
	public double recetteMin = 50e6, recetteMax = 300e6, recetteDelai = 0.6, tpDelai = 1.15;
	public boolean recetteAleatoire = true, recetteCredite = true, tpAleatoire = false;

	// Client
	public String theme = "or";
	public boolean fondIllustre = true, liste = true, messagesAnglais = false;
	public String son = "goutte", musique = "oasis";
	public double volumeSon = 0.7, volumeMusique = 0.25;
	public String chapeau = "aucun", aura = "theme", animation = "repos", voiture = "emeraude", tenue = "minuit";
	public boolean modeLarp = false;

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path CHEMIN = FabricLoader.getInstance().getConfigDir().resolve("mirage.json");
	public static Cfg c = new Cfg();

	public static void charger() {
		try {
			if (Files.exists(CHEMIN)) {
				Cfg lu = GSON.fromJson(Files.readString(CHEMIN), Cfg.class);
				if (lu != null) c = lu;
			}
		} catch (Exception e) {
			Mirage.LOG.warn("Réglages illisibles, valeurs par défaut utilisées", e);
		}
	}

	public static void enregistrer() {
		try {
			Files.createDirectories(CHEMIN.getParent());
			Files.writeString(CHEMIN, GSON.toJson(c));
		} catch (Exception e) {
			Mirage.LOG.warn("Impossible d'enregistrer les réglages", e);
		}
		Apparences.vider();
	}
}

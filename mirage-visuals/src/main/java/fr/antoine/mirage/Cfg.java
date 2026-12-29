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
	// Tout est coupé à l'installation : le jeu reste normal tant qu'on n'a rien choisi.
	public int version;
	public boolean butin, solde, paiement, majSolde, stats, media, skelly, elytre, schema, commandes, recettes, tp;
	/** Le faux /pay a déjà servi : on prévient avant un vrai paiement. */
	public boolean dejaPaiement;

	// Butin
	public List<Echange> echanges = new ArrayList<>(List.of(
		new Echange("minecraft:copper_chestplate", "minecraft:elytra", 685e6),
		new Echange("minecraft:diamond", "minecraft:netherite_ingot", 18e6),
		new Echange("minecraft:redstone", "minecraft:elytra", 685e6),
		new Echange("minecraft:sand", "minecraft:ancient_debris", 7.7e6)));
	public boolean fauxVendre = true, fauxClassement = true, fauxOrdres = true, fauxEncheres = true, sonPaiement = true;
	/** Prix sous le nom des faux objets ; et, en option, écrit sous leur icône. */
	public boolean prixObjets = true, prixIcone = false;
	/** Soldes choisis pour d'autres joueurs (pseudo en minuscules). */
	public java.util.Map<String, Double> soldes = new java.util.TreeMap<>();

	// Argent
	public double montant = 25.8e9;
	public double taxe = 2;
	public boolean alerteVraiPay = true;

	// Statistiques
	public String nom = "", eclats = "14K", eliminations = "1234", morts = "1411", temps = "87d 4h", equipe = "Mirage", region = "EU", blocsPoses = "182K", blocsCasses = "641K", creaturesTuees = "24.1K", depense = "$ 1.2B", vendu = "$ 138B";
	public boolean sArgent = true, sEclats = true, sEliminations = true, sMorts = true, sTemps = true, sEquipe = false, sCommande = true;

	/** Garder le tableau du serveur (icônes comprises) et n'y changer que les valeurs. */
	public boolean tableauServeur = true;
	public boolean statsVivantes = true;
	public double tailleStats = 1, fondStats = .3, hauteurStats = .5;
	/** Minutes jouées depuis que « Temps de jeu » a été saisi. */
	public int minutesJouees;
	/** Argent écrit sous le pseudo, comme sur le serveur (vue F5 et joueurs dont on a choisi le solde). */
	public boolean argentTete = true, eclatsEnJouant = false;

	// Média
	public String pseudoMedia = "", badge = "MEDIA", couleurBadge = "light_purple", grade = "camera";
	public boolean etiquette = true;

	// Spawners
	public String objetSkelly = "minecraft:spruce_log", nomSkelly = "", typeSkelly = "squelette";
	public double prixSkelly = 15e6, debitSkelly = 0.05;

	// Vol
	public boolean fuseeConsommee = true, volReel = false;
	public double puissance = 1.5;

	// Schematic
	public String fichier = "cathedrale.schem";
	public boolean collisions = true, coffresPleins = true, cacherExterieur = true, cacherPosition = true, decor = true;
	/** La base pousse du sol bloc par bloc et repart de la même façon ; durée en secondes. */
	public boolean vague = true, sonVague = true;
	public double dureeVague = 1;
	/** Lumière neutre dans la base, de 0 (seules les lampes éclairent) à 1 (plus aucune ombre). */
	public double clarte = .6;
	/** Distance de la caméra en vue F5 dans la base ; 4 = celle du jeu. */
	public double reculCamera = 4;

	// Auto regear
	public String kit = "cristal";
	public boolean regear = true;

	// Commandes (orders)
	public String pseudoCommandes = "";

	// Paiements reçus / demandes de TP
	public double recetteMin = 50e6, recetteMax = 300e6, recetteDelai = 0.6, tpDelai = 1.15;
	public boolean recetteAleatoire = true, recetteCredite = true, tpAleatoire = false;
	public String typeTp = "ici", typeRecette = "paiements";
	/** « /tpaccept » après une fausse demande : on arrive dans la fausse base choisie. */
	public boolean tpVersBase = true;

	// Client
	public String theme = "or";
	public boolean fondIllustre = true, messagesAnglais = false;
	public String son = "goutte", musique = "oasis";
	public double volumeSon = 0.7, volumeMusique = 0.25;
	public String chapeau = "aucun", aura = "theme", animation = "repos", voiture = "emeraude", tenue = "minuit";
	public boolean modeLarp = false;

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path CHEMIN = FabricLoader.getInstance().getConfigDir().resolve("mirage.json");
	public static Cfg c = new Cfg();

	/** Version des réglages trouvés au lancement, 0 pour une installation neuve. */
	static int ancienne;
	private static boolean enAttente;
	private static long prochaine;

	/** Pour ce qui change souvent (argent, compteurs) : au plus une écriture disque toutes les 5 s. */
	public static void plusTard() { enAttente = true; }
	static void tick() { if (enAttente && System.currentTimeMillis() > prochaine) ecrire(); }
	static void vidanger() { if (enAttente) ecrire(); }

	public void toutCouper() { butin = solde = paiement = majSolde = stats = media = skelly = elytre = schema = commandes = recettes = tp = false; }

	public static void charger() {
		try {
			if (Files.exists(CHEMIN)) {
				Cfg lu = GSON.fromJson(Files.readString(CHEMIN), Cfg.class);
				if (lu != null) c = lu;
				ancienne = c.version;
				if (c.version < 2) { c.toutCouper(); c.dejaPaiement = true; }
				if (c.version < 4) {
					// 1.6.0 : durées et grades comme sur le serveur.
					long t = Texte.lireDuree(c.temps);
					if (t >= 0) c.temps = Texte.duree(t == 87 * 1440 ? t + 240 : t);
					if (c.prixSkelly == 1000) c.prixSkelly = 15e6;
					c.grade = c.badge.isBlank() ? "aucun" : c.badge.equals("MEDIA") ? "camera" : "texte";
				}
				// 1.7.0 : la cathédrale est la première base que fait apparaître la nouvelle touche.
				if (c.version < 5) c.fichier = "cathedrale.schem";
			}
		} catch (Exception e) {
			Mirage.LOG.warn("Réglages illisibles, valeurs par défaut utilisées", e);
		}
	}

	public static void enregistrer() {
		ecrire();
		Apparences.vider();
	}

	private static void ecrire() {
		enAttente = false;
		prochaine = System.currentTimeMillis() + 5000;
		c.version = 5;
		c.dejaPaiement |= c.paiement;
		try {
			Files.createDirectories(CHEMIN.getParent());
			Files.writeString(CHEMIN, GSON.toJson(c));
		} catch (Exception e) {
			Mirage.LOG.warn("Impossible d'enregistrer les réglages", e);
		}
	}
}

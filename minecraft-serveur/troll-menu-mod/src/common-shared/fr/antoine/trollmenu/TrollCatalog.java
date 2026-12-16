package fr.antoine.trollmenu;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Liste des trolls, partagée entre le client (affichage) et le serveur (exécution).
 * icon = identifiant d'objet Minecraft affiché sur la tuile.
 */
public final class TrollCatalog {
	private TrollCatalog() {}

	public enum Category {
		MOUVEMENT("Mouvement"), EFFETS("Effets"), PEUR("Frissons"), MONDE("Blocs & mobs"), ECRAN("Écran & inventaire");
		public final String label;
		Category(String label) { this.label = label; }
	}

	public record Entry(String id, String name, String description, String icon, Category category, boolean javaOnly) {}

	public static final List<Entry> ALL = List.of(
			// Mouvement
			new Entry("fusee", "Fusée", "Envoie le joueur dans les airs, puis chute lente (aucun dégât).", "firework_rocket", Category.MOUVEMENT, false),
			new Entry("demi_tour", "Demi-tour", "Fait pivoter le joueur de 180°.", "compass", Category.MOUVEMENT, false),
			new Entry("tete_folle", "Tête folle", "La caméra du joueur part dans tous les sens pendant 4 s.", "ender_eye", Category.MOUVEMENT, false),
			new Entry("tp_surprise", "Téléport surprise", "Téléporte le joueur à un endroit sûr au hasard (≈ 30 blocs).", "ender_pearl", Category.MOUVEMENT, false),
			new Entry("statue", "Statue", "Le joueur est figé sur place pendant 5 s.", "blue_ice", Category.MOUVEMENT, false),
			new Entry("levitation", "Lévitation", "Le joueur s'envole doucement, puis redescend sans dégât.", "shulker_shell", Category.MOUVEMENT, false),
			new Entry("pogo", "Pogo", "Le joueur saute tout seul 6 fois.", "slime_ball", Category.MOUVEMENT, false),
			// Effets
			new Entry("noir", "Lumière éteinte", "Cécité + obscurité pendant 8 s.", "ink_sac", Category.EFFETS, false),
			new Entry("mal_de_mer", "Mal de mer", "Nausée pendant 12 s.", "pufferfish", Category.EFFETS, false),
			new Entry("escargot", "Escargot", "Lenteur forte pendant 15 s.", "soul_sand", Category.EFFETS, false),
			new Entry("fringale", "Fringale", "Vide la barre de faim (sans tuer).", "rotten_flesh", Category.EFFETS, false),
			new Entry("pieds_feu", "Pieds en feu", "Met le feu au joueur 2 s (léger).", "flint_and_steel", Category.EFFETS, false),
			new Entry("projecteur", "Projecteur", "Le joueur brille à travers les murs pendant 30 s.", "glowstone_dust", Category.EFFETS, false),
			// Frissons
			new Entry("faux_creeper", "Faux creeper", "Sifflement de creeper juste derrière lui (lui seul l'entend).", "creeper_head", Category.PEUR, false),
			new Entry("fausse_tnt", "Fausse TNT", "Une TNT allumée apparaît à ses pieds… et disparaît avant d'exploser.", "tnt", Category.PEUR, false),
			new Entry("eclair", "Éclair", "Un éclair tombe sur lui (visuel seulement, aucun dégât).", "lightning_rod", Category.PEUR, false),
			new Entry("cri_ghast", "Cri de ghast", "Un cri de ghast à son oreille.", "ghast_tear", Category.PEUR, false),
			new Entry("enderman", "Regard d'enderman", "Son de regard d'enderman + obscurité 3 s.", "chorus_fruit", Category.PEUR, false),
			new Entry("faux_degats", "Faux dégâts", "Animation et son de dégâts, sans perdre de vie.", "redstone", Category.PEUR, false),
			// Blocs & mobs
			new Entry("cage", "Cage de verre", "Enferme le joueur 10 s dans une cage de verre (retirée ensuite).", "glass", Category.MONDE, false),
			new Entry("toile", "Toile d'araignée", "Toiles à ses pieds et sa tête pendant 8 s (retirées ensuite).", "cobweb", Category.MONDE, false),
			new Entry("poulets", "Invasion de poulets", "15 poulets apparaissent autour de lui (disparaissent après 20 s).", "egg", Category.MONDE, false),
			new Entry("moutons", "Fête des moutons", "8 moutons arc-en-ciel l'entourent pendant 20 s.", "pink_wool", Category.MONDE, false),
			new Entry("citrouille", "Tête de citrouille", "Citrouille sur la tête 20 s, son casque lui est rendu ensuite.", "carved_pumpkin", Category.MONDE, false),
			// Écran & inventaire
			new Entry("mains_glissantes", "Mains glissantes", "Le joueur lâche l'objet qu'il tient.", "stick", Category.ECRAN, false),
			new Entry("melange", "Mélange", "Mélange sa barre d'objets.", "chest", Category.ECRAN, false),
			new Entry("faux_ban", "Faux bannissement", "Gros titre rouge « Tu es banni ! »… ou pas.", "iron_bars", Category.ECRAN, false),
			new Entry("message", "Message mystère", "Un message flippant/drôle au hasard en plein écran.", "name_tag", Category.ECRAN, false),
			new Entry("demo", "Écran démo", "Affiche l'écran « version démo » de Minecraft.", "paper", Category.ECRAN, true),
			new Entry("generique", "Générique de fin", "Lance le générique de fin du jeu.", "dragon_egg", Category.ECRAN, true)
	);

	private static final Map<String, Entry> BY_ID = new LinkedHashMap<>();
	static { for (Entry e : ALL) BY_ID.put(e.id(), e); }

	public static Entry get(String id) { return BY_ID.get(id); }

	/** Identifiant spécial : arrête tous les trolls en cours sur la cible. */
	public static final String STOP_ID = "stop";
}

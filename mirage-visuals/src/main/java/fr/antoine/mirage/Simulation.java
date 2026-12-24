package fr.antoine.mirage;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;

/** Faux paiements reçus et fausses demandes de téléportation, avec des pseudos inventés. */
public final class Simulation {
	private static final Random R = new Random();
	private static final String[] A = {"Loup", "Pixel", "Turbo", "Nuage", "Cactus", "Ninja", "Royal", "Comete", "Givre", "Pirate", "Tigre", "Zeste", "Vortex", "Moustik", "Bambou", "Gaufre", "Orage", "Lunaire", "Kiwi", "Rocket"};
	private static final String[] B = {"Fou", "Noir", "Max", "Vif", "Bleu", "Zen", "Rapide", "Sombre", "Dore", "Perdu", "Craft", "HD", "Junior", "Boss", "Lent", "Master"};
	private static boolean recettes, tps;
	private static long prochaineRecette, prochainTp;
	private static final Deque<Runnable> attente = new ArrayDeque<>();

	private Simulation() {}

	public static void plusTard(Runnable r) { attente.add(r); }
	public static boolean recettesActives() { return recettes; }
	public static boolean tpActifs() { return tps; }
	public static void arreter() { recettes = tps = false; attente.clear(); }

	public static String pseudo() { return pseudo(R); }

	static String pseudo(Random R) {
		String s = A[R.nextInt(A.length)] + (R.nextInt(3) == 0 ? "_" : "") + B[R.nextInt(B.length)];
		if (R.nextInt(3) != 0) s += R.nextInt(R.nextBoolean() ? 100 : 10000);
		return (R.nextInt(4) == 0 ? "." : "") + s;
	}

	public static void basculerRecettes() {
		if (!Cfg.c.recettes) { Cfg.c.recettes = true; recettes = false; Cfg.enregistrer(); }
		recettes ^= true;
		Mirage.info("Pluie de paiements : " + (recettes ? "§amarche" : "§carrêt"));
	}

	public static void basculerTp() {
		if (!Cfg.c.tp) { Cfg.c.tp = true; tps = false; Cfg.enregistrer(); }
		tps ^= true;
		Mirage.info("Pluie de demandes de TP : " + (tps ? "§amarche" : "§carrêt"));
	}

	public static void recette() {
		if (!Cfg.c.recettes) return;
		double min = Math.min(Cfg.c.recetteMin, Cfg.c.recetteMax), max = Math.max(Cfg.c.recetteMin, Cfg.c.recetteMax);
		double pas = Math.pow(10, Math.floor(Math.log10(Math.max(10, max))) - 1) * 5;
		double v = Math.clamp(Math.round((min + R.nextDouble() * (max - min)) / pas) * pas, min, max);
		if (Cfg.c.recetteCredite) Argent.crediter(v);
		String qui = pseudo();
		Stats.historique(qui, v);
		Argent.tinter(1.1f);
		Argent.dire(Component.literal(qui + Texte.t(" t'a payé ", " paid you ")).append(Texte.argent(v)));
	}

	public static void demandeTp() {
		if (!Cfg.c.tp) return;
		boolean ici = Cfg.c.typeTp.equals("ici") || Cfg.c.typeTp.equals("melange") && R.nextBoolean();
		Argent.dire(Component.literal(pseudo()).withStyle(ChatFormatting.WHITE).append(Component.literal(ici ? Texte.t(" t'invite à te téléporter à lui", " sent you a teleport here request") : Texte.t(" veut se téléporter à toi", " sent you a teleport request")).withStyle(ChatFormatting.GRAY)));
		Argent.dire(Component.literal(Texte.t("Tape ", "Type ")).withStyle(ChatFormatting.GRAY).append(Component.literal("/tpaccept").withStyle(ChatFormatting.GREEN)).append(Component.literal(Texte.t(" pour accepter", " to accept"))));
	}

	private static long delai(double s, boolean alea) { return (long) (1000 * Math.max(.05, s) * (alea ? .4 + 1.2 * R.nextDouble() : 1)); }

	static void tick() {
		while (!attente.isEmpty()) attente.poll().run();
		if (!Cfg.c.recettes) recettes = false;
		if (!Cfg.c.tp) tps = false;
		long t = System.currentTimeMillis();
		if (recettes && Cfg.c.recettes && t >= prochaineRecette) { recette(); prochaineRecette = t + delai(Cfg.c.recetteDelai, Cfg.c.recetteAleatoire); }
		if (tps && Cfg.c.tp && t >= prochainTp) { demandeTp(); prochainTp = t + delai(Cfg.c.tpDelai, Cfg.c.tpAleatoire); }
	}
}

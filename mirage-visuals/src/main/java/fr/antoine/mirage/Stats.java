package fr.antoine.mirage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** Tableau de statistiques fictives : dessin, chiffres vivants et historique des paiements simulés. */
public final class Stats {
	public record Paiement(String qui, double montant) {}
	private record Ligne(Component icone, String valeur, boolean solde) {
		Ligne(String icone, int couleur, String valeur) { this(Icones.icone(icone, couleur), valeur, icone.equals(Icones.DOLLAR)); }
		Component texte() { return Component.empty().append(icone).append(Component.literal(" " + valeur)); }
	}

	/** Du plus récent au plus ancien. */
	public static final Deque<Paiement> paiements = new ArrayDeque<>();

	private static double affiche = Double.NaN, cible = Double.NaN, dernierCalcule = Double.NaN, gain;
	private static String court = "";
	private static long derniereImage, finGain;
	private static LivingEntity visee;
	private static long finVisee;
	private static boolean mort;

	private Stats() {}

	public static String nom() { return Cfg.c.nom.isBlank() ? Texte.pseudoReel() : Cfg.c.nom; }

	// ───────── Chiffres vivants ─────────

	public static void historique(String qui, double v) {
		paiements.addFirst(new Paiement(qui, v));
		while (paiements.size() > 8) paiements.removeLast();
	}

	/** Montant qui vient d'arriver ou de partir, affiché deux secondes à côté du solde. */
	static void gain(double v) {
		long t = Util.getMillis();
		gain = t < finGain ? gain + v : v;
		finGain = t + 2200;
	}

	/** 1411 → 1412. Une valeur abrégée (14K) ou du texte libre n'est pas touché. */
	static String plusUn(String s) {
		String t = s.trim();
		if (t.matches("\\d{1,15}")) return String.valueOf(Long.parseLong(t) + 1);
		if (t.matches("\\d{1,3}(,\\d{3}){1,4}")) return Texte.complet(Long.parseLong(t.replace(",", "")) + 1);
		return s;
	}

	static void attaque(Entity e) {
		if (e instanceof Player p) { visee = p; finVisee = System.currentTimeMillis() + 8000; }
	}

	static void tick(LocalPlayer j) {
		boolean compte = Cfg.c.stats && Cfg.c.statsVivantes, estMort = j.isDeadOrDying();
		if (estMort && !mort && compte) { Cfg.c.morts = plusUn(Cfg.c.morts); Cfg.plusTard(); }
		mort = estMort;
		if (compte && ++tours >= 1200) { tours = 0; minute(); }
		if (visee == null) return;
		if (visee.isDeadOrDying()) {
			if (compte) { Cfg.c.eliminations = plusUn(Cfg.c.eliminations); Cfg.plusTard(); }
			visee = null;
		} else if (visee.isRemoved() || System.currentTimeMillis() > finVisee) visee = null;
	}

	/** Temps de jeu saisi, plus ce qui a été joué depuis. */
	public static String temps() {
		long t = Texte.lireDuree(Cfg.c.temps);
		return t < 0 || !Cfg.c.statsVivantes ? Cfg.c.temps : Texte.duree(t + Cfg.c.minutesJouees);
	}

	private static int tours;

	/** Une fois par minute de jeu : le temps avance et, si c'est demandé, des éclats arrivent toutes les dix minutes. */
	private static void minute() {
		Cfg.c.minutesJouees++;
		if (Cfg.c.eclatsEnJouant && Cfg.c.minutesJouees % 10 == 0) eclats();
		Cfg.plusTard();
	}

	/** « Tu as gagné ★ 1 éclat… » */
	static void eclats() {
		Cfg.c.eclats = plusUn(Cfg.c.eclats);
		Argent.dire(Component.literal(Texte.t("Tu as gagné ", "You earned ")).append(Icones.icone(Icones.ETOILE, Icones.VIOLET)).append(Texte.t(" 1 éclat pour avoir joué sur le serveur", " 1 shard for playing the server")));
	}

	/** Le solde défile jusqu'à sa nouvelle valeur au lieu de sauter. */
	static String argent() {
		double v = Cfg.c.montant;
		long t = Util.getMillis();
		float dt = Math.min(.1f, (t - derniereImage) / 1000f);
		derniereImage = t;
		if (Double.isNaN(affiche) || !Cfg.c.statsVivantes) affiche = v;
		cible = v;
		affiche += (cible - affiche) * Math.min(1, dt * 5);
		if (Math.abs(cible - affiche) <= Math.abs(cible) * .0004 + 1) affiche = cible;
		if (affiche != dernierCalcule) { dernierCalcule = affiche; court = Texte.court(affiche); }
		return court;
	}

	// ───────── Dessin ─────────

	private static List<Ligne> lignes() {
		Cfg c = Cfg.c;
		List<Ligne> l = new ArrayList<>(7);
		if (c.sArgent) l.add(new Ligne(Icones.DOLLAR, Icones.VERT, argent()));
		if (c.sEclats) l.add(new Ligne(Icones.ETOILE, Icones.VIOLET, c.eclats));
		if (c.sEliminations) l.add(new Ligne(Icones.EPEE, Icones.ROUGE, c.eliminations));
		if (c.sMorts) l.add(new Ligne(Icones.CRANE, Icones.ORANGE, c.morts));
		if (c.sTemps) l.add(new Ligne(Icones.HORLOGE, Icones.JAUNE, temps()));
		if (c.sEquipe) { l.add(new Ligne(Icones.ECLAT, 0x55FFFF, c.equipe)); l.add(new Ligne(Icones.ECLAT, 0x5C7CFF, c.region)); }
		return l;
	}

	/** Titre du tableau : le pseudo, avec son icône de grade si le module Média est actif. */
	private static Component titre() { return Cfg.c.media && Cfg.c.nom.isBlank() ? Texte.pseudoMedia() : Component.literal(nom()); }

	// Mêmes mesures que le tableau du jeu : titre centré, lignes de 9 pixels, deux gris, sans ombre.
	private static int largeur(List<Ligne> l, Font f) {
		int w = f.width(titre());
		for (Ligne x : l) w = Math.max(w, f.width(x.texte()));
		return w + 4;
	}

	private static int hauteur(List<Ligne> l) { return 10 + l.size() * 9; }

	private static void tableau(GuiGraphics g, List<Ligne> l, int w, double fond, boolean plusGauche) {
		Font f = Minecraft.getInstance().font;
		int clair = (int) (Math.clamp(fond, 0, 1) * 255), fonce = (int) (Math.clamp(fond * 4 / 3, 0, 1) * 255);
		g.fill(0, 0, w, 9, fonce << 24);
		g.fill(0, 9, w, hauteur(l), clair << 24);
		Component t = titre();
		g.drawString(f, t, w / 2 - f.width(t) / 2, 1, -1, false);
		int y = 10;
		for (Ligne x : l) {
			g.drawString(f, x.texte(), 2, y, -1, false);
			long reste = finGain - Util.getMillis();
			if (x.solde && plusGauche && reste > 0 && Cfg.c.statsVivantes) {
				Component s = Component.literal(gain < 0 ? "-" : "+").append(Texte.argent(Math.abs(gain)));
				int a = (int) Math.clamp(reste * 255 / 500, 8, 255);
				g.drawString(f, s, -4 - f.width(s), y, a << 24 | (gain < 0 ? 0xFF6B6B : 0x6BFF8A), true);
			}
			y += 9;
		}
	}

	static void rendre(GuiGraphics g) {
		List<Ligne> l = lignes();
		// Échelle calée sur les pixels de l'écran, pour garder la police nette.
		int gs = Math.max(1, (int) Minecraft.getInstance().getWindow().getGuiScale());
		float e = Math.max(1, Math.round(Cfg.c.tailleStats * gs)) / (float) gs;
		int w = largeur(l, Minecraft.getInstance().font), h = hauteur(l);
		g.pose().pushMatrix();
		// À 50 %, exactement là où le jeu place son tableau ; les autres valeurs le montent ou le descendent.
		float haut = g.guiHeight() / 2f - (l.size() * 9 * 2 / 3f + 10) * e;
		double part = Cfg.c.hauteurStats * 2 - 1;
		float y = (float) (part < 0 ? haut * (1 + part) : haut + (g.guiHeight() - h * e - haut) * part);
		g.pose().translate(Math.round(g.guiWidth() - 1 - w * e), Math.round(y));
		g.pose().scale(e, e);
		tableau(g, l, w, Cfg.c.fondStats, true);
		g.pose().popMatrix();
	}

	/** Aperçu dans le menu, centré sur cx ; renvoie la hauteur occupée. */
	public static int apercu(GuiGraphics g, float cx, float y) {
		List<Ligne> l = lignes();
		int w = largeur(l, Minecraft.getInstance().font);
		g.pose().pushMatrix();
		g.pose().translate(cx - w / 2f, y);
		tableau(g, l, w, Math.max(.35, Cfg.c.fondStats), false);
		g.pose().popMatrix();
		return hauteur(l);
	}

	// ───────── Profils tout prêts ─────────

	public static void profil(int n) {
		Cfg c = Cfg.c;
		c.minutesJouees = 0;
		switch (n) {
			case 0 -> { c.montant = 12_400; c.eclats = "36"; c.eliminations = "2"; c.morts = "19"; c.temps = "3h 12m"; }
			case 1 -> { c.montant = 485e6; c.eclats = "2.6K"; c.eliminations = "318"; c.morts = "204"; c.temps = "21d 7h"; }
			case 2 -> { c.montant = 94.9e9; c.eclats = "3.6K"; c.eliminations = "3652"; c.morts = "1532"; c.temps = "87d 4h"; }
			default -> { c.montant = 1.2e12; c.eclats = "12.4K"; c.eliminations = "9876"; c.morts = "612"; c.temps = "174d 15h"; }
		}
	}
}

package fr.antoine.mirage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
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
	private record Ligne(Identifier icone, String valeur) {}

	/** Du plus récent au plus ancien. */
	public static final Deque<Paiement> paiements = new ArrayDeque<>();

	private static double affiche = Double.NaN, cible = Double.NaN, dernierCalcule = Double.NaN, gain;
	private static String court = "";
	private static long derniereImage, finGain;
	private static LivingEntity visee;
	private static long finVisee;
	private static boolean mort;

	private Stats() {}

	private static Identifier icone(String n) { return Mirage.id("stat/" + n); }
	private static final Identifier ARGENT = icone("argent"), ECLATS = icone("eclats"), ELIM = icone("eliminations"), MORTS = icone("morts"), TEMPS = icone("temps"), EQUIPE = icone("equipe"), REGION = icone("region");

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
		if (visee == null) return;
		if (visee.isDeadOrDying()) {
			if (compte) { Cfg.c.eliminations = plusUn(Cfg.c.eliminations); Cfg.plusTard(); }
			visee = null;
		} else if (visee.isRemoved() || System.currentTimeMillis() > finVisee) visee = null;
	}

	/** Le solde défile jusqu'à sa nouvelle valeur au lieu de sauter. */
	private static String argent() {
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
		if (c.sArgent) l.add(new Ligne(ARGENT, argent()));
		if (c.sEclats) l.add(new Ligne(ECLATS, c.eclats));
		if (c.sEliminations) l.add(new Ligne(ELIM, c.eliminations));
		if (c.sMorts) l.add(new Ligne(MORTS, c.morts));
		if (c.sTemps) l.add(new Ligne(TEMPS, c.temps));
		if (c.sEquipe) { l.add(new Ligne(EQUIPE, c.equipe)); l.add(new Ligne(REGION, c.region)); }
		return l;
	}

	private static int largeur(List<Ligne> l, Font f) {
		int w = f.width(nom());
		for (Ligne x : l) w = Math.max(w, 12 + f.width(x.valeur));
		return w + 8;
	}

	private static int hauteur(List<Ligne> l) { return 15 + l.size() * 10; }

	private static void tableau(GuiGraphics g, List<Ligne> l, int w, double fond, boolean plusGauche) {
		Font f = Minecraft.getInstance().font;
		g.fill(0, 0, w, hauteur(l), (int) (Math.clamp(fond, 0, 1) * 255) << 24);
		g.drawString(f, nom(), 4, 4, 0xFFFFFFFF, true);
		int y = 14;
		for (Ligne x : l) {
			g.blitSprite(RenderPipelines.GUI_TEXTURED, x.icone, 4, y, 8, 8, 0xFFFFFFFF);
			g.drawString(f, x.valeur, 16, y, 0xFFFFFFFF, true);
			long reste = finGain - Util.getMillis();
			if (x.icone == ARGENT && plusGauche && reste > 0 && Cfg.c.statsVivantes) {
				String s = (gain < 0 ? "-$" : "+$") + Texte.court(Math.abs(gain));
				int a = (int) Math.clamp(reste * 255 / 500, 8, 255);
				g.drawString(f, s, -5 - f.width(s), y, a << 24 | (gain < 0 ? 0xFF6B6B : 0x6BFF8A), true);
			}
			y += 10;
		}
	}

	static void rendre(GuiGraphics g) {
		List<Ligne> l = lignes();
		// Échelle calée sur les pixels de l'écran, pour garder la police nette.
		int gs = Math.max(1, (int) Minecraft.getInstance().getWindow().getGuiScale());
		float e = Math.max(1, Math.round(Cfg.c.tailleStats * gs)) / (float) gs;
		int w = largeur(l, Minecraft.getInstance().font), h = hauteur(l);
		g.pose().pushMatrix();
		g.pose().translate(Math.round(g.guiWidth() - w * e), Math.round((g.guiHeight() - h * e) * (float) Cfg.c.hauteurStats));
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
		String j = Texte.t("j", "D");
		switch (n) {
			case 0 -> { c.montant = 12_400; c.eclats = "36"; c.eliminations = "2"; c.morts = "19"; c.temps = "3h"; }
			case 1 -> { c.montant = 485e6; c.eclats = "2.6K"; c.eliminations = "318"; c.morts = "204"; c.temps = "21" + j; }
			case 2 -> { c.montant = 82.9e9; c.eclats = "14K"; c.eliminations = "1234"; c.morts = "1411"; c.temps = "87" + j; }
			default -> { c.montant = 67e12; c.eclats = "912K"; c.eliminations = "9876"; c.morts = "12"; c.temps = "365" + j; }
		}
	}
}

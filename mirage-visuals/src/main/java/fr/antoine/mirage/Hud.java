package fr.antoine.mirage;

import fr.antoine.mirage.gui.Dessin;
import fr.antoine.mirage.gui.MenuMirage;
import fr.antoine.mirage.gui.Theme;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Affichage en jeu : liste des modules, cadre de solde, tableau de statistiques. */
public final class Hud {
	private static List<String> objets;
	private static double montant = Double.NaN;
	private static String montantCourt = "";

	private Hud() {}

	/** Les textes sont recalculés seulement quand un réglage change. */
	public static void vider() { objets = null; }

	private static String montant() {
		if (montant != Cfg.c.montant) { montant = Cfg.c.montant; montantCourt = Texte.court(montant); }
		return montantCourt;
	}

	static void rendre(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.options.hideGui) return;
		boolean menu = mc.screen instanceof MenuMirage, libre = mc.screen == null || mc.screen instanceof ChatScreen;
		if (Cfg.c.liste && libre && !mc.getDebugOverlay().showDebugScreen()) liste(g);
		if (Cfg.c.solde && Cfg.c.cadreSolde && libre) solde(g);
		if (Cfg.c.stats && !menu) stats(g);
		if (!(mc.screen instanceof fr.antoine.mirage.gui.FauxCoffre)) badge(g);
	}

	/** Mention affichée sur les serveurs publics quand de faux montants sont visibles. */
	public static void badge(GuiGraphics g) {
		if (!Mirage.badgeRequis()) return;
		String s = "MIRAGE · visuels fictifs";
		int w = (int) (Dessin.largeurTexte(s) * .8f) + 12, x = (g.guiWidth() - w) / 2;
		Dessin.carte(g, x, 3, w, 13, 0xB0101014, 0x60FFFFFF);
		Dessin.texte(g, s, x + 6, 6, .8f, 0xFFFFD27A, false);
	}

	private static void ligne(GuiGraphics g, String nom, boolean on, int y, Theme t) {
		Dessin.texte(g, nom, 12, y, .85f, 0xFFECE6EC, false);
		Dessin.carte(g, 108, y - 1, 22, 9, on ? Theme.a(0xE0, t.accent) : 0x50FFFFFF, 0);
		Dessin.centre(g, on ? "ON" : "OFF", 119, y, .7f, on ? Theme.SUR_ACCENT : 0xFFB0B0B0, true);
	}

	private static void liste(GuiGraphics g) {
		Theme t = Theme.actuel();
		if (objets == null) {
			objets = new ArrayList<>();
			if (Cfg.c.butin) for (Cfg.Echange e : Cfg.c.echanges) objets.add(Dessin.tronquer(Apparences.nom(e.de) + " → " + Apparences.nom(e.vers), 118, .8f, false));
		}
		List<String> l = objets;
		int n = Math.min(4, l.size()), h = 54 + (l.isEmpty() ? 0 : 12 + n * 9 + (l.size() > n ? 9 : 0));
		// À mi-hauteur : le coin haut gauche est la place habituelle des minicartes.
		g.pose().pushMatrix();
		g.pose().translate(0, Math.max(0, g.guiHeight() * .5f - h * .55f));
		g.pose().scale(.8f, .8f);
		Dessin.panneau(g, 5, 5, 132, h, Theme.a(0xC8, t.sombre), Theme.a(0x55, t.accent));
		Dessin.texte(g, "Mirage Visuals", 12, 11, 1, Theme.a(0xFF, t.accent), true);
		ligne(g, "Faux butin", Cfg.c.butin, 25, t);
		ligne(g, "Faux solde", Cfg.c.solde, 35, t);
		ligne(g, "Faux /pay", Cfg.c.paiement, 45, t);
		if (l.isEmpty()) { g.pose().popMatrix(); return; }
		Dessin.texte(g, "Objets remplacés", 12, 57, .85f, Theme.a(0xFF, t.accent), true);
		for (int i = 0; i < n; i++) Dessin.texte(g, l.get(i), 14, 67 + i * 9, .8f, 0xFFD8D2DA, false);
		if (l.size() > n) Dessin.texte(g, "+" + (l.size() - n) + " de plus", 14, 67 + n * 9, .8f, 0xFF9A949C, false);
		g.pose().popMatrix();
	}

	private static void solde(GuiGraphics g) {
		Theme t = Theme.actuel();
		String v = "$" + montant();
		int w = Math.max(64, Dessin.largeurTexte(v) + 24), x = g.guiWidth() - w - 5;
		// Sous les icônes d'effets de potion, quand il y en a.
		int bas = Minecraft.getInstance().player.getActiveEffects().isEmpty() ? 0 : 52;
		g.pose().pushMatrix();
		g.pose().translate(0, bas);
		Dessin.carte(g, x, 5, w, 28, Theme.a(0xC8, t.sombre), Theme.a(0x55, t.accent));
		g.fill(x + 4, 10, x + 6, 28, Theme.a(0xFF, t.accent));
		Dessin.texte(g, "Faux solde", x + 11, 9, .85f, 0xFFECE6EC, false);
		Dessin.texte(g, v, x + 11, 19, 1, 0xFF7CF29A, true);
		g.pose().popMatrix();
	}

	private static void stats(GuiGraphics g) {
		Cfg c = Cfg.c;
		var f = Minecraft.getInstance().font;
		List<Component> l = new ArrayList<>();
		l.add(Component.literal(c.nom.isBlank() ? Texte.pseudoReel() : c.nom).withStyle(ChatFormatting.BOLD));
		if (c.sArgent) l.add(rang("$", ChatFormatting.GREEN, montant()));
		if (c.sEclats) l.add(rang("★", ChatFormatting.LIGHT_PURPLE, c.eclats));
		if (c.sEliminations) l.add(rang("🗡", ChatFormatting.RED, c.eliminations));
		if (c.sMorts) l.add(rang("☠", ChatFormatting.GOLD, c.morts));
		if (c.sTemps) l.add(rang("⌚", ChatFormatting.YELLOW, c.temps));
		if (c.sEquipe) { l.add(rang("⚑", ChatFormatting.AQUA, c.equipe)); l.add(rang("☄", ChatFormatting.BLUE, c.region)); }
		int w = 0;
		for (Component x : l) w = Math.max(w, f.width(x));
		int x = g.guiWidth() - w - 6, y = g.guiHeight() / 2 - l.size() * 5;
		g.fill(x - 4, y - 3, g.guiWidth(), y + l.size() * 10 + 1, 0x50000000);
		for (int i = 0; i < l.size(); i++) g.drawString(f, l.get(i), x, y + i * 10, 0xFFFFFFFF, true);
	}

	private static Component rang(String icone, ChatFormatting c, String v) {
		return Component.literal(icone + " ").withStyle(c).append(Component.literal(v).withStyle(ChatFormatting.WHITE));
	}
}

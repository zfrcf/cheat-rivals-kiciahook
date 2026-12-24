package fr.antoine.mirage.gui;

import fr.antoine.mirage.Mirage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/** Petites briques de dessin : panneaux arrondis et texte. */
public final class Dessin {
	private static final Style NORMAL = Style.EMPTY, GRAS = Style.EMPTY.withBold(true);
	private static final Identifier PANNEAU = Mirage.id("panneau"), PANNEAU_BORD = Mirage.id("panneau_bord"), CARTE = Mirage.id("carte"), CARTE_BORD = Mirage.id("carte_bord");
	static final Identifier DISQUE = Mirage.id("disque"), PILULE = Mirage.id("pilule"), LOGO = Mirage.id("logo");

	private Dessin() {}

	public static int largeurTexte(String s) { return largeur(s, false); }

	static Font police() { return Minecraft.getInstance().font; }
	static Component txt(String s, boolean gras) { return Component.literal(s).withStyle(gras ? GRAS : NORMAL); }
	static int largeur(String s, boolean gras) { return police().width(txt(s, gras)); }

	static void sprite(GuiGraphics g, Identifier i, float x, float y, int w, int h, int c) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.blitSprite(RenderPipelines.GUI_TEXTURED, i, 0, 0, w, h, c);
		g.pose().popMatrix();
	}

	public static void panneau(GuiGraphics g, int x, int y, int w, int h, int fond, int bord) {
		sprite(g, PANNEAU, x, y, w, h, fond);
		if (bord != 0) sprite(g, PANNEAU_BORD, x, y, w, h, bord);
	}

	public static void carte(GuiGraphics g, int x, int y, int w, int h, int fond, int bord) {
		sprite(g, CARTE, x, y, w, h, fond);
		if (bord != 0) sprite(g, CARTE_BORD, x, y, w, h, bord);
	}

	// Repère du menu : décalage, échelle et pixels d'écran par unité.
	private static float ox, oy, ech = 1, gs = 1;

	static void repere(float x, float y, float e) { ox = x; oy = y; ech = e; gs = (float) Minecraft.getInstance().getWindow().getGuiScale(); }

	/** Taille la plus proche où chaque point de la police Minecraft couvre un nombre entier de pixels : le texte reste net. */
	static float net(float taille) {
		float p = taille * ech * gs;
		return (p > 1.25f && p < 2 - 1e-3f ? 2 : Math.max(1, Math.round(p))) / (ech * gs);
	}
	static float largeur(String s, boolean gras, float taille) { return largeur(s, gras) * net(taille); }

	/** Réduit la taille, pixel par pixel, jusqu'à ce que le texte tienne dans w. */
	static float adapter(String s, float w, float taille, boolean gras) {
		float pas = 1 / (ech * gs), t = net(taille);
		while (t > pas * 1.5f && largeur(s, gras) * t > w) t -= pas;
		return t;
	}

	static void titre(GuiGraphics g, String s, float x, float y, float w, float taille, int c) { dessiner(g, s, x, y, taille, adapter(s, w, taille, true), c, true); }

	/** taille : 1 = 9 unités. */
	public static void texte(GuiGraphics g, String s, float x, float y, float taille, int c, boolean gras) {
		dessiner(g, s, x, y, taille, net(taille), c, gras);
	}

	/** t : taille réelle, calée sur les pixels ; taille : celle prévue, pour garder le texte centré en hauteur. */
	private static void dessiner(GuiGraphics g, String s, float x, float y, float taille, float t, int c, boolean gras) {
		y -= (t - taille) * 4;
		g.pose().pushMatrix();
		g.pose().translate((Math.round((ox + x * ech) * gs) / gs - ox) / ech, (Math.round((oy + y * ech) * gs) / gs - oy) / ech);
		g.pose().scale(t, t);
		g.drawString(police(), txt(s, gras), 0, 0, c, false);
		g.pose().popMatrix();
	}

	public static void centre(GuiGraphics g, String s, float cx, float y, float taille, int c, boolean gras) {
		texte(g, s, cx - largeur(s, gras, taille) / 2, y, taille, c, gras);
	}

	/** Coupe le texte à la largeur voulue. */
	public static String tronquer(String s, float w, float taille, boolean gras) {
		if (largeur(s, gras, taille) <= w) return s;
		while (!s.isEmpty() && largeur(s + "…", gras, taille) > w) s = s.substring(0, s.length() - 1);
		return s + "…";
	}
}

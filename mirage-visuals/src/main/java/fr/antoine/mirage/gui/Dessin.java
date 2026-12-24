package fr.antoine.mirage.gui;

import fr.antoine.mirage.Mirage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/** Petites briques de dessin : panneaux arrondis et texte lissé. */
public final class Dessin {
	private static final Style NORMAL = Style.EMPTY.withFont(new FontDescription.Resource(Mirage.id("inter")));
	private static final Style GRAS = Style.EMPTY.withFont(new FontDescription.Resource(Mirage.id("inter_gras")));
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

	/** taille : 1 = 9 unités. */
	public static void texte(GuiGraphics g, String s, float x, float y, float taille, int c, boolean gras) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(taille, taille);
		g.drawString(police(), txt(s, gras), 0, 0, c, false);
		g.pose().popMatrix();
	}

	public static void centre(GuiGraphics g, String s, float cx, float y, float taille, int c, boolean gras) {
		texte(g, s, cx - largeur(s, gras) * taille / 2, y, taille, c, gras);
	}

	/** Coupe le texte à la largeur voulue. */
	public static String tronquer(String s, float w, float taille, boolean gras) {
		if (largeur(s, gras) * taille <= w) return s;
		while (!s.isEmpty() && largeur(s + "…", gras) * taille > w) s = s.substring(0, s.length() - 1);
		return s + "…";
	}
}

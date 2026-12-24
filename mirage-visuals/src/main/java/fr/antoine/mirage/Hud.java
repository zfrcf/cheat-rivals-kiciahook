package fr.antoine.mirage;

import fr.antoine.mirage.gui.Dessin;
import fr.antoine.mirage.gui.FauxCoffre;
import fr.antoine.mirage.gui.MenuMirage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Affichage en jeu : seulement le tableau de statistiques, et la mention des serveurs publics. */
public final class Hud {
	private Hud() {}

	static void rendre(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.options.hideGui) return;
		if (Cfg.c.stats && !(mc.screen instanceof MenuMirage)) Stats.rendre(g);
		if (!(mc.screen instanceof FauxCoffre)) badge(g);
	}

	/** Mention affichée sur les serveurs publics quand de faux montants sont visibles. */
	public static void badge(GuiGraphics g) {
		if (!Mirage.badgeRequis()) return;
		String s = "MIRAGE · visuels fictifs";
		int w = Dessin.largeurTexte(s) + 12, x = (g.guiWidth() - w) / 2;
		Dessin.carte(g, x, 3, w, 14, 0xB0101014, 0x60FFFFFF);
		g.drawString(Minecraft.getInstance().font, s, x + 6, 6, 0xFFFFD27A, false);
	}
}

package fr.antoine.mirage;

import fr.antoine.mirage.gui.MenuMirage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** Affichage en jeu : seulement le tableau de statistiques. */
public final class Hud {
	private Hud() {}

	/** Appelé quand le jeu veut dessiner le tableau du serveur. */
	public static boolean tableauServeur(net.minecraft.world.scores.Objective o) { return Tableau.serveurAffiche = Tableau.utilisable(o); }

	static void rendre(GuiGraphics g) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.options.hideGui) return;
		if (Cfg.c.stats && !(mc.screen instanceof MenuMirage) && !Tableau.serveurAffiche) Stats.rendre(g);
		Tableau.serveurAffiche = false;
	}
}

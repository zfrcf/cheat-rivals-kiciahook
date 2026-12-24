package fr.antoine.mirage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Util;

/** Écran noir à l'entrée et à la sortie de la fausse base, le temps que le jeu dessine la paroi : rien du dehors n'apparaît entre-temps. */
public final class Fondu {
	private static final long MINIMUM = 250, MAXIMUM = 3000, OUVERTURE = 350;
	private static long debut, ouverture;

	private Fondu() {}

	static void lancer() { debut = Util.getMillis(); ouverture = 0; }
	static void oublier() { debut = 0; }
	public static boolean actif() { return debut != 0; }

	/** Dessiné sous la barre d'objets, même quand l'interface est masquée (F1). */
	public static void rendre(GuiGraphics g) {
		if (debut == 0) return;
		long t = Util.getMillis();
		if (ouverture == 0 && (t - debut > MINIMUM && Minecraft.getInstance().levelRenderer.hasRenderedAllSections() || t - debut > MAXIMUM)) ouverture = t;
		float noir = ouverture == 0 ? 1 : 1 - (t - ouverture) / (float) OUVERTURE;
		if (noir <= 0) { debut = 0; return; }
		g.fill(0, 0, g.guiWidth(), g.guiHeight(), (int) (noir * 255) << 24);
		g.nextStratum();
	}
}

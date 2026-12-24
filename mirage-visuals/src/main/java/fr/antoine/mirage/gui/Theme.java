package fr.antoine.mirage.gui;

import fr.antoine.mirage.Cfg;

/** Les 13 palettes. Couleurs en 0xRRGGBB. */
public enum Theme {
	OR("or", "Or Mirage", 0xFFB347, 0x1C130A, 0x3A2611, "erable", 'f'),
	AMETHYSTE("amethyste", "Améthyste", 0xC08BFF, 0x160F22, 0x33204F, "cristaux", 'c'),
	CRAMOISI("cramoisi", "Pulsation cramoisie", 0xFF5A6E, 0x1E0A0F, 0x461420, "vagues", 'b'),
	AZUR("azur", "Dérive azur", 0x4FD1FF, 0x08161F, 0x103A50, "vagues", 'b'),
	PRISME("prisme", "Prisme", 0xF2F2F7, 0x141419, 0x32323E, "cristaux", 'c'),
	BRAISES("braises", "Braises", 0xFF7A33, 0x1A0D07, 0x43200F, "erable", 'f'),
	GIVRE("givre", "Verre d'hiver", 0xBFE6FF, 0x0E161D, 0x25404F, "cristaux", 'n'),
	DERIVE("derive", "Dérive", 0x8FA3FF, 0x0E1020, 0x232A55, "vagues", 'b'),
	PERLE("perle", "Perle", 0xEADFCB, 0x18161A, 0x3B3638, "aurore", 'n'),
	QUARTZ("quartz", "Quartz rose", 0xFFB3C7, 0x1D1217, 0x472A37, "cristaux", 'c'),
	BULLE("bulle", "Bleu bulle", 0x6FE3E1, 0x07181B, 0x114549, "vagues", 'b'),
	CERISIER("cerisier", "Fleur de cerisier", 0xFF9BD0, 0x1D0F1A, 0x4B2140, "cerisier", 'p'),
	AURORE("aurore", "Aurore", 0x86FFB4, 0x08170F, 0x174A33, "aurore", 'n');

	public final String id, nom, fond;
	public final int accent, sombre, carte;
	public final char particule;

	Theme(String id, String nom, int accent, int sombre, int carte, String fond, char particule) {
		this.id = id; this.nom = nom; this.accent = accent; this.sombre = sombre; this.carte = carte; this.fond = fond; this.particule = particule;
	}

	public static Theme actuel() {
		for (Theme t : values()) if (t.id.equals(Cfg.c.theme)) return t;
		return OR;
	}

	/** Texte lisible sur la couleur d'accent. */
	public static final int SUR_ACCENT = 0xFF15110D;
	public static int a(int alpha, int rvb) { return alpha << 24 | rvb & 0xFFFFFF; }
}

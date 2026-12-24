package fr.antoine.mirage;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Montants, durées, langue des messages simulés et remplacement de texte. */
public final class Texte {
	private Texte() {}

	public static String t(String fr, String en) { return Cfg.c.messagesAnglais ? en : fr; }

	// ───────── Montants ─────────

	private static final String[] UNITES = {"", "K", "M", "B", "T", "Q"};

	/** Comme sur le serveur : 1.3B, 40.7K, 139M. Une décimale sous 100, aucune au-delà, jamais arrondi au-dessus. */
	public static String court(double v) {
		int i = 0;
		double a = Math.abs(v);
		while (a >= 1000 && i < UNITES.length - 1) { a /= 1000; i++; }
		double r = a >= 100 ? Math.floor(a + 1e-9) : Math.floor(a * 10 + 1e-6) / 10;
		return (v < 0 ? "-" : "") + (r == Math.rint(r) ? String.valueOf((long) r) : String.format(Locale.ROOT, "%.1f", r)) + UNITES[i];
	}

	/** Valeur à modifier dans un champ : assez précise pour ne rien perdre d'utile. */
	public static String precis(double v) {
		int i = 0;
		double a = Math.abs(v);
		while (a >= 1000 && i < UNITES.length - 1) { a /= 1000; i++; }
		String s = String.format(Locale.ROOT, "%.4f", a).replaceAll("0+$", "").replaceAll("\\.$", "");
		return (v < 0 ? "-" : "") + s + UNITES[i];
	}

	public static String complet(double v) { return String.format(Locale.ROOT, "%,.0f", v); }

	/** Accepte 67t, 25.8B, 1 000 000, 10,5m… Renvoie NaN si illisible. */
	public static double lire(String s) {
		if (s == null) return Double.NaN;
		String r = s.trim().toUpperCase(Locale.ROOT).replace("$", "").replace(" ", "").replace("\u202f", "").replace("_", "");
		if (r.isEmpty()) return Double.NaN;
		double f = 1;
		int i = "KMBTQ".indexOf(r.charAt(r.length() - 1));
		if (i >= 0) { f = Math.pow(1000, i + 1); r = r.substring(0, r.length() - 1); }
		if (r.matches("\\d{1,3}(,\\d{3})+(\\.\\d+)?")) r = r.replace(",", "");
		if (!r.matches("\\d+([.,]\\d+)?")) return Double.NaN;
		double v = Double.parseDouble(r.replace(',', '.')) * f;
		return v <= 999e15 ? v : Double.NaN;
	}

	/** « $ 40.7K » : dollar vert, montant blanc. */
	public static MutableComponent argent(double v) { return argentTexte(court(v)); }

	public static MutableComponent argentTexte(String v) {
		return Component.empty().append(Icones.icone(Icones.DOLLAR, Icones.VERT)).append(Component.literal(" " + v).withStyle(ChatFormatting.WHITE));
	}

	/** « (+$ 100K de taxe) », en gris italique. */
	public static MutableComponent taxe(double v) {
		Style gris = Style.EMPTY.withColor(ChatFormatting.GRAY).withItalic(true);
		return Component.empty().append(Component.literal(" (+").withStyle(gris)).append(Icones.icone(Icones.DOLLAR, Icones.VERT))
			.append(Component.literal(" " + court(v) + t(" de taxe)", " tax)")).withStyle(gris));
	}

	// ───────── Durées ─────────

	/** 3547 minutes → « 2d 11h » : les deux premières unités non nulles, comme sur le serveur. */
	public static String duree(long minutes) {
		long[] n = {minutes / 1440, minutes / 60 % 24, minutes % 60};
		String[] u = {"d", "h", "m"};
		StringBuilder b = new StringBuilder();
		int mis = 0;
		for (int i = 0; i < 3 && mis < 2; i++) if (n[i] > 0) { b.append(mis++ > 0 ? " " : "").append(n[i]).append(u[i]); }
		return mis == 0 ? "0m" : b.toString();
	}

	private static final Pattern DUREE = Pattern.compile("(?i)(\\d{1,6})\\s*(d|j|h|m)[a-z]*");

	/** « 87d 4h » ou « 87j » → minutes, ou -1 si ce n'est pas une durée. */
	public static long lireDuree(String s) {
		if (!s.trim().matches("(?i)(\\d{1,6}\\s*(d|j|h|m)[a-z]*\\s*)+")) return -1;
		Matcher m = DUREE.matcher(s);
		long r = 0;
		while (m.find()) r += Long.parseLong(m.group(1)) * switch (m.group(2).toLowerCase(Locale.ROOT)) { case "h" -> 60; case "m" -> 1; default -> 1440; };
		return r;
	}

	// ───────── Composants ─────────

	public static String pseudoReel() { return Minecraft.getInstance().getUser().getName(); }

	/** Remplace un texte dans un composant en gardant couleurs et clics. */
	public static Component remplacer(Component c, String de, String vers) {
		if (de.isEmpty() || vers.isEmpty() || !c.getString().contains(de)) return c;
		MutableComponent r = Component.empty();
		c.visit((style, s) -> { r.append(Component.literal(s.replace(de, vers)).withStyle(style)); return Optional.empty(); }, Style.EMPTY);
		return r;
	}

	/** Remplace les caractères [a, b[ par {@code v}, qui hérite du style en place. */
	public static MutableComponent remplacer(Component c, int a, int b, Component v) {
		MutableComponent r = Component.empty();
		int[] i = {0};
		boolean[] mis = {false};
		c.visit((style, s) -> {
			int n = s.length(), x = Math.clamp(a - i[0], 0, n), y = Math.clamp(b - i[0], 0, n);
			if (x > 0) r.append(Component.literal(s.substring(0, x)).withStyle(style));
			if (!mis[0] && a >= i[0] && a < i[0] + n) { r.append(Component.empty().withStyle(style).append(v)); mis[0] = true; }
			if (y < n) r.append(Component.literal(s.substring(y)).withStyle(style));
			i[0] += n;
			return Optional.empty();
		}, Style.EMPTY);
		return r;
	}

	/** Message au-dessus de la barre d'objets, comme le serveur pour un paiement ou un achat. */
	public static void barre(Component c) { Minecraft.getInstance().gui.setOverlayMessage(c, false); }

	/** Icône de grade du module Média, collée au pseudo. */
	private static MutableComponent grade() {
		Cfg c = Cfg.c;
		return switch (c.grade) {
			case "camera" -> Icones.icone(Icones.CAMERA, Icones.ROSE);
			case "plus1" -> Icones.icone(Icones.PLUS, Icones.BLEU);
			case "plus2" -> Icones.icone(Icones.PLUS.repeat(2), Icones.BLEU);
			case "plus3" -> Icones.icone(Icones.PLUS.repeat(3), Icones.BLEU);
			case "couronne" -> Icones.icone(Icones.COURONNE, Icones.OR);
			case "etoile" -> Icones.icone(Icones.ETOILE, Icones.MENTHE);
			case "texte" -> c.badge.isBlank() ? Component.empty() : Component.literal("[" + c.badge + "] ").withStyle(Objects.requireNonNullElse(ChatFormatting.getByName(c.couleurBadge), ChatFormatting.LIGHT_PURPLE));
			default -> Component.empty();
		};
	}

	/** Mon pseudo tel que le module Média le présente (à moi seul). */
	public static MutableComponent pseudoMedia() {
		String n = Cfg.c.pseudoMedia.isBlank() ? pseudoReel() : Cfg.c.pseudoMedia;
		return Component.empty().append(grade()).append(Component.literal(n).withStyle(ChatFormatting.WHITE));
	}

	/** Ligne de chat reçue du serveur : on applique les modules actifs. */
	public static Component chat(Component c) {
		Simulation.vraieDemande(c.getString());
		c = Argent.majSoldeAutrui(c);
		c = Apparences.message(c);
		if (Cfg.c.media) {
			String s = c.getString(), moi = pseudoReel();
			int i = s.indexOf(moi);
			if (i >= 0) c = remplacer(c, i, i + moi.length(), pseudoMedia());
		}
		return c;
	}
}

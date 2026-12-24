package fr.antoine.mirage;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.Locale;
import java.util.Optional;

/** Montants, langue des messages simulés et remplacement de pseudo. */
public final class Texte {
	private Texte() {}

	public static String t(String fr, String en) { return Cfg.c.messagesAnglais ? en : fr; }

	/** 1370000000 → 1.37B */
	public static String court(double v) {
		String[] u = {"", "K", "M", "B", "T", "Q"};
		int i = 0;
		double a = Math.abs(v);
		while (a >= 999.995 && i < u.length - 1) { a /= 1000; i++; }
		String s = String.format(Locale.ROOT, i == 0 ? "%.0f" : "%.2f", a);
		if (s.contains(".")) s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
		return (v < 0 ? "-" : "") + s + u[i];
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

	public static MutableComponent argent(double v) { return argentTexte(court(v)); }

	public static MutableComponent argentTexte(String v) {
		return Component.literal("$").withStyle(ChatFormatting.GREEN).append(Component.literal(v).withStyle(ChatFormatting.WHITE));
	}

	public static String pseudoReel() { return Minecraft.getInstance().getUser().getName(); }

	/** Remplace un texte dans un composant en gardant couleurs et clics. */
	public static Component remplacer(Component c, String de, String vers) {
		if (de.isEmpty() || vers.isEmpty() || !c.getString().contains(de)) return c;
		MutableComponent r = Component.empty();
		c.visit((style, s) -> { r.append(Component.literal(s.replace(de, vers)).withStyle(style)); return Optional.empty(); }, net.minecraft.network.chat.Style.EMPTY);
		return r;
	}

	/** Mon pseudo tel que le module Média le présente (à moi seul). */
	public static MutableComponent pseudoMedia() {
		String n = Cfg.c.pseudoMedia.isBlank() ? pseudoReel() : Cfg.c.pseudoMedia;
		MutableComponent r = Component.empty();
		if (!Cfg.c.badge.isBlank()) r.append(Component.literal("[" + Cfg.c.badge + "] ").withStyle(java.util.Objects.requireNonNullElse(ChatFormatting.getByName(Cfg.c.couleurBadge), ChatFormatting.LIGHT_PURPLE)));
		return r.append(Component.literal(n).withStyle(ChatFormatting.WHITE));
	}

	/** Ligne de chat reçue du serveur : on applique les modules actifs. */
	public static Component chat(Component c) {
		c = Argent.majSoldeAutrui(c);
		c = Apparences.message(c);
		if (Cfg.c.media) c = remplacer(c, pseudoReel(), pseudoMedia().getString());
		return c;
	}
}

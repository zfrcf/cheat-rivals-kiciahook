package fr.antoine.mirage;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Fausses valeurs dans le tableau du serveur lui-même : ses icônes, sa police et ses couleurs ne bougent pas,
 * seuls les chiffres sont remplacés.
 */
public final class Tableau {
	enum Stat { ARGENT, ECLATS, ELIMINATIONS, MORTS, TEMPS, EQUIPE, REGION }

	/** Vrai pendant que le jeu dessine le tableau latéral. */
	public static boolean enCours;
	/** Le tableau du serveur est affiché avec nos valeurs : inutile de dessiner le nôtre. */
	static boolean serveurAffiche;
	private static Stat sansValeur;

	private Tableau() {}

	private static final String PETITES = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ", NORMALES = "abcdefghijklmnopqrstuvwxyz";

	/** Minuscules sans accents ni petites capitales, un caractère pour un caractère. */
	static String simple(String s) {
		StringBuilder b = new StringBuilder(s.length());
		for (char c : s.toCharArray()) {
			int i = PETITES.indexOf(c);
			char m = i >= 0 ? NORMALES.charAt(i) : Character.toLowerCase(c);
			b.append(m == 'é' || m == 'è' || m == 'ê' ? 'e' : m == 'à' ? 'a' : m);
		}
		return b.toString();
	}

	private static final Pattern NOMBRE = Pattern.compile("\\d[\\d.,]*(?:\\s?(?:[kmbtq])(?![a-z]))?"),
		DUREE = Pattern.compile("\\d+\\s?[a-z]+(?:\\s?\\d+\\s?[a-z]+)*");
	private static final Pattern[] MOTS = {
		Pattern.compile("\\b(?:money|argent|balance|bal|cash|solde)\\b"), Pattern.compile("\\b(?:shards?|eclats?)\\b"),
		Pattern.compile("\\b(?:kills?|eliminations?|tues)\\b"), Pattern.compile("\\b(?:deaths?|morts?)\\b"),
		Pattern.compile("\\b(?:playtime|play time|time played|temps de jeu|temps)\\b"),
		Pattern.compile("\\b(?:team|equipe|clan)\\b"), Pattern.compile("\\b(?:region)\\b")};
	private static final String[] SYMBOLES = {"$", "★☆✦⭐✮◆♦✪", "🗡⚔†", "☠💀", "⌚⏱⏰🕐🕒", "🪓⚑🛡", "☄🌍🌐"};

	private record Partie(Style style, String texte) {}

	private static List<Partie> parties(Component c) {
		List<Partie> l = new ArrayList<>();
		c.visit((st, s) -> { if (!s.isEmpty()) l.add(new Partie(st, s)); return Optional.empty(); }, Style.EMPTY);
		return l;
	}

	/** Reconnaît la ligne à son mot, sinon à son icône, sinon à la couleur de son icône. */
	static Stat reconnaitre(Component c) {
		String s = simple(c.getString());
		if (s.contains("keyall") || s.contains("key all")) return null;
		for (int i = 0; i < MOTS.length; i++) if (MOTS[i].matcher(s).find()) return Stat.values()[i];
		if (!s.matches("(?s).*\\d.*")) return null;
		for (int i = 0; i < SYMBOLES.length; i++) {
			int[] cp = SYMBOLES[i].codePoints().toArray();
			for (int k : cp) if (s.indexOf(k) >= 0) return Stat.values()[i];
		}
		// Icône d'un pack de ressources : un signe isolé, coloré, avant le nombre.
		for (Partie p : parties(c)) {
			String t = p.texte.strip();
			if (t.isEmpty()) continue;
			if (Character.isLetterOrDigit(t.codePointAt(0)) || t.codePointCount(0, t.length()) > 2 && !t.matches("(?s)^\\P{L}\\s*\\d.*")) return null;
			return couleur(p.style.getColor());
		}
		return null;
	}

	private static Stat couleur(TextColor tc) {
		if (tc == null) return null;
		int c = tc.getValue(), r = c >> 16 & 255, v = c >> 8 & 255, b = c & 255, max = Math.max(r, Math.max(v, b)), min = Math.min(r, Math.min(v, b));
		if (max < 60 || (max - min) * 5 < max * 2) return null;
		float d = max - min, h = 60 * (max == r ? (v - b) / d : max == v ? 2 + (b - r) / d : 4 + (r - v) / d);
		if (h < 0) h += 360;
		return h < 15 || h > 335 ? Stat.ELIMINATIONS : h < 45 ? Stat.MORTS : h < 70 ? Stat.TEMPS : h < 170 ? Stat.ARGENT : h > 255 ? Stat.ECLATS : null;
	}

	private static String valeur(Stat s) {
		Cfg c = Cfg.c;
		return switch (s) {
			case ARGENT -> c.sArgent ? Stats.argent() : null;
			case ECLATS -> c.sEclats ? c.eclats : null;
			case ELIMINATIONS -> c.sEliminations ? c.eliminations : null;
			case MORTS -> c.sMorts ? c.morts : null;
			case TEMPS -> c.sTemps ? c.temps : null;
			case EQUIPE -> c.sEquipe ? c.equipe : null;
			case REGION -> c.sEquipe ? c.region : null;
		};
	}

	/** Bornes de la valeur dans la ligne, ou null. */
	private static int[] bornes(Stat q, String brut) {
		String s = simple(brut);
		Matcher mot = MOTS[q.ordinal()].matcher(s);
		int debut = 0;
		if (mot.find()) debut = mot.end();
		if (q == Stat.EQUIPE || q == Stat.REGION) {
			if (debut == 0) return null;
			while (debut < s.length() && (Character.isWhitespace(s.charAt(debut)) || s.charAt(debut) == ':')) debut++;
			int fin = s.length();
			while (fin > debut && Character.isWhitespace(s.charAt(fin - 1))) fin--;
			return fin > debut ? new int[]{debut, fin} : null;
		}
		Matcher m = (q == Stat.TEMPS ? DUREE : NOMBRE).matcher(s);
		int[] r = null;
		if (m.find(debut)) r = new int[]{m.start(), m.end()};
		else if (q == Stat.TEMPS && (m = NOMBRE.matcher(s)).find(debut)) r = new int[]{m.start(), m.end()};
		return r;
	}

	private static Component remplacer(Component c, int a, int b, String v) {
		MutableComponent r = Component.empty();
		int i = 0;
		boolean mis = false;
		for (Partie p : parties(c)) {
			int n = p.texte.length(), x = Math.clamp(a - i, 0, n), y = Math.clamp(b - i, 0, n);
			if (x > 0) r.append(Component.literal(p.texte.substring(0, x)).withStyle(p.style));
			if (!mis && a >= i && a < i + n) { r.append(Component.literal(v).withStyle(p.style)); mis = true; }
			if (y < n) r.append(Component.literal(p.texte.substring(y)).withStyle(p.style));
			i += n;
		}
		return r;
	}

	/** Texte d'une ligne du tableau. */
	public static Component ligne(Component c) {
		sansValeur = null;
		Stat q = reconnaitre(c);
		if (q != null) {
			String v = valeur(q);
			if (v == null) return c;
			int[] b = bornes(q, c.getString());
			if (b != null) return remplacer(c, b[0], b[1], v);
			sansValeur = q;
			return c;
		}
		return Cfg.c.nom.isBlank() ? c : Texte.remplacer(c, Texte.pseudoReel(), Cfg.c.nom);
	}

	/** Colonne de droite : certains serveurs y mettent la valeur. */
	public static Component score(Component c) {
		if (sansValeur == null) return c;
		String v = valeur(sansValeur);
		int[] b = v == null ? null : bornes(sansValeur, c.getString());
		sansValeur = null;
		return b == null ? c : remplacer(c, b[0], b[1], v);
	}

	/** Le tableau du serveur contient-il au moins une statistique reconnue ? */
	public static boolean utilisable(Objective o) {
		if (!Cfg.c.tableauServeur) return false;
		Scoreboard sb = o.getScoreboard();
		int n = 0;
		for (var e : sb.listPlayerScores(o)) {
			if (e.isHidden()) continue;
			if (reconnaitre(PlayerTeam.formatNameForTeam(sb.getPlayersTeam(e.owner()), e.ownerName())) != null) n++;
		}
		return n >= 2;
	}
}

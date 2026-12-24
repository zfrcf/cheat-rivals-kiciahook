package fr.antoine.mirage;

import fr.antoine.mirage.gui.FauxCoffre;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Faux solde et faux paiements. Tout reste sur cet écran : aucune commande interceptée n'atteint le serveur. */
public final class Argent {
	/** Montants « versés » à chaque joueur (pseudo en minuscules). */
	public static final Map<String, Double> payes = new HashMap<>();
	/** Vrai pendant l'écriture d'un message simulé, pour ne pas le retraiter. */
	public static boolean local;
	private static String derniereAlerte = "";
	private static long heureAlerte;

	private Argent() {}

	public static void dire(Component c) {
		local = true;
		try { Minecraft.getInstance().gui.getChat().addMessage(c); } finally { local = false; }
	}

	/** Message affiché dans le chat et au-dessus de la barre d'objets, comme un paiement ou un achat sur le serveur. */
	public static void annoncer(Component c) { dire(c); Texte.barre(c); }

	private static void erreur(String fr, String en) { dire(Component.literal(Texte.t(fr, en)).withStyle(ChatFormatting.RED)); }

	private static boolean connue(String... noms) {
		ClientPacketListener c = Minecraft.getInstance().getConnection();
		if (c != null) for (String n : noms) if (c.getCommands().getRoot().getChild(n) != null) return true;
		return false;
	}

	/** Renvoie false pour bloquer l'envoi au serveur. */
	public static boolean commande(String brute) {
		String[] a = brute.trim().split("\\s+");
		Cfg c = Cfg.c;
		switch (a[0].toLowerCase(Locale.ROOT)) {
			case "pay" -> {
				if (!c.paiement) return vraiPay(brute);
				if (a.length < 3) { erreur("Utilisation : /pay <joueur> <montant>", "Usage: /pay <player> <amount>"); return false; }
				payer(a[1], Texte.lire(a[2]));
				return false;
			}
			case "bal", "balance", "money" -> {
				boolean moi = a.length < 2 || a[1].equalsIgnoreCase(Texte.pseudoReel());
				if (moi) {
					if (!c.solde) return true;
					dire(Component.literal(Texte.t("Tu as ", "You have ")).append(Texte.argentTexte(Texte.complet(c.montant))));
					return false;
				}
				if (!c.majSolde || connue("bal", "balance", "money") && !c.soldes.containsKey(a[1].toLowerCase(Locale.ROOT))) return true;
				dire(soldeAutrui(a[1], soldeDe(a[1])));
				return false;
			}
			case "stats" -> {
				if (!c.stats || !c.sCommande || a.length > 2) return true;
				ouvrir(a.length == 1 || a[1].equalsIgnoreCase(Texte.pseudoReel()) || a[1].equalsIgnoreCase(Stats.nom()) ? FauxCoffre.stats() : FauxCoffre.statsDe(a[1]));
				return false;
			}
			case "sell" -> {
				if (!c.butin || !c.fauxVendre || a.length > 1) return true;
				ouvrir(FauxCoffre.vente());
				return false;
			}
			case "baltop" -> {
				if (!c.solde || !c.fauxClassement) return true;
				classement();
				return false;
			}
			case "ah", "auction", "auctionhouse", "hdv" -> { return !c.commandes || !c.fauxEncheres || !Encheres.commande(a, brute); }
			case "tpaccept", "tpyes", "tpacc" -> { return !Simulation.accepterTp(); }
			case "order", "orders" -> {
				if (!c.commandes || !c.fauxOrdres || a.length > 1) return true;
				ouvrir(fr.antoine.mirage.gui.Marche.ordres(0));
				return false;
			}
			default -> { return true; }
		}
	}

	/** Solde affiché pour un joueur : celui choisi dans le menu, sinon un montant inventé mais stable, plus nos faux paiements. */
	public static double soldeDe(String qui) {
		String k = qui.toLowerCase(Locale.ROOT);
		return Cfg.c.soldes.getOrDefault(k, 1e5 * (1 + Math.floorMod(k.hashCode(), 900))) + payes.getOrDefault(k, 0.0);
	}

	/** Solde qu'on a décidé d'afficher pour ce joueur, ou null si on n'a rien changé. */
	public static Double soldeConnu(String qui) {
		String k = qui.toLowerCase(Locale.ROOT);
		return Cfg.c.soldes.containsKey(k) ? soldeDe(qui) : null;
	}

	/** Faux /baltop : des pseudos inventés, et le joueur à la place que lui vaut son solde. */
	private static void classement() {
		var r = new java.util.Random(System.currentTimeMillis() / 86_400_000L);
		java.util.List<Map.Entry<String, Double>> l = new java.util.ArrayList<>();
		double v = 412e9;
		for (int i = 0; i < 10; i++) { l.add(Map.entry(Simulation.pseudo(r), v)); v *= .55 + r.nextDouble() * .35; }
		Cfg.c.soldes.forEach((q, s) -> l.add(Map.entry(q, soldeDe(q))));
		Map.Entry<String, Double> moi = Map.entry(Stats.nom(), Cfg.c.montant);
		l.add(moi);
		l.sort(Map.Entry.<String, Double>comparingByValue().reversed());
		dire(Component.literal(Texte.t("─── Les plus riches ───", "─── Richest players ───")).withStyle(ChatFormatting.GOLD));
		for (int i = 0; i < l.size(); i++) {
			boolean m = l.get(i) == moi;
			if (i >= 10 && !m) continue;
			dire(Component.literal("#" + (i + 1) + " ").withStyle(ChatFormatting.GRAY).append(Component.literal(l.get(i).getKey()).withStyle(m ? ChatFormatting.YELLOW : ChatFormatting.WHITE)).append(" ").append(Texte.argent(l.get(i).getValue())));
		}
	}

	/** Petit tintement de paiement. */
	static void tinter(float ton) {
		if (Cfg.c.sonPaiement) Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.EXPERIENCE_ORB_PICKUP, ton, .5f));
	}

	/** L'écran de chat se ferme juste après l'envoi : on ouvre le nôtre au tour suivant. */
	private static void ouvrir(FauxCoffre e) { Simulation.plusTard(() -> Minecraft.getInstance().setScreen(e)); }

	private static boolean vraiPay(String brute) {
		if (!Cfg.c.alerteVraiPay || !Cfg.c.dejaPaiement || !connue("pay")) return true;
		long t = System.currentTimeMillis();
		if (brute.equals(derniereAlerte) && t - heureAlerte < 8000) { derniereAlerte = ""; return true; }
		derniereAlerte = brute;
		heureAlerte = t;
		dire(Component.literal("Mirage : le faux /pay est coupé, ce paiement serait RÉEL. Renvoie la même commande dans les 8 s pour confirmer.").withStyle(ChatFormatting.GOLD));
		return false;
	}

	public static void payer(String qui, double v) {
		if (Double.isNaN(v) || v <= 0) { erreur("Montant invalide.", "Invalid amount."); return; }
		if (qui.equalsIgnoreCase(Texte.pseudoReel())) { erreur("Tu ne peux pas te payer toi-même.", "You can't pay yourself."); return; }
		double taxe = v * Cfg.c.taxe / 100;
		if (Cfg.c.solde && v + taxe > Cfg.c.montant) { erreur("Tu n'as pas assez d'argent.", "You don't have enough money."); return; }
		if (Cfg.c.solde) { Cfg.c.montant -= v + taxe; Cfg.plusTard(); Stats.gain(-v - taxe); }
		Stats.historique(qui, -v);
		payes.merge(qui.toLowerCase(Locale.ROOT), v, Double::sum);
		MutableComponent m = Component.literal(Texte.t("Tu as payé ", "You paid ") + qui + " ").append(Texte.argent(v));
		if (taxe > 0) m.append(Texte.taxe(taxe));
		annoncer(m);
		tinter(.8f);
	}

	public static void crediter(double v) { Cfg.c.montant += v; Cfg.plusTard(); Stats.gain(v); }

	private static Component soldeAutrui(String qui, double v) {
		return Component.literal(qui + Texte.t(" a ", " has ")).append(Texte.argent(v));
	}

	private static final Pattern SOLDE = Pattern.compile("^([.\\w]{2,20}) (?:has|a) [^\\w\\s.,]?\\s?([\\d.,]+\\s?[KMBTkmbt]?)\\.?$");

	/** Réponse réelle à « /bal Joueur » : on y ajoute ce qu'on lui a « versé ». */
	public static Component majSoldeAutrui(Component c) {
		if (!Cfg.c.majSolde || payes.isEmpty()) return c;
		Matcher m = SOLDE.matcher(c.getString().trim());
		if (!m.matches()) return c;
		if (Cfg.c.soldes.containsKey(m.group(1).toLowerCase(Locale.ROOT))) return c;
		Double plus = payes.get(m.group(1).toLowerCase(Locale.ROOT));
		double base = Texte.lire(m.group(2));
		// Le reste de la ligne, icône du serveur comprise, ne bouge pas.
		int i = c.getString().indexOf(m.group(2));
		return plus == null || Double.isNaN(base) ? c : Texte.remplacer(c, i, i + m.group(2).length(), Component.literal(Texte.court(base + plus)));
	}

}

package fr.antoine.mirage;

import fr.antoine.mirage.gui.Marche;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/** Faux hôtel des ventes : lots inventés, achats et ventes visibles sur cet écran seulement. */
public final class Encheres {
	public record Lot(ItemStack objet, double prix, String vendeur) {}
	private record Vente(Lot lot, long fin) {}

	private static final Random R = new Random();
	private static final List<Lot> lots = new ArrayList<>();
	private static final List<Vente> miens = new ArrayList<>();
	private static final int TOTAL = 45 * 6;

	private Encheres() {}

	static void oublier() { lots.clear(); miens.clear(); }

	private static final Item[] COURANTS = {Items.TOTEM_OF_UNDYING, Items.END_CRYSTAL, Items.OBSIDIAN, Items.RESPAWN_ANCHOR, Items.ENDER_PEARL, Items.GOLDEN_APPLE, Items.EXPERIENCE_BOTTLE, Items.GOLDEN_CARROT, Items.DIAMOND_BLOCK, Items.EMERALD_BLOCK, Items.GOLD_BLOCK, Items.IRON_BLOCK,
		Items.SPRUCE_LOG, Items.BONE, Items.ARROW, Items.GUNPOWDER, Items.BLAZE_ROD, Items.SLIME_BLOCK, Items.HOPPER, Items.OBSERVER, Items.DISPENSER, Items.STICKY_PISTON, Items.COMPARATOR, Items.TNT, Items.COBWEB, Items.ENDER_CHEST, Items.BOOKSHELF, Items.LAVA_BUCKET, Items.NAME_TAG,
		Items.SUGAR_CANE, Items.KELP, Items.SEA_LANTERN, Items.BLUE_ICE, Items.SPONGE, Items.LAPIS_LAZULI, Items.REDSTONE_BLOCK, Items.SHULKER_SHELL, Items.SCULK, Items.CRYING_OBSIDIAN, Items.WHITE_BANNER, Items.ENDER_EYE, Items.CRAFTER},
		RARES = {Items.ELYTRA, Items.SPAWNER, Items.NETHERITE_INGOT, Items.NETHERITE_BLOCK, Items.ANCIENT_DEBRIS, Items.BEACON, Items.NETHER_STAR, Items.ENCHANTED_GOLDEN_APPLE, Items.DRAGON_HEAD, Items.WITHER_SKELETON_SKULL, Items.HEAVY_CORE, Items.TRIDENT, Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE,
			Items.MUSIC_DISC_PIGSTEP, Items.PURPLE_SHULKER_BOX, Items.WHITE_SHULKER_BOX, Items.BLACK_SHULKER_BOX, Items.RED_SHULKER_BOX, Items.CONDUIT};

	private static ItemStack objet() {
		int d = R.nextInt(100);
		if (d < 14) return switch (R.nextInt(8)) { case 0 -> Kits.casque(); case 1 -> Kits.plastron(); case 2 -> Kits.jambieres(); case 3 -> Kits.bottes(); case 4 -> Kits.epee(); case 5 -> Kits.pioche(); case 6 -> Kits.masse(); default -> Kits.elytres(); };
		if (d < 19) return Kits.shulker(new Item[]{Items.PURPLE_SHULKER_BOX, Items.BLACK_SHULKER_BOX, Items.LIME_SHULKER_BOX}[R.nextInt(3)]);
		ItemStack p = new ItemStack((d < 45 ? RARES : COURANTS)[R.nextInt(d < 45 ? RARES.length : COURANTS.length)]);
		int max = p.getMaxStackSize();
		if (d >= 45) p.setCount(R.nextInt(3) == 0 ? 1 + R.nextInt(max) : max); else if (R.nextInt(4) == 0) p.setCount(1 + R.nextInt(Math.min(max, 16)));
		return p;
	}

	/** Un objet déjà remplacé par « Faux butin » s'afficherait autrement que ce qui est vendu. */
	private static boolean montrable(ItemStack p) { return Apparences.montrer(p) == p; }

	private static double prixVente(ItemStack p) { double v = Prix.de(p) * (.82 + R.nextDouble() * .5), pas = Math.pow(10, Math.floor(Math.log10(Math.max(10, v))) - 2); return Math.rint(v / pas) * pas; }

	public static void renouveler() {
		lots.clear();
		for (int essais = 0; lots.size() < TOTAL && essais < TOTAL * 6; essais++) {
			ItemStack p = objet();
			if (montrable(p)) lots.add(new Lot(p, prixVente(p), Simulation.pseudo()));
		}
	}

	/** Lots affichés, filtrés par un mot (nom affiché ou identifiant) et triés. tri : 0 récents, 1 moins chers, 2 plus chers. */
	public static List<Lot> liste(String mot, int tri) {
		if (lots.isEmpty()) renouveler();
		String q = mot.trim().toLowerCase(Locale.ROOT).replace('_', ' ');
		List<Lot> l = new ArrayList<>(q.isEmpty() ? lots : lots.stream().filter(x -> contient(x.objet, q)).toList());
		// Rien en stock : le marché en propose quand même quelques-uns.
		if (!q.isEmpty() && l.size() < 20) for (Item i : Apparences.chercher(q, 3)) for (int k = 0; k < 24; k++) {
			ItemStack p = new ItemStack(i);
			if (p.getMaxStackSize() > 1) p.setCount(k < 3 ? 1 + R.nextInt(p.getMaxStackSize()) : p.getMaxStackSize());
			if (!montrable(p)) break;
			Lot x = new Lot(p, prixVente(p), Simulation.pseudo());
			l.add(x);
			lots.add(x);
		}
		if (tri > 0) l.sort(java.util.Comparator.comparingDouble(x -> tri == 1 ? x.prix : -x.prix));
		return l;
	}

	private static boolean contient(ItemStack p, String q) {
		return p.getHoverName().getString().toLowerCase(Locale.ROOT).contains(q) || Apparences.idDe(p).orElse("").replace('_', ' ').contains(q);
	}

	public static List<Lot> miens() { return miens.stream().map(Vente::lot).toList(); }

	private static Component nom(ItemStack p) { return Apparences.nomColore(p); }

	/** Achète un lot ; renvoie false si le faux solde ne suffit pas. */
	public static boolean acheter(Lot x) {
		if (Cfg.c.solde && x.prix > Cfg.c.montant) { Argent.dire(Component.literal(Texte.t("Tu n'as pas assez d'argent.", "You don't have enough money.")).withStyle(ChatFormatting.RED)); return false; }
		lots.remove(x);
		if (Cfg.c.solde) Argent.crediter(-x.prix);
		Fantomes.ranger(Minecraft.getInstance().player.getInventory(), x.objet.copy());
		Argent.tinter(.9f);
		Argent.annoncer(Component.literal(Texte.t("Tu as acheté ", "You bought ") + x.objet.getCount() + " ").append(nom(x.objet)).append(Texte.t(" pour ", " for ")).append(Texte.argent(x.prix)));
		return true;
	}

	/** Reprend un lot qu'on avait mis en vente. */
	public static void reprendre(Lot x) {
		if (miens.removeIf(v -> v.lot == x)) Fantomes.ranger(Minecraft.getInstance().player.getInventory(), x.objet.copy());
	}

	/** « /ah », « /ah sell 11k », « /ah totem ». Renvoie true si la commande est traitée ici. */
	static boolean commande(String[] a, String brute) {
		if (a.length > 1 && a[1].equalsIgnoreCase("sell")) { vendre(a.length > 2 ? Texte.lire(a[2]) : Double.NaN); return true; }
		String mot = a.length > 1 ? brute.trim().substring(a[0].length()).trim() : "";
		Simulation.plusTard(() -> Minecraft.getInstance().setScreen(Marche.encheres(mot, 0, 0)));
		return true;
	}

	private static void vendre(double prix) {
		if (Double.isNaN(prix) || prix <= 0) { Argent.dire(Component.literal(Texte.t("Utilisation : /ah sell <prix>", "Usage: /ah sell <price>")).withStyle(ChatFormatting.RED)); return; }
		var j = Minecraft.getInstance().player;
		int i = j.getInventory().getSelectedSlot();
		ItemStack p = Apparences.montrer(Fantomes.voir(i, j.getInventory().getItem(i))).copy();
		if (p.isEmpty()) { Argent.dire(Component.literal(Texte.t("Prends d'abord un objet en main.", "Hold an item first.")).withStyle(ChatFormatting.RED)); return; }
		double taxe = prix * Cfg.c.taxe / 100;
		if (Cfg.c.solde) Argent.crediter(-taxe);
		Fantomes.mettre(j.getInventory(), i, ItemStack.EMPTY);
		miens.add(new Vente(new Lot(p, prix, Texte.pseudoReel()), System.currentTimeMillis() + 5000 + R.nextInt(20_000)));
		MutableComponent m = Component.literal(Texte.t("Tu as mis en vente ", "You listed ") + p.getCount() + " ").append(nom(p)).append(Texte.t(" pour ", " for ")).append(Texte.argent(prix));
		if (taxe > 0) m.append(Texte.taxe(taxe));
		Argent.annoncer(m);
	}

	private static void vendu(String qui, ItemStack p, double prix) {
		if (Cfg.c.solde || Cfg.c.recetteCredite) Argent.crediter(prix);
		Stats.historique(qui, prix);
		Argent.tinter(1.1f);
		Argent.annoncer(Component.literal(qui + Texte.t(" t'a acheté ", " bought your ")).append(nom(p)).append(Texte.t(" pour ", " for ")).append(Texte.argent(prix)));
	}

	/** Pluie de ventes : un objet dont la valeur colle au montant tiré. */
	static void venteSurprise(String qui, double v) {
		ItemStack meilleur = new ItemStack(Items.TOTEM_OF_UNDYING);
		double ecart = Double.MAX_VALUE;
		for (int k = 0; k < 60; k++) {
			ItemStack p = objet();
			double d = Math.abs(Math.log(Prix.de(p) / Math.max(1, v)));
			if (d < ecart) { ecart = d; meilleur = p; }
		}
		vendu(qui, meilleur, v);
	}

	static void tick() {
		if (miens.isEmpty()) return;
		long t = System.currentTimeMillis();
		for (Iterator<Vente> i = miens.iterator(); i.hasNext(); ) {
			Vente v = i.next();
			if (t < v.fin) continue;
			i.remove();
			vendu(Simulation.pseudo(), v.lot.objet, v.lot.prix);
			return;
		}
	}
}

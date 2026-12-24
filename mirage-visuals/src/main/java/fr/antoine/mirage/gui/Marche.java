package fr.antoine.mirage.gui;

import fr.antoine.mirage.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Faux hôtel des ventes (/ah) et faux ordres (/order), disposés comme sur le serveur. */
public final class Marche {
	private Marche() {}

	private static MutableComponent plat(Component c) { return Component.empty().withStyle(Style.EMPTY.withItalic(false).withColor(ChatFormatting.WHITE)).append(c); }
	private static MutableComponent gris(String s) { return Component.literal(s).withStyle(Style.EMPTY.withItalic(false).withColor(ChatFormatting.GRAY)); }
	private static MutableComponent blanc(String s) { return Component.literal(s).withStyle(Style.EMPTY.withItalic(false).withColor(ChatFormatting.WHITE)); }

	static ItemStack avec(ItemStack p, Component... lignes) { ItemStack r = p.copy(); r.set(DataComponents.LORE, new ItemLore(List.of(lignes))); return r; }

	/** Bouton de la dernière rangée : nom blanc, description en gris italique. */
	private static ItemStack bouton(Item i, String nom, String description) {
		ItemStack p = FauxCoffre.icone(i, nom, ChatFormatting.WHITE);
		p.set(DataComponents.LORE, new ItemLore(List.of(Component.literal(description).withStyle(Style.EMPTY.withItalic(true).withColor(ChatFormatting.GRAY)))));
		return p;
	}

	private static ItemStack tri(int n) {
		ItemStack p = FauxCoffre.icone(Items.HOPPER, Texte.t("Trier", "Sort"), ChatFormatting.WHITE);
		String[] l = {Texte.t("Plus récents", "Recently listed"), Texte.t("Moins chers", "Lowest price"), Texte.t("Plus chers", "Highest price")};
		List<Component> c = new ArrayList<>();
		for (int i = 0; i < l.length; i++) c.add(Component.literal((i == n ? "» " : "  ") + l[i]).withStyle(Style.EMPTY.withItalic(false).withColor(i == n ? ChatFormatting.GREEN : ChatFormatting.GRAY)));
		p.set(DataComponents.LORE, new ItemLore(c));
		return p;
	}

	private static void ecran(FauxCoffre f) { Minecraft.getInstance().setScreen(f); }

	// ───────── /ah ─────────

	public static FauxCoffre encheres(String mot, int page, int ordre) {
		List<Encheres.Lot> l = Encheres.liste(mot, ordre);
		int pages = Math.max(1, (l.size() + 44) / 45), n = Math.clamp(page, 0, pages - 1);
		return new FauxCoffre(new SimpleContainer(54), Component.literal(Texte.t("Enchères (Page ", "Auction (Page ") + (n + 1) + ")")) {
			{
				for (int i = 0; i < 45 && n * 45 + i < l.size(); i++) { Encheres.Lot x = l.get(n * 45 + i); c.setItem(i, avec(x.objet(), plat(Texte.argent(x.prix())))); }
				if (n > 0) c.setItem(45, bouton(Items.ARROW, Texte.t("Page précédente", "Previous page"), Texte.t("Clique pour revenir", "Click to go back")));
				c.setItem(47, tri(ordre));
				c.setItem(48, bouton(Items.ENDER_CHEST, Texte.t("Tout afficher", "Show all"), Texte.t("Efface la recherche", "Clears the search")));
				c.setItem(49, bouton(Items.ANVIL, Texte.t("Enchères", "Auction"), Texte.t("Acheter et vendre des objets", "Buy and sell items")));
				c.setItem(50, bouton(Items.SPYGLASS, Texte.t("Rechercher", "Search"), mot.isEmpty() ? Texte.t("Clique pour chercher", "Click to search") : "« " + mot + " »"));
				c.setItem(51, bouton(Items.CHEST, Texte.t("Tes objets", "Your Items"), Texte.t("Clique pour voir", "Click to view")));
				if (n < pages - 1) c.setItem(53, bouton(Items.ARROW, Texte.t("Page suivante", "Next page"), Texte.t("Clique pour continuer", "Click to continue")));
			}

			@Override protected void clic(Slot s, boolean coffre) {
				int i = s.getContainerSlot();
				if (!coffre || s.getItem().isEmpty()) return;
				Sons.clic();
				if (i < 45) { ecran(confirmer(l.get(n * 45 + i), () -> ecran(encheres(mot, n, ordre)))); return; }
				switch (i) {
					case 45 -> ecran(encheres(mot, n - 1, ordre));
					case 47 -> ecran(encheres(mot, 0, (ordre + 1) % 3));
					case 48 -> ecran(encheres("", 0, ordre));
					case 49 -> { Encheres.renouveler(); ecran(encheres(mot, 0, ordre)); }
					case 50 -> minecraft.setScreen(new ChatScreen("/ah ", false));
					case 51 -> ecran(mesObjets());
					case 53 -> ecran(encheres(mot, n + 1, ordre));
					default -> {}
				}
			}
		};
	}

	private static FauxCoffre confirmer(Encheres.Lot x, Runnable retour) {
		return new FauxCoffre(new SimpleContainer(27), Component.literal(Texte.t("Confirmer l'achat", "Confirm Purchase"))) {
			{
				c.setItem(11, FauxCoffre.icone(Items.RED_STAINED_GLASS_PANE, Texte.t("Annuler", "Cancel"), ChatFormatting.RED));
				c.setItem(13, avec(x.objet(), plat(Texte.argent(x.prix())), gris(Texte.t("Vendu par ", "Sold by ") + x.vendeur())));
				c.setItem(15, FauxCoffre.icone(Items.LIME_STAINED_GLASS_PANE, Texte.t("Confirmer", "Confirm"), ChatFormatting.GREEN));
			}

			@Override protected void clic(Slot s, boolean coffre) {
				int i = s.getContainerSlot();
				if (!coffre || i != 11 && i != 15) return;
				Sons.clic();
				if (i == 15) Encheres.acheter(x);
				retour.run();
			}
		};
	}

	private static FauxCoffre mesObjets() {
		List<Encheres.Lot> l = Encheres.miens();
		return new FauxCoffre(new SimpleContainer(54), Component.literal(Texte.t("Enchères -> Tes objets", "Auction -> Your Items"))) {
			{
				for (int i = 0; i < Math.min(45, l.size()); i++) c.setItem(i, avec(l.get(i).objet(), plat(Texte.argent(l.get(i).prix())), Component.empty(), blanc(Texte.t("Clique pour retirer de la vente", "Click to cancel"))));
				c.setItem(49, bouton(Items.ANVIL, Texte.t("Enchères", "Auction"), Texte.t("Clique pour revenir", "Click to go back")));
			}

			@Override protected void clic(Slot s, boolean coffre) {
				int i = s.getContainerSlot();
				if (!coffre || s.getItem().isEmpty()) return;
				Sons.clic();
				if (i == 49) ecran(encheres("", 0, 0));
				else if (i < l.size()) { Encheres.reprendre(l.get(i)); ecran(mesObjets()); }
			}
		};
	}

	// ───────── /order ─────────

	private static final class Ordre {
		final Item objet;
		final double prix;
		final int voulu;
		int livre;
		Ordre(Item objet, double prix, int voulu, int livre) { this.objet = objet; this.prix = prix; this.voulu = voulu; this.livre = livre; }
	}

	private static final Item[] DEMANDES = {Items.ELYTRA, Items.NETHERITE_INGOT, Items.NETHERITE_BLOCK, Items.ENCHANTED_GOLDEN_APPLE, Items.END_CRYSTAL, Items.ANCIENT_DEBRIS, Items.EXPERIENCE_BOTTLE, Items.TOTEM_OF_UNDYING, Items.OBSIDIAN, Items.HOPPER, Items.RESPAWN_ANCHOR, Items.TNT,
		Items.BONE, Items.ARROW, Items.GUNPOWDER, Items.ENDER_PEARL, Items.ENDER_EYE, Items.GOLDEN_CARROT, Items.SHULKER_SHELL, Items.BLAZE_ROD, Items.SPAWNER, Items.IRON_INGOT, Items.GOLD_INGOT, Items.SPRUCE_LOG, Items.KELP, Items.SUGAR_CANE, Items.COBBLESTONE, Items.LAVA_BUCKET,
		Items.CRYING_OBSIDIAN, Items.ENDER_CHEST, Items.SLIME_BALL, Items.DIAMOND_BLOCK, Items.NAME_TAG, Items.SWEET_BERRIES, Items.OBSERVER, Items.BOOKSHELF, Items.SEA_LANTERN, Items.PACKED_ICE};
	private static final List<Ordre> ordres = new ArrayList<>();

	private static void remplirOrdres() {
		Random r = new Random();
		ordres.clear();
		// Un objet déjà remplacé par « Faux butin » s'afficherait autrement que ce qui est demandé.
		List<Item> l = java.util.Arrays.stream(DEMANDES).filter(d -> Apparences.montrer(new ItemStack(d)).is(d)).toList();
		if (l.isEmpty()) return;
		for (int i = 0; i < 45 * 3; i++) {
			Item o = l.get(r.nextInt(l.size()));
			double u = Prix.unite(new ItemStack(o));
			int voulu = u > 1e6 ? 1 + r.nextInt(27) : u > 5e4 ? 64 * (1 + r.nextInt(8)) : new int[]{1000, 2500, 5000, 10_000, 27_000, 50_000, 100_000, 200_000}[r.nextInt(8)];
			ordres.add(new Ordre(o, Math.rint(u * (.75 + r.nextDouble() * .35)), voulu, r.nextInt(3) == 0 ? r.nextInt(voulu) : 0));
		}
		ordres.sort(java.util.Comparator.comparingDouble(o -> -o.prix * (o.voulu - o.livre)));
	}

	/** Le serveur met le nom au pluriel en anglais : « Eyes of Ender », « Lava Buckets ». */
	private static String pluriel(Item i) {
		String s = new ItemStack(i).getHoverName().getString();
		if (!Minecraft.getInstance().options.languageCode.startsWith("en") || s.endsWith("s")) return s;
		int k = s.indexOf(" of ");
		return k > 0 ? s.substring(0, k) + "s" + s.substring(k) : s + "s";
	}

	private static ItemStack fiche(Ordre o) {
		ItemStack p = new ItemStack(o.objet);
		p.set(DataComponents.CUSTOM_NAME, Component.literal(pluriel(o.objet)).withStyle(Style.EMPTY.withItalic(false).withColor(p.getRarity().color())));
		return avec(p, Component.empty(), plat(Texte.argent(o.prix)).append(gris(Texte.t(" l'unité", " each"))), gris(Texte.court(o.livre) + "/" + Texte.court(o.voulu) + Texte.t(" livrés", " Delivered")), Component.empty(), blanc(Texte.t("Clique pour livrer", "Click to deliver items")));
	}

	public static FauxCoffre ordres(int page) {
		if (ordres.isEmpty()) remplirOrdres();
		int pages = Math.max(1, (ordres.size() + 44) / 45), n = Math.clamp(page, 0, pages - 1);
		return new FauxCoffre(new SimpleContainer(54), Component.literal(Texte.t("Ordres (Page ", "Orders (Page ") + (n + 1) + ")")) {
			{ dessiner(); }

			private void dessiner() {
				for (int i = 0; i < 45; i++) c.setItem(i, n * 45 + i < ordres.size() ? fiche(ordres.get(n * 45 + i)) : ItemStack.EMPTY);
				if (n > 0) c.setItem(45, bouton(Items.ARROW, Texte.t("Page précédente", "Previous page"), Texte.t("Clique pour revenir", "Click to go back")));
				c.setItem(47, bouton(Items.HOPPER, Texte.t("Trier", "Sort"), Texte.t("Les plus gros d'abord", "Most money first")));
				c.setItem(48, bouton(Items.AMETHYST_SHARD, Texte.t("Actualiser", "Refresh"), Texte.t("Clique pour voir d'autres ordres", "Click to refresh")));
				c.setItem(49, bouton(Items.BOOK, Texte.t("Ordres", "Orders"), Texte.t("Livre des objets contre de l'argent", "Deliver items for money")));
				c.setItem(50, bouton(Items.SPYGLASS, Texte.t("Rechercher", "Search"), Texte.t("Clique pour chercher", "Click to search")));
				c.setItem(51, bouton(Items.CHEST, Texte.t("Tes ordres", "Your Orders"), Texte.t("Clique pour voir", "Click to view")));
				if (n < pages - 1) c.setItem(53, bouton(Items.ARROW, Texte.t("Page suivante", "Next page"), Texte.t("Clique pour continuer", "Click to continue")));
			}

			@Override protected void clic(Slot s, boolean coffre) {
				int i = s.getContainerSlot();
				if (!coffre || s.getItem().isEmpty()) return;
				Sons.clic();
				if (i < 45) { livrer(ordres.get(n * 45 + i)); dessiner(); return; }
				switch (i) {
					case 45 -> ecran(ordres(n - 1));
					case 48 -> { remplirOrdres(); ecran(ordres(0)); }
					case 50 -> minecraft.setScreen(new ChatScreen("/ah ", false));
					case 51 -> ecran(mesOrdres());
					case 53 -> ecran(ordres(n + 1));
					default -> {}
				}
			}
		};
	}

	/** Livre ce qu'on a, à l'écran, dans l'inventaire : le faux solde monte. */
	private static void livrer(Ordre o) {
		var inv = Minecraft.getInstance().player.getInventory();
		int n = 0;
		for (int k = 0; k < 36 && n < o.voulu - o.livre; k++) {
			ItemStack p = Fantomes.voir(k, inv.getItem(k));
			if (p.isEmpty() || !Apparences.montrer(p).is(o.objet)) continue;
			int pris = Math.min(p.getCount(), o.voulu - o.livre - n);
			Fantomes.enlever(inv, k, pris);
			n += pris;
		}
		if (n == 0) { Argent.dire(Component.literal(Texte.t("Tu n'as pas cet objet.", "You don't have this item.")).withStyle(ChatFormatting.RED)); return; }
		o.livre += n;
		if (o.livre >= o.voulu) ordres.remove(o);
		Argent.crediter(n * o.prix);
		Argent.annoncer(Component.literal(Texte.t("Tu as livré ", "You delivered ") + n + " ").append(new ItemStack(o.objet).getHoverName()).append(Texte.t(" pour ", " for ")).append(Texte.argent(n * o.prix)));
	}

	/** Deux rangées libres, le reste verrouillé, comme sur le serveur. */
	private static FauxCoffre mesOrdres() {
		return new FauxCoffre(new SimpleContainer(54), Component.literal(Texte.t("Ordres -> Tes ordres", "Orders -> Your Orders"))) {
			{
				for (int i = 18; i < 45; i++) c.setItem(i, FauxCoffre.icone(Items.RED_STAINED_GLASS_PANE, Texte.t("Verrouillé", "Locked"), ChatFormatting.RED));
				c.setItem(49, bouton(Items.BOOK, Texte.t("Ordres", "Orders"), Texte.t("Clique pour revenir", "Click to go back")));
			}
			@Override protected void clic(Slot s, boolean coffre) { if (coffre && s.getContainerSlot() == 49) { Sons.clic(); ecran(ordres(0)); } }
		};
	}

	public static void oublier() { ordres.clear(); }
}

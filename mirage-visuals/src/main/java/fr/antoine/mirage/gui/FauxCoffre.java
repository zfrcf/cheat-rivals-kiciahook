package fr.antoine.mirage.gui;

import fr.antoine.mirage.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.Arrays;
import java.util.List;

/** Coffre entièrement local : aucun clic n'est envoyé au serveur. */
public abstract class FauxCoffre extends ContainerScreen {
	protected final SimpleContainer c;

	private static ChestMenu menu(SimpleContainer c) {
		var inv = Minecraft.getInstance().player.getInventory();
		return c.getContainerSize() == 9 ? new ChestMenu(MenuType.GENERIC_9x1, -1, inv, c, 1) : c.getContainerSize() == 54 ? ChestMenu.sixRows(-1, inv, c) : ChestMenu.threeRows(-1, inv, c);
	}

	protected FauxCoffre(SimpleContainer c, Component titre) {
		super(menu(c), Minecraft.getInstance().player.getInventory(), titre);
		this.c = c;
	}

	protected abstract void clic(Slot s, boolean coffre);
	protected void maj() {}
	protected void fermeture() {}

	@Override protected final void slotClicked(Slot s, int i, int bouton, ClickType t) {
		if (s != null && t != ClickType.QUICK_CRAFT && t != ClickType.PICKUP_ALL) clic(s, s.container == c);
	}
	@Override protected void containerTick() { maj(); }
	@Override public void onClose() { fermeture(); minecraft.setScreen(null); }
	@Override public void removed() {}

	@Override public void render(GuiGraphics g, int x, int y, float f) {
		super.render(g, x, y, f);
		Hud.badge(g);
	}

	protected static ItemStack icone(Item i, String nom, ChatFormatting coul, String... lore) {
		ItemStack p = new ItemStack(i);
		p.set(DataComponents.CUSTOM_NAME, Component.literal(nom).withStyle(Style.EMPTY.withItalic(false).withColor(coul)));
		if (lore.length > 0) p.set(DataComponents.LORE, new ItemLore(Arrays.stream(lore).<Component>map(s -> Component.literal(s).withStyle(Style.EMPTY.withItalic(false).withColor(ChatFormatting.GRAY))).toList()));
		return p;
	}

	// ───────── Pile de spawners ─────────

	public static FauxCoffre spawners(BlockPos pos, Blocs.Pile pile) {
		return new FauxCoffre(new SimpleContainer(54), Component.literal(pile.creature.titre(pile.nombre))) {
			{ maj(); }

			private int remplir(int i, Item item, int n) {
				for (; n > 0 && i < 45; i++, n -= 64) c.setItem(i, new ItemStack(item, Math.min(64, n)));
				return i;
			}

			@Override protected void maj() {
				if (Blocs.pileOuverte(pos) != pile) { onClose(); return; }
				pile.produire();
				for (int i = 0; i < 45; i++) c.setItem(i, ItemStack.EMPTY);
				remplir(remplir(0, pile.creature.a, (int) pile.os), pile.creature.b, (int) pile.fleches);
				int pc = (int) (100 * (pile.os + pile.fleches) / Blocs.CAPACITE);
				c.setItem(48, icone(Items.GOLD_INGOT, Texte.t("Tout vendre", "Sell All"), ChatFormatting.GOLD, Texte.t("Clique pour vendre tout le butin", "Click to sell all loot")));
				c.setItem(49, icone(pile.creature.icone, title.getString(), ChatFormatting.GREEN, "(" + pc + Texte.t(" % rempli)", "% filled)"),
					Texte.t("Vaut $", "Worth $") + Texte.court(valeur()), Texte.t("Rapporte $", "Makes $") + Texte.court(pile.nombre * Cfg.c.debitSkelly * 3600 * (pile.creature.prixA + pile.creature.prixB)) + Texte.t(" par heure", " per hour")));
				c.setItem(50, icone(Items.DROPPER, Texte.t("Tout récupérer", "Take all"), ChatFormatting.AQUA));
			}

			private double valeur() { return (int) pile.os * pile.creature.prixA + (int) pile.fleches * pile.creature.prixB; }

			@Override protected void clic(Slot s, boolean coffre) {
				if (!coffre) return;
				int i = s.getContainerSlot();
				if (i < 45 && !s.getItem().isEmpty()) prendre(s.getItem().copy());
				else if (i == 50) for (int k = 0; k < 45; k++) if (!c.getItem(k).isEmpty() && !prendre(c.getItem(k).copy())) break;
				if (i == 48) {
					int n = (int) pile.os + (int) pile.fleches;
					if (n == 0) return;
					double v = valeur();
					pile.os = pile.fleches = 0;
					Argent.crediter(v);
					Argent.dire(Component.literal(Texte.t("Tu as vendu " + n + " objets pour ", "You sold " + n + " items for ")).append(Texte.argent(v)));
				}
				Sons.clic();
				maj();
			}

			private boolean prendre(ItemStack p) {
				int pris = p.getCount() - Fantomes.ranger(minecraft.player.getInventory(), p);
				if (p.is(pile.creature.a)) pile.os -= pris; else pile.fleches -= pris;
				return pris == p.getCount();
			}
		};
	}

	// ───────── Rangements de la fausse base ─────────

	public static FauxCoffre rangement(SimpleContainer c, Component nom, boolean grand, Runnable fermer) {
		return new FauxCoffre(c, grand ? Component.translatable("container.chestDouble") : nom) {
			@Override protected void clic(Slot s, boolean coffre) {
				var inv = minecraft.player.getInventory();
				int i = s.getContainerSlot();
				if (coffre) {
					ItemStack p = s.getItem();
					if (p.isEmpty()) return;
					int reste = Fantomes.ranger(inv, p.copy());
					c.setItem(i, reste == 0 ? ItemStack.EMPTY : p.copyWithCount(reste));
				} else {
					ItemStack p = Fantomes.voir(i, inv.getItem(i));
					for (int k = 0; !p.isEmpty() && k < c.getContainerSize(); k++) if (c.getItem(k).isEmpty()) {
						c.setItem(k, p.copy());
						Fantomes.mettre(inv, i, ItemStack.EMPTY);
						break;
					}
				}
			}
			@Override public void removed() { fermer.run(); }
		};
	}

	// ───────── /sell ─────────

	public static FauxCoffre vente() {
		return new FauxCoffre(new SimpleContainer(54), Component.literal(Texte.t("Vendre", "Sell"))) {
			private double total;
			{ maj(); }

			private double valeur(ItemStack reel) {
				double p = Apparences.prix(reel);
				return (p > 0 ? p : 25) * reel.getCount();
			}

			@Override protected void maj() {
				c.setItem(53, icone(Items.LIME_STAINED_GLASS_PANE, Texte.t("Confirmer la vente", "Confirm sale"), ChatFormatting.GREEN, "$" + Texte.court(total)));
			}

			@Override protected void clic(Slot s, boolean coffre) {
				if (coffre) { if (s.getContainerSlot() == 53) onClose(); return; }
				var inv = minecraft.player.getInventory();
				int i = s.getContainerSlot();
				ItemStack p = Fantomes.voir(i, inv.getItem(i));
				if (p.isEmpty()) return;
				for (int k = 0; k < 53; k++) if (c.getItem(k).isEmpty()) {
					c.setItem(k, p.copy());
					total += valeur(p);
					Fantomes.mettre(inv, i, ItemStack.EMPTY);
					Sons.clic();
					maj();
					return;
				}
			}

			@Override protected void fermeture() {
				if (total <= 0) return;
				Argent.crediter(total);
				Argent.dire(Component.literal(Texte.t("Vente effectuée : ", "Sold for ")).append(Texte.argent(total)));
			}
		};
	}

	// ───────── /stats ─────────

	public static FauxCoffre stats() {
		Cfg k = Cfg.c;
		return stats(Stats.nom(), ResolvableProfile.createResolved(Minecraft.getInstance().getGameProfile()), k.montant, k.eclats, k.eliminations, k.morts, k.temps, k.equipe, k.region);
	}

	/** Statistiques inventées pour un autre joueur : toujours les mêmes pour un même pseudo. */
	public static FauxCoffre statsDe(String nom) {
		var r = new java.util.Random(nom.toLowerCase(java.util.Locale.ROOT).hashCode());
		int e = r.nextInt(3000), m = 20 + r.nextInt(2500);
		return stats(nom, ResolvableProfile.createUnresolved(nom), Argent.soldeDe(nom), Texte.court(r.nextInt(40_000)), String.valueOf(e), String.valueOf(m), 1 + r.nextInt(160) + Texte.t("j", "D"), "—", new String[]{"EU", "NA", "AS"}[r.nextInt(3)]);
	}

	private static FauxCoffre stats(String nom, ResolvableProfile profil, double argent, String eclats, String elim, String morts, String temps, String equipe, String region) {
		FauxCoffre f = new FauxCoffre(new SimpleContainer(27), Component.literal(Texte.t("Stats de " + nom, nom + "'s stats"))) {
			@Override protected void clic(Slot s, boolean coffre) { if (coffre && !s.getItem().is(Items.BLACK_STAINED_GLASS_PANE)) Sons.clic(); }
		};
		vitrer(f, 0, 27);
		ItemStack tete = icone(Items.PLAYER_HEAD, nom, ChatFormatting.YELLOW, Texte.t("Équipe : ", "Team: ") + equipe, Texte.t("Région : ", "Region: ") + region);
		tete.set(DataComponents.PROFILE, profil);
		f.c.setItem(4, tete);
		stat(f, 10, Items.EMERALD, Texte.t("Argent", "Money"), ChatFormatting.GREEN, "$" + Texte.court(argent), "$" + Texte.complet(argent));
		stat(f, 11, Items.AMETHYST_SHARD, Texte.t("Éclats", "Shards"), ChatFormatting.LIGHT_PURPLE, eclats, null);
		stat(f, 12, Items.DIAMOND_SWORD, Texte.t("Éliminations", "Kills"), ChatFormatting.RED, elim, null);
		stat(f, 13, Items.SKELETON_SKULL, Texte.t("Morts", "Deaths"), ChatFormatting.GOLD, morts, null);
		double e = Texte.lire(elim), m = Texte.lire(morts);
		stat(f, 14, Items.TARGET, "Ratio", ChatFormatting.WHITE, Double.isNaN(e) || Double.isNaN(m) ? "—" : String.format(java.util.Locale.ROOT, "%.2f", e / Math.max(1, m)), null);
		stat(f, 15, Items.CLOCK, Texte.t("Temps de jeu", "Playtime"), ChatFormatting.YELLOW, temps, null);
		stat(f, 16, Items.COMPASS, Texte.t("Équipe", "Team"), ChatFormatting.AQUA, equipe, region);
		return f;
	}

	private static void vitrer(FauxCoffre f, int a, int b) {
		ItemStack vitre = new ItemStack(Items.BLACK_STAINED_GLASS_PANE);
		vitre.set(DataComponents.TOOLTIP_DISPLAY, new TooltipDisplay(true, new java.util.LinkedHashSet<>()));
		for (int i = a; i < b; i++) f.c.setItem(i, vitre.copy());
	}

	// ───────── /order ─────────

	private record Ordre(Item objet, double prix, int voulu, String qui) {}
	private static final Object[][] DEMANDES = {{Items.BONE, 90}, {Items.ARROW, 45}, {Items.NETHERITE_INGOT, 18e6}, {Items.ELYTRA, 685e6}, {Items.DIAMOND, 25e3}, {Items.TOTEM_OF_UNDYING, 1.2e6}, {Items.ENCHANTED_GOLDEN_APPLE, 9e6},
		{Items.OBSIDIAN, 150}, {Items.END_CRYSTAL, 6e3}, {Items.GUNPOWDER, 160}, {Items.ENDER_PEARL, 300}, {Items.GOLDEN_CARROT, 420}, {Items.EXPERIENCE_BOTTLE, 900}, {Items.SHULKER_SHELL, 2.4e6}, {Items.BLAZE_ROD, 260},
		{Items.SPAWNER, 4.5e6}, {Items.IRON_INGOT, 220}, {Items.ANCIENT_DEBRIS, 7.7e6}, {Items.SPRUCE_LOG, 60}, {Items.KELP, 12}, {Items.SUGAR_CANE, 18}};

	/** Faux menu d'ordres : on livre ce qu'on a (à l'écran) dans l'inventaire et le faux solde monte. */
	public static FauxCoffre ordres() {
		return new FauxCoffre(new SimpleContainer(54), Component.literal(Texte.t("Ordres", "Orders"))) {
			private final java.util.List<Ordre> l = new java.util.ArrayList<>();
			{ melanger(); }

			private void melanger() {
				l.clear();
				var r = new java.util.Random();
				// Un objet déjà remplacé par « Faux butin » s'afficherait autrement que ce qui est demandé.
				List<Object[]> possibles = java.util.Arrays.stream(DEMANDES).filter(d -> Apparences.montrer(new ItemStack((Item) d[0])).is((Item) d[0])).toList();
				for (int i = 0; i < 45; i++) {
					Object[] d = possibles.get(r.nextInt(possibles.size()));
					double prix = ((Number) d[1]).doubleValue() * (.8 + r.nextDouble() * .5);
					l.add(new Ordre((Item) d[0], prix, prix > 1e5 ? 1 + r.nextInt(64) : 1000 * (1 + r.nextInt(900)), Simulation.pseudo()));
				}
				l.sort(java.util.Comparator.comparingDouble(o -> -o.prix * o.voulu));
				for (int i = 0; i < 45; i++) dessiner(i);
				vitrer(this, 45, 54);
				c.setItem(49, icone(Items.SUNFLOWER, Texte.t("Actualiser", "Refresh"), ChatFormatting.GOLD, Texte.t("Affiche d'autres ordres", "Show other orders")));
			}

			private void dessiner(int i) {
				Ordre o = l.get(i);
				ItemStack p = new ItemStack(o.objet);
				p.set(DataComponents.LORE, new ItemLore(List.of(gris("$" + Texte.court(o.prix) + Texte.t(" l'unité", " each"), ChatFormatting.GREEN), gris(Texte.court(o.voulu) + Texte.t(" demandés", " wanted"), ChatFormatting.WHITE),
					gris(Texte.t("par ", "by ") + o.qui, ChatFormatting.GRAY), gris(Texte.t("Clique pour livrer", "Click to deliver"), ChatFormatting.YELLOW))));
				c.setItem(i, p);
			}

			private Component gris(String t, ChatFormatting f) { return Component.literal(t).withStyle(Style.EMPTY.withItalic(false).withColor(f)); }

			@Override protected void clic(Slot s, boolean coffre) {
				if (!coffre) return;
				int i = s.getContainerSlot();
				Sons.clic();
				if (i == 49) { melanger(); return; }
				if (i >= 45) return;
				Ordre o = l.get(i);
				var inv = minecraft.player.getInventory();
				int n = 0;
				for (int k = 0; k < 36 && n < o.voulu; k++) {
					ItemStack p = Fantomes.voir(k, inv.getItem(k));
					if (p.isEmpty() || !Apparences.montrer(p).is(o.objet)) continue;
					int pris = Math.min(p.getCount(), o.voulu - n);
					Fantomes.enlever(inv, k, pris);
					n += pris;
				}
				if (n == 0) { Argent.dire(Component.literal(Texte.t("Tu n'as pas cet objet.", "You don't have this item.")).withStyle(ChatFormatting.RED)); return; }
				Argent.crediter(n * o.prix);
				Argent.dire(Component.literal(Texte.t("Tu as livré ", "You delivered ") + n + " ").append(new ItemStack(o.objet).getHoverName()).append(Texte.t(" pour ", " for ")).append(Texte.argent(n * o.prix)));
				l.set(i, new Ordre(o.objet, o.prix, Math.max(1, o.voulu - n), o.qui));
				dessiner(i);
			}
		};
	}

	private static void stat(FauxCoffre f, int i, Item objet, String nom, ChatFormatting coul, String valeur, String detail) {
		ItemStack p = icone(objet, nom, coul);
		List<Component> l = new java.util.ArrayList<>();
		l.add(Component.literal(valeur).withStyle(Style.EMPTY.withItalic(false).withColor(ChatFormatting.WHITE)));
		if (detail != null) l.add(Component.literal(detail).withStyle(Style.EMPTY.withItalic(false).withColor(ChatFormatting.DARK_GRAY)));
		p.set(DataComponents.LORE, new ItemLore(l));
		p.set(DataComponents.ATTRIBUTE_MODIFIERS, net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY);
		f.c.setItem(i, p);
	}
}

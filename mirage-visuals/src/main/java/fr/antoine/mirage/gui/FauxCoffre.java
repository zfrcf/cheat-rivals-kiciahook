package fr.antoine.mirage.gui;

import fr.antoine.mirage.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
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
	/** La case contient un objet fictif, et non un bouton : son prix s'affiche sous son nom. */
	public boolean objetFictif(Slot s) { return false; }

	@Override protected final void slotClicked(Slot s, int i, int bouton, ClickType t) {
		if (s != null && t != ClickType.QUICK_CRAFT && t != ClickType.PICKUP_ALL) clic(s, s.container == c);
	}
	@Override protected void containerTick() { maj(); }
	@Override public void onClose() { fermeture(); minecraft.setScreen(null); }
	@Override public void removed() {}

	static ItemStack icone(Item i, String nom, ChatFormatting coul, String... lore) {
		ItemStack p = new ItemStack(i);
		p.set(DataComponents.CUSTOM_NAME, Component.literal(nom).withStyle(Style.EMPTY.withItalic(false).withColor(coul)));
		if (lore.length > 0) p.set(DataComponents.LORE, new ItemLore(Arrays.stream(lore).<Component>map(s -> Component.literal(s).withStyle(Style.EMPTY.withItalic(false).withColor(ChatFormatting.GRAY))).toList()));
		return p;
	}

	// ───────── Pile de spawners ─────────

	public static FauxCoffre spawners(BlockPos pos, Blocs.Pile pile) {
		return new FauxCoffre(new SimpleContainer(54), Component.literal(pile.creature.titre(pile.nombre))) {
			private int page;
			{ maj(); }

			private int cases(Item i, double n) { int m = new ItemStack(i).getMaxStackSize(); return ((int) n + m - 1) / m; }

			private ItemStack tas(Item i, double n, int rang) { int m = new ItemStack(i).getMaxStackSize(); return new ItemStack(i, Math.min(m, (int) n - rang * m)); }

			@Override protected void maj() {
				if (Blocs.pileOuverte(pos) != pile) { onClose(); return; }
				pile.produire();
				int a = cases(pile.creature.a, pile.os), total = a + cases(pile.creature.b, pile.fleches), pages = Math.max(1, (total + 44) / 45);
				page = Math.clamp(page, 0, pages - 1);
				for (int i = 0; i < 45; i++) {
					int k = page * 45 + i;
					c.setItem(i, k < a ? tas(pile.creature.a, pile.os, k) : k < total ? tas(pile.creature.b, pile.fleches, k - a) : ItemStack.EMPTY);
				}
				int pc = (int) (100 * (pile.os + pile.fleches) / Blocs.CAPACITE);
				c.setItem(45, page > 0 ? icone(Items.ARROW, Texte.t("Page précédente", "Previous page"), ChatFormatting.WHITE) : ItemStack.EMPTY);
				c.setItem(48, icone(Items.GOLD_INGOT, Texte.t("Tout vendre", "Sell All"), ChatFormatting.GOLD, Texte.t("Clique pour vendre tout le butin", "Click to sell all loot")));
				c.setItem(49, icone(pile.creature.icone, title.getString(), ChatFormatting.GREEN, "(" + pc + Texte.t(" % rempli)", "% filled)"),
					Texte.t("Vaut $ ", "Worth $ ") + Texte.court(valeur()), Texte.t("Rapporte $ ", "Makes $ ") + Texte.court(pile.nombre * Cfg.c.debitSkelly * 3600 * (pile.creature.prixA + pile.creature.prixB)) + Texte.t(" par heure", " per hour")));
				c.setItem(50, icone(Items.DROPPER, Texte.t("Tout récupérer", "Take all"), ChatFormatting.AQUA));
				c.setItem(53, page < pages - 1 ? icone(Items.ARROW, Texte.t("Page suivante", "Next page"), ChatFormatting.WHITE) : ItemStack.EMPTY);
			}

			private double valeur() { return (int) pile.os * pile.creature.prixA + (int) pile.fleches * pile.creature.prixB; }
			@Override public boolean objetFictif(Slot s) { return s.getContainerSlot() < 45; }

			@Override protected void clic(Slot s, boolean coffre) {
				if (!coffre || s.getItem().isEmpty()) return;
				int i = s.getContainerSlot();
				if (i < 45) prendre(s.getItem().copy());
				else if (i == 45) page--;
				else if (i == 53) page++;
				else if (i == 50) for (int k = 0; k < 45; k++) if (!c.getItem(k).isEmpty() && !prendre(c.getItem(k).copy())) break;
				if (i == 48) {
					double v = valeur();
					if (v == 0) return;
					pile.os = pile.fleches = 0;
					Argent.crediter(v);
					Argent.annoncer(Texte.argent(v));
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
			@Override public boolean objetFictif(Slot s) { return true; }
		};
	}

	// ───────── /sell ─────────

	public static FauxCoffre vente() {
		return new FauxCoffre(new SimpleContainer(54), Component.literal(Texte.t("Vendre", "Sell"))) {
			private double total;
			{ maj(); }

			private double valeur(ItemStack reel) {
				double p = Apparences.prix(reel);
				return p > 0 ? p * reel.getCount() : Prix.de(Apparences.montrer(reel));
			}

			@Override protected void maj() {
				c.setItem(53, icone(Items.LIME_STAINED_GLASS_PANE, Texte.t("Confirmer la vente", "Confirm sale"), ChatFormatting.GREEN, "$ " + Texte.court(total)));
			}
			@Override public boolean objetFictif(Slot s) { return s.getContainerSlot() < 53; }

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
				Argent.annoncer(Texte.argent(total));
			}
		};
	}

	// ───────── /stats ─────────

	public static FauxCoffre stats() {
		Cfg k = Cfg.c;
		return stats(Stats.nom(), ResolvableProfile.createResolved(Minecraft.getInstance().getGameProfile()), k.montant, k.eclats, k.eliminations, k.morts, Stats.temps(), k.blocsPoses, k.blocsCasses, k.creaturesTuees, k.depense, k.vendu);
	}

	/** Statistiques inventées pour un autre joueur : toujours les mêmes pour un même pseudo. */
	public static FauxCoffre statsDe(String nom) {
		var r = new java.util.Random(nom.toLowerCase(java.util.Locale.ROOT).hashCode());
		double argent = Argent.soldeDe(nom);
		return stats(nom, ResolvableProfile.createUnresolved(nom), argent, Texte.court(r.nextInt(6000)), String.valueOf(r.nextInt(3000)), String.valueOf(20 + r.nextInt(2500)), Texte.duree(600 + r.nextInt(230_000)),
			Texte.court(r.nextInt(400_000)), Texte.court(r.nextInt(900_000)), Texte.court(r.nextInt(60_000)), "$ " + Texte.court(argent * r.nextDouble()), "$ " + Texte.court(argent * (1 + r.nextDouble() * 4)));
	}

	private static FauxCoffre stats(String nom, ResolvableProfile profil, double argent, String eclats, String elim, String morts, String temps, String poses, String casses, String creatures, String depense, String vendu) {
		FauxCoffre f = new FauxCoffre(new SimpleContainer(27), Component.literal(Texte.t("Stats de " + nom, nom + "'s stats"))) {
			@Override protected void clic(Slot s, boolean coffre) { if (coffre && !s.getItem().isEmpty()) Sons.clic(); }
		};
		double e = Texte.lire(elim), m = Texte.lire(morts);
		ItemStack tete = icone(Items.PLAYER_HEAD, nom, ChatFormatting.YELLOW, "Ratio : " + (Double.isNaN(e) || Double.isNaN(m) ? "—" : String.format(java.util.Locale.ROOT, "%.2f", e / Math.max(1, m))));
		tete.set(DataComponents.PROFILE, profil);
		f.c.setItem(4, tete);
		stat(f, 9, Items.EMERALD, Texte.t("Argent", "Money"), ChatFormatting.GREEN, "$ " + Texte.court(argent), "$ " + Texte.complet(argent));
		stat(f, 10, Items.AMETHYST_SHARD, Texte.t("Éclats", "Shards"), ChatFormatting.LIGHT_PURPLE, eclats, null);
		stat(f, 11, Items.DIAMOND_SWORD, Texte.t("Éliminations", "Kills"), ChatFormatting.RED, elim, null);
		stat(f, 12, Items.SKELETON_SKULL, Texte.t("Morts", "Deaths"), ChatFormatting.GOLD, morts, null);
		stat(f, 13, Items.CLOCK, Texte.t("Temps de jeu", "Playtime"), ChatFormatting.YELLOW, temps, null);
		stat(f, 14, Items.GRASS_BLOCK, Texte.t("Blocs posés", "Blocks placed"), ChatFormatting.WHITE, poses, null);
		stat(f, 15, Items.NETHERITE_PICKAXE, Texte.t("Blocs cassés", "Blocks broken"), ChatFormatting.WHITE, casses, null);
		stat(f, 16, Items.ZOMBIE_HEAD, Texte.t("Créatures tuées", "Mobs killed"), ChatFormatting.WHITE, creatures, null);
		stat(f, 17, Items.CHEST, Texte.t("Dépensé en boutique", "Spent on shop"), ChatFormatting.WHITE, depense, null);
		stat(f, 22, Items.GOLD_INGOT, Texte.t("Gagné avec /sell", "Made from /sell"), ChatFormatting.WHITE, vendu, null);
		return f;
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

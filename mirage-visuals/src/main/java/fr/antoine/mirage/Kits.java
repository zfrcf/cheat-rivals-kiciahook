package fr.antoine.mirage;

import net.minecraft.client.Minecraft;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.List;

/** Équipements enchantés visuels : auto regear, présentoirs, coffres et hôtel des ventes. */
public final class Kits {
	/** Un kit complet : casque, plastron, jambières, bottes, main secondaire, puis les 36 cases (0 à 8 = barre d'objets). */
	public record Kit(ItemStack[] armure, ItemStack secondaire, ItemStack[] cases) {}
	public static final String[][] NOMS = {{"cristal", "Cristal PvP"}, {"masse", "Masse"}, {"minage", "Minage"}};

	private Kits() {}

	private static ItemStack e(Item i, Object... ench) {
		ItemStack p = new ItemStack(i);
		var l = Minecraft.getInstance().level;
		if (l == null) return p;
		HolderLookup<Enchantment> r = l.registryAccess().lookup(Registries.ENCHANTMENT).orElse(null);
		if (r != null) for (int k = 0; k < ench.length; k += 2) {
			int n = (Integer) ench[k + 1];
			@SuppressWarnings("unchecked") ResourceKey<Enchantment> cle = (ResourceKey<Enchantment>) ench[k];
			r.get(cle).ifPresent(h -> p.enchant(h, n));
		}
		return p;
	}

	public static ItemStack casque() { return e(Items.NETHERITE_HELMET, Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1, Enchantments.RESPIRATION, 3, Enchantments.AQUA_AFFINITY, 1); }
	public static ItemStack plastron() { return e(Items.NETHERITE_CHESTPLATE, Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1); }
	public static ItemStack jambieres() { return e(Items.NETHERITE_LEGGINGS, Enchantments.BLAST_PROTECTION, 4, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1, Enchantments.SWIFT_SNEAK, 3); }
	public static ItemStack bottes() { return e(Items.NETHERITE_BOOTS, Enchantments.PROTECTION, 4, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1, Enchantments.FEATHER_FALLING, 4, Enchantments.DEPTH_STRIDER, 3); }
	public static ItemStack epee() { return e(Items.NETHERITE_SWORD, Enchantments.SHARPNESS, 5, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1, Enchantments.LOOTING, 3, Enchantments.SWEEPING_EDGE, 3); }
	public static ItemStack pioche() { return e(Items.NETHERITE_PICKAXE, Enchantments.EFFICIENCY, 5, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1, Enchantments.FORTUNE, 3); }
	public static ItemStack hache() { return e(Items.NETHERITE_AXE, Enchantments.SHARPNESS, 5, Enchantments.EFFICIENCY, 5, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1); }
	public static ItemStack pelle() { return e(Items.NETHERITE_SHOVEL, Enchantments.EFFICIENCY, 5, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1, Enchantments.SILK_TOUCH, 1); }
	public static ItemStack masse() { return e(Items.MACE, Enchantments.DENSITY, 5, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1, Enchantments.WIND_BURST, 3); }
	public static ItemStack elytres() { return e(Items.ELYTRA, Enchantments.UNBREAKING, 3, Enchantments.MENDING, 1); }

	private static ItemStack n(Item i, int n) { return new ItemStack(i, n); }

	/** Shulker de regear remplie, comme celles rangées dans un stash. */
	public static ItemStack shulker(Item couleur) {
		ItemStack p = new ItemStack(couleur);
		List<ItemStack> l = new java.util.ArrayList<>(List.of(casque(), plastron(), jambieres(), bottes(), epee(), pioche(), n(Items.GOLDEN_APPLE, 64), n(Items.END_CRYSTAL, 64), n(Items.END_CRYSTAL, 64),
			n(Items.OBSIDIAN, 64), n(Items.OBSIDIAN, 64), n(Items.EXPERIENCE_BOTTLE, 64), n(Items.EXPERIENCE_BOTTLE, 64), n(Items.RESPAWN_ANCHOR, 64), n(Items.GLOWSTONE, 64), n(Items.ENDER_PEARL, 16), n(Items.ENDER_PEARL, 16)));
		while (l.size() < 27) l.add(n(Items.TOTEM_OF_UNDYING, 1));
		p.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(l));
		return p;
	}

	/** Boîte remplie d'un seul objet. */
	public static ItemStack boite(Item couleur, ItemStack p) {
		ItemStack b = new ItemStack(couleur);
		List<ItemStack> l = new java.util.ArrayList<>();
		for (int i = 0; i < 27; i++) l.add(p.copy());
		b.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(l));
		return b;
	}

	/** Contenu du kit choisi. Les cases laissées vides gardent ce que le joueur a déjà. */
	public static Kit kit(String nom) {
		ItemStack[] a = {casque(), plastron(), jambieres(), bottes()}, c = new ItemStack[36];
		switch (nom) {
			case "masse" -> {
				a[1] = elytres();
				ItemStack[] b = {masse(), epee(), hache(), n(Items.WIND_CHARGE, 64), n(Items.ENDER_PEARL, 16), n(Items.GOLDEN_APPLE, 64), n(Items.FIREWORK_ROCKET, 64), n(Items.TOTEM_OF_UNDYING, 1), n(Items.EXPERIENCE_BOTTLE, 64)};
				System.arraycopy(b, 0, c, 0, 9);
				c[9] = plastron(); c[10] = n(Items.WIND_CHARGE, 64); c[11] = n(Items.WIND_CHARGE, 64); c[12] = n(Items.ENDER_PEARL, 16); c[13] = n(Items.ENDER_PEARL, 16); c[14] = n(Items.COBWEB, 64); c[15] = n(Items.WATER_BUCKET, 1); c[16] = n(Items.EXPERIENCE_BOTTLE, 64); c[17] = n(Items.FIREWORK_ROCKET, 64);
			}
			case "minage" -> {
				ItemStack[] b = {pioche(), pelle(), hache(), epee(), n(Items.TORCH, 64), n(Items.GOLDEN_CARROT, 64), n(Items.WATER_BUCKET, 1), n(Items.ENDER_CHEST, 64), n(Items.FIREWORK_ROCKET, 64)};
				System.arraycopy(b, 0, c, 0, 9);
				c[9] = elytres(); c[10] = n(Items.EXPERIENCE_BOTTLE, 64); c[11] = n(Items.EXPERIENCE_BOTTLE, 64); c[12] = n(Items.OBSIDIAN, 64); c[13] = n(Items.ENDER_PEARL, 16); c[14] = n(Items.GOLDEN_APPLE, 64);
				for (int i = 15; i < 21; i++) c[i] = n(Items.PURPLE_SHULKER_BOX, 1);
				for (int i = 21; i < 24; i++) c[i] = n(Items.TOTEM_OF_UNDYING, 1);
				return new Kit(a, n(Items.TOTEM_OF_UNDYING, 1), c);
			}
			default -> {
				ItemStack[] b = {epee(), n(Items.END_CRYSTAL, 64), n(Items.OBSIDIAN, 64), n(Items.RESPAWN_ANCHOR, 64), n(Items.GLOWSTONE, 64), n(Items.ENDER_PEARL, 16), n(Items.GOLDEN_APPLE, 64), pioche(), n(Items.EXPERIENCE_BOTTLE, 64)};
				System.arraycopy(b, 0, c, 0, 9);
				c[9] = n(Items.END_CRYSTAL, 64); c[10] = n(Items.OBSIDIAN, 64); c[11] = n(Items.EXPERIENCE_BOTTLE, 64); c[12] = n(Items.EXPERIENCE_BOTTLE, 64); c[13] = n(Items.ENDER_PEARL, 16); c[14] = n(Items.ENDER_PEARL, 16); c[15] = n(Items.GOLDEN_APPLE, 64); c[16] = n(Items.RESPAWN_ANCHOR, 64); c[17] = n(Items.GLOWSTONE, 64);
			}
		}
		for (int i = 18; i < 36; i++) if (c[i] == null) c[i] = n(Items.TOTEM_OF_UNDYING, 1);
		return new Kit(a, n(Items.TOTEM_OF_UNDYING, 1), c);
	}
}

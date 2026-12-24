package fr.antoine.mirage;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.HashMap;
import java.util.Map;

/** Cours fictifs à l'unité, calés sur ceux vus dans des vidéos de décembre 2026. */
public final class Prix {
	private static final Map<String, Double> COURS = new HashMap<>();

	private Prix() {}

	private static void p(double v, String... ids) { for (String i : ids) COURS.put(i, v); }

	static {
		p(640e6, "elytra"); p(12e9, "dragon_egg"); p(140e6, "dragon_head"); p(95e6, "mace"); p(80e6, "heavy_core"); p(45e6, "trident");
		p(38e6, "beacon"); p(35e6, "nether_star"); p(9.5e6, "wither_skeleton_skull"); p(15e6, "spawner"); p(162e6, "netherite_block"); p(18e6, "netherite_ingot");
		p(7.7e6, "ancient_debris"); p(4.2e6, "netherite_scrap"); p(6e6, "netherite_upgrade_smithing_template"); p(2.4e6, "shulker_shell");
		p(24e6, "netherite_helmet"); p(27e6, "netherite_chestplate"); p(26e6, "netherite_leggings"); p(25e6, "netherite_boots");
		p(21e6, "netherite_sword", "netherite_axe"); p(22e6, "netherite_pickaxe"); p(19e6, "netherite_shovel", "netherite_hoe");
		p(280e3, "diamond_helmet", "diamond_boots"); p(410e3, "diamond_chestplate", "diamond_leggings"); p(190e3, "diamond_sword", "diamond_axe", "diamond_pickaxe");
		p(94.8e3, "totem_of_undying"); p(90e3, "respawn_anchor"); p(6e3, "end_crystal"); p(300, "ender_pearl"); p(505, "ender_eye"); p(715, "obsidian"); p(2.2e3, "crying_obsidian");
		p(420, "glowstone", "golden_carrot"); p(16e3, "golden_apple"); p(9e6, "enchanted_golden_apple"); p(900, "experience_bottle", "sea_lantern"); p(45, "cooked_beef");
		p(10.4e3, "diamond"); p(94e3, "diamond_block"); p(1.9e3, "emerald"); p(17e3, "emerald_block"); p(2.1e3, "gold_ingot"); p(19e3, "gold_block"); p(220, "iron_ingot"); p(2e3, "iron_block");
		p(90, "lapis_lazuli", "bone", "chest"); p(110, "redstone", "barrel"); p(1e3, "redstone_block"); p(40, "coal", "rotten_flesh"); p(60, "copper_ingot", "sculk", "glass"); p(130, "quartz", "oak_log", "firework_rocket"); p(180, "amethyst_shard");
		p(5.2e6, "shulker_box"); p(7.2e3, "ender_chest"); p(12.4e3, "hopper"); p(15.4e3, "observer"); p(17.5e3, "dispenser"); p(6e3, "dropper", "ghast_tear"); p(3.8e3, "piston"); p(4.7e3, "sticky_piston");
		p(2.5e3, "repeater"); p(7.8e3, "comparator"); p(26e3, "crafter"); p(1.4e3, "tnt"); p(12e3, "tnt_minecart", "lava_bucket", "bookshelf"); p(160, "gunpowder", "spruce_log", "prismarine");
		p(700, "bone_block", "water_bucket"); p(45, "arrow"); p(55, "string"); p(70, "spider_eye"); p(260, "blaze_rod"); p(140, "blaze_powder"); p(570, "slime_ball"); p(5.1e3, "slime_block"); p(320, "honey_bottle");
		p(190, "book"); p(5.2e3, "cobweb"); p(600, "name_tag"); p(5e3, "saddle"); p(40e3, "sponge"); p(3e3, "dragon_breath"); p(24, "sweet_berries"); p(18, "sugar_cane"); p(12, "kelp"); p(8, "bamboo", "deepslate"); p(22, "cactus");
		p(100, "moss_block"); p(5, "cobblestone"); p(2, "stone"); p(40, "sand"); p(25, "gravel"); p(300, "ice"); p(2.6e3, "packed_ice"); p(9e3, "blue_ice"); p(45e3, "sculk_shrieker"); p(30e3, "wither_rose");
		p(900e3, "conduit"); p(700e3, "heart_of_the_sea"); p(25e3, "nautilus_shell"); p(60e3, "echo_shard"); p(580, "armor_stand"); p(20, "poppy"); p(80, "glowstone_dust");
	}

	/** Prix d'un exemplaire. Un objet absent de la table reçoit une valeur plausible, toujours la même. */
	public static double unite(ItemStack s) {
		if (s.isEmpty()) return 0;
		Item i = s.getItem();
		String id = BuiltInRegistries.ITEM.getKey(i).getPath();
		Double v = COURS.get(id);
		if (v == null) v = devine(id, i);
		if (s.isEnchanted() && s.isDamageableItem()) v *= 1.4;
		return v;
	}

	private static double devine(String id, Item i) {
		double variation = .7 + Math.floorMod(id.hashCode(), 61) / 100.0;
		if (id.endsWith("_shulker_box")) return 5.2e6;
		if (id.endsWith("_spawn_egg")) return Math.rint(4.8e6 * variation);
		if (id.startsWith("music_disc")) return Math.rint(2.1e6 * variation);
		if (id.endsWith("_smithing_template")) return Math.rint(3.4e6 * variation);
		if (id.endsWith("_banner_pattern")) return Math.rint(38e3 * variation);
		if (id.startsWith("diamond_")) return Math.rint(180e3 * variation);
		if (id.startsWith("golden_") || id.startsWith("iron_")) return Math.rint(5.5e3 * variation);
		if (id.endsWith("_wool") || id.endsWith("_concrete") || id.endsWith("_terracotta") || id.endsWith("_stained_glass")) return Math.rint(90 * variation);
		return Math.rint((i instanceof BlockItem ? 120 : i.getDefaultMaxStackSize() == 1 ? 2400 : 210) * variation);
	}

	/** Prix de toute la pile, contenu d'une shulker compris. */
	public static double de(ItemStack s) {
		double v = unite(s) * s.getCount();
		ItemContainerContents c = s.get(DataComponents.CONTAINER);
		if (c != null) for (ItemStack x : c.nonEmptyItems()) v += unite(x) * x.getCount();
		return v;
	}
}

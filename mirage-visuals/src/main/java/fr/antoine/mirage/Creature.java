package fr.antoine.mirage;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** Créatures des faux spawners, avec ce qu'elles produisent et son prix de vente à l'unité. */
public enum Creature {
	SQUELETTE("squelette", "Squelette", "SQUELETTE", "SKELETON", EntityType.SKELETON, Items.SKELETON_SKULL, Items.BONE, 90, Items.ARROW, 45),
	ZOMBIE("zombie", "Zombie", "ZOMBIE", "ZOMBIE", EntityType.ZOMBIE, Items.ZOMBIE_HEAD, Items.ROTTEN_FLESH, 40, Items.IRON_INGOT, 220),
	CREEPER("creeper", "Creeper", "CREEPER", "CREEPER", EntityType.CREEPER, Items.CREEPER_HEAD, Items.GUNPOWDER, 160, Items.TNT, 900),
	ARAIGNEE("araignee", "Araignée", "ARAIGNÉE", "SPIDER", EntityType.SPIDER, Items.COBWEB, Items.STRING, 55, Items.SPIDER_EYE, 70),
	BLAZE("blaze", "Blaze", "BLAZE", "BLAZE", EntityType.BLAZE, Items.BLAZE_POWDER, Items.BLAZE_ROD, 260, Items.GLOWSTONE_DUST, 80),
	GOLEM("golem", "Golem de fer", "GOLEM DE FER", "IRON GOLEM", EntityType.IRON_GOLEM, Items.IRON_BLOCK, Items.IRON_INGOT, 220, Items.POPPY, 20),
	ENDERMAN("enderman", "Enderman", "ENDERMAN", "ENDERMAN", EntityType.ENDERMAN, Items.ENDER_EYE, Items.ENDER_PEARL, 300, Items.OBSIDIAN, 150);

	public final String id, nom;
	private final String fr, en;
	public final EntityType<?> entite;
	public final Item icone, a, b;
	public final double prixA, prixB;

	Creature(String id, String nom, String fr, String en, EntityType<?> entite, Item icone, Item a, double prixA, Item b, double prixB) {
		this.id = id; this.nom = nom; this.fr = fr; this.en = en; this.entite = entite; this.icone = icone; this.a = a; this.prixA = prixA; this.b = b; this.prixB = prixB;
	}

	public String titre(int n) { return n + Texte.t(" SPAWNERS " + fr, " " + en + " SPAWNERS"); }

	public static Creature actuelle() {
		for (Creature c : values()) if (c.id.equals(Cfg.c.typeSkelly)) return c;
		return SQUELETTE;
	}
}

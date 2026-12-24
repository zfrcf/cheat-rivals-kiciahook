package fr.antoine.mirage;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Remplace, à l'affichage uniquement, un objet par un autre. L'inventaire réel n'est jamais modifié. */
public final class Apparences {
	private static final class Modele {
		final ItemStack pile;
		final double prix;
		final boolean skelly;
		private final ItemStack[] parNombre = new ItemStack[100];
		Modele(ItemStack pile, double prix, boolean skelly) { this.pile = pile; this.prix = prix; this.skelly = skelly; }
		/** Une seule copie par quantité, au lieu d'une par objet et par image. */
		ItemStack en(int n) {
			if (n >= parNombre.length) return pile.copyWithCount(n);
			ItemStack p = parNombre[n];
			return p != null ? p : (parNombre[n] = pile.copyWithCount(n));
		}
	}
	private static Map<Item, Modele> modeles;
	/** Vrai pendant qu'on dessine volontairement l'objet d'origine (icônes du menu). */
	public static boolean brut;

	private Apparences() {}

	public static void vider() { modeles = null; }

	public static Item objet(String id) {
		if (id == null) return Items.AIR;
		Identifier i = Identifier.tryParse(id.trim().toLowerCase(java.util.Locale.ROOT));
		return i == null ? Items.AIR : BuiltInRegistries.ITEM.getOptional(i).orElse(Items.AIR);
	}

	/** Nom affiché d'un objet dans la langue du jeu. */
	public static String nom(String id) {
		Item i = objet(id);
		return i == null ? id.replace("minecraft:", "") : Component.translatable(i.getDescriptionId()).getString();
	}

	public static String nomSkelly() {
		return !Cfg.c.nomSkelly.isBlank() ? Cfg.c.nomSkelly : Texte.t("Spawner squelette", "Skeleton Spawner");
	}

	private static Modele modele(Item item) {
		Map<Item, Modele> m = modeles;
		if (m == null) {
			m = new HashMap<>();
			if (Cfg.c.butin) for (Cfg.Echange e : Cfg.c.echanges) {
				Item de = objet(e.de), vers = objet(e.vers);
				if (de == Items.AIR || vers == Items.AIR) continue;
				ItemStack p = new ItemStack(vers);
				if (vers == Items.ELYTRA) enchanter(p);
				m.put(de, new Modele(p, e.prix, false));
			}
			// Le module de vol donne au plastron en cuivre l'apparence des élytres.
			if (Cfg.c.elytre && !(m.get(Items.COPPER_CHESTPLATE) instanceof Modele x && x.pile.is(Items.ELYTRA))) {
				ItemStack p = new ItemStack(Items.ELYTRA);
				enchanter(p);
				m.put(Items.COPPER_CHESTPLATE, new Modele(p, 0, false));
			}
			if (Cfg.c.skelly) {
				Item de = objet(Cfg.c.objetSkelly);
				if (de != Items.AIR) {
					ItemStack p = new ItemStack(Items.SPAWNER);
					p.set(DataComponents.ITEM_NAME, Component.literal(nomSkelly()));
					p.set(DataComponents.RARITY, Rarity.EPIC);
					m.put(de, new Modele(p, Cfg.c.prixSkelly, true));
				}
			}
			modeles = m;
		}
		return m.get(item);
	}

	private static void enchanter(ItemStack p) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		mc.level.registryAccess().lookup(Registries.ENCHANTMENT).ifPresent(l -> {
			l.get(Enchantments.UNBREAKING).ifPresent(h -> p.enchant(h, 3));
			l.get(Enchantments.MENDING).ifPresent(h -> p.enchant(h, 1));
		});
	}

	/** Ce que l'on montre à la place de {@code reel}. Sans effet hors du thread de rendu (serveur intégré). */
	public static ItemStack montrer(ItemStack reel) {
		if (brut || reel == null || !Cfg.c.butin && !Cfg.c.skelly && !Cfg.c.elytre || reel.isEmpty() || !Minecraft.getInstance().isSameThread()) return reel;
		Modele m = modele(reel.getItem());
		return m == null ? reel : m.en(reel.getCount());
	}

	public static boolean estSkelly(ItemStack reel) {
		Modele m = reel.isEmpty() ? null : modele(reel.getItem());
		return m != null && m.skelly;
	}

	/** Prix unitaire affiché, 0 si l'objet n'est pas remplacé. */
	public static double prix(ItemStack reel) {
		Modele m = reel.isEmpty() ? null : modele(reel.getItem());
		return m == null ? 0 : m.prix;
	}

	public static List<Component> infobulle(ItemStack reel, List<Component> lignes) {
		List<Component> l = new ArrayList<>(lignes);
		Modele m = brut || reel.isEmpty() ? null : modele(reel.getItem());
		if (m != null && m.prix > 0) {
			Component prix = Component.literal("- ").withStyle(ChatFormatting.GRAY).append(Texte.argent(m.prix * reel.getCount()));
			if (m.skelly) {
				l.add(Math.min(1, l.size()), prix);
				l.add(Math.min(1, l.size()), Component.literal(Texte.t("Squelette", "Skeleton")).withStyle(ChatFormatting.YELLOW));
			} else l.add(prix);
		}
		if (Cfg.c.commandes && !Cfg.c.pseudoCommandes.isBlank()) l.replaceAll(c -> Texte.remplacer(c, Texte.pseudoReel(), Cfg.c.pseudoCommandes));
		return l;
	}

	private static final Pattern ACHAT = Pattern.compile("(?i)\\b(bought|sold|acheté|vendu)\\b.*?(\\d+)?.*?\\$\\s?[\\d.,]+[KMBT]?");
	private static final Pattern MONTANT = Pattern.compile("\\$\\s?[\\d.,]+\\s?[KMBTkmbt]?");
	private static final Pattern NOMBRE = Pattern.compile("(?:bought|sold|acheté|vendu)\\s+(\\d+)", Pattern.CASE_INSENSITIVE);

	/** « You bought 1 Copper Chestplate for $25.5K » devient « You bought 1 Elytra for $685M ». */
	public static Component message(Component c) {
		if (!Cfg.c.butin && !Cfg.c.skelly) return c;
		String s = c.getString();
		if (s.indexOf('$') < 0 || !ACHAT.matcher(s).find()) return c;
		modele(Items.AIR);
		for (Map.Entry<Item, Modele> e : modeles.entrySet()) {
			for (String nom : noms(e.getKey())) {
				int i = s.toLowerCase(java.util.Locale.ROOT).indexOf(nom.toLowerCase(java.util.Locale.ROOT));
				if (i < 0) continue;
				Matcher n = NOMBRE.matcher(s), p = MONTANT.matcher(s);
				double q = n.find() ? Double.parseDouble(n.group(1)) : 1;
				int fin = i + nom.length();
				if (fin < s.length() && s.charAt(fin) == 's') fin++;
				MutableComponent r = Component.literal(s.substring(0, i)).append(nomColore(e.getValue().pile));
				if (p.find(fin)) r.append(s.substring(fin, p.start())).append(Texte.argent(e.getValue().prix * q)).append(s.substring(p.end()));
				else r.append(s.substring(fin));
				return r;
			}
		}
		return c;
	}

	private static List<String> noms(Item i) {
		String chemin = BuiltInRegistries.ITEM.getKey(i).getPath().replace('_', ' ');
		return List.of(new ItemStack(i).getHoverName().getString(), chemin);
	}

	public static Component nomColore(ItemStack p) {
		return Component.empty().append(p.getHoverName()).withStyle(Style.EMPTY.withColor(p.getRarity().color()));
	}

	/** Recherche d'objets pour l'autocomplétion du menu (identifiant ou nom affiché). */
	public static List<Item> chercher(String q, int max) {
		String r = q.trim().toLowerCase(java.util.Locale.ROOT).replace("minecraft:", "");
		List<Item> l = new ArrayList<>();
		if (r.isEmpty()) return l;
		for (int passe = 0; passe < 2 && l.size() < max; passe++) for (Item i : BuiltInRegistries.ITEM) {
			if (i == Items.AIR || l.contains(i)) continue;
			String id = BuiltInRegistries.ITEM.getKey(i).getPath(), nom = i.getName(new ItemStack(i)).getString().toLowerCase(java.util.Locale.ROOT);
			boolean ok = passe == 0 ? id.startsWith(r) || nom.startsWith(r) : id.contains(r.replace(' ', '_')) || nom.contains(r);
			if (ok) l.add(i);
			if (l.size() >= max) break;
		}
		return l;
	}

	public static Optional<String> idDe(ItemStack p) {
		return p.isEmpty() ? Optional.empty() : Optional.of(BuiltInRegistries.ITEM.getKey(p.getItem()).toString());
	}
}

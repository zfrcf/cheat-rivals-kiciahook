package fr.antoine.mirage;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

/** Cases d'inventaire dont l'affichage est surchargé. Disparaît dès que la vraie case change. */
public final class Fantomes {
	private record Case(ItemStack reel, ItemStack montre) {}
	private static final Map<Integer, Case> cases = new HashMap<>();

	private Fantomes() {}

	public static void vider() { cases.clear(); }
	public static boolean a(int i) { return cases.containsKey(i); }
	public static void retirer(int i) { cases.remove(i); }
	/** Cette pile est-elle celle qu'une case surchargée montre ? */
	public static boolean montre(ItemStack p) { for (Case c : cases.values()) if (c.montre == p) return true; return false; }

	public static ItemStack voir(int i, ItemStack reel) {
		Case c = cases.get(i);
		return c == null ? reel : c.montre;
	}

	public static void mettre(Inventory inv, int i, ItemStack montre) { cases.put(i, new Case(inv.getItem(i).copy(), montre)); }

	/** Objet visible d'une case d'équipement : 36 à 39 = bottes à casque, 40 = main secondaire. */
	public static ItemStack equipement(net.minecraft.world.entity.EquipmentSlot s, ItemStack reel) { return voir(Decor.caseArmure(s), reel); }

	/** Points de la barre d'armure : ceux des pièces visibles. */
	public static int armure(net.minecraft.world.entity.player.Player p, int reel) {
		boolean faux = false;
		double v = 0;
		for (var s : new net.minecraft.world.entity.EquipmentSlot[]{net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET}) {
			int i = Decor.caseArmure(s);
			faux |= a(i);
			v += voir(i, p.getInventory().getItem(i)).getOrDefault(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS, net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY)
				.compute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR, 0, s);
		}
		return faux ? (int) Math.round(v) : reel;
	}

	/** Retire visuellement n objets de la case. */
	public static void enlever(Inventory inv, int i, int n) {
		ItemStack v = voir(i, inv.getItem(i));
		mettre(inv, i, v.getCount() <= n ? ItemStack.EMPTY : v.copyWithCount(v.getCount() - n));
	}

	private static boolean intouchable(int... cases) {
		if (Corps.decale() || Vol.retenir()) return true;
		for (int i : cases) if (a(i)) return true;
		return false;
	}

	/** Touche Q : jeter un faux objet ne jette jamais le vrai qu'il cache. Renvoie true si rien ne doit partir au serveur. */
	public static boolean jeter(LocalPlayer j, boolean tout) {
		int i = j.getInventory().getSelectedSlot();
		if (!intouchable(i)) return false;
		if (a(i)) enlever(j.getInventory(), i, tout ? Integer.MAX_VALUE : 1);
		return true;
	}

	/** Touche F : on échange ce qui se voit, pas les vrais objets. */
	public static boolean changerDeMain(LocalPlayer j) {
		Inventory inv = j.getInventory();
		int i = inv.getSelectedSlot();
		if (!intouchable(i, 40)) return false;
		if (a(i) || a(40)) { ItemStack p = voir(i, inv.getItem(i)), q = voir(40, inv.getItem(40)); mettre(inv, i, q.copy()); mettre(inv, 40, p.copy()); }
		return true;
	}

	/** Range visuellement une pile dans l'inventaire ; renvoie ce qui n'a pas tenu. */
	public static int ranger(Inventory inv, ItemStack p) {
		int reste = p.getCount();
		for (int passe = 0; passe < 2 && reste > 0; passe++) for (int i = 0; i < 36 && reste > 0; i++) {
			ItemStack v = voir(i, inv.getItem(i));
			if (passe == 0 && (!a(i) || v.isEmpty() || !ItemStack.isSameItemSameComponents(v, p) || v.getCount() >= v.getMaxStackSize())) continue;
			if (passe == 1 && !v.isEmpty()) continue;
			int deja = v.isEmpty() ? 0 : v.getCount(), n = Math.min(reste, p.getMaxStackSize() - deja);
			mettre(inv, i, p.copyWithCount(deja + n));
			reste -= n;
		}
		return reste;
	}

	static void tick(LocalPlayer j) {
		if (!cases.isEmpty()) cases.entrySet().removeIf(e -> !ItemStack.matches(e.getValue().reel, j.getInventory().getItem(e.getKey())));
	}
}

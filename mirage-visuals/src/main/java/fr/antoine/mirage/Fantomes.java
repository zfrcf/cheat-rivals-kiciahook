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

	public static ItemStack voir(int i, ItemStack reel) {
		Case c = cases.get(i);
		return c == null ? reel : c.montre;
	}

	public static void mettre(Inventory inv, int i, ItemStack montre) { cases.put(i, new Case(inv.getItem(i).copy(), montre)); }

	/** Retire visuellement n objets de la case. */
	public static void enlever(Inventory inv, int i, int n) {
		ItemStack v = voir(i, inv.getItem(i));
		mettre(inv, i, v.getCount() <= n ? ItemStack.EMPTY : v.copyWithCount(v.getCount() - n));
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

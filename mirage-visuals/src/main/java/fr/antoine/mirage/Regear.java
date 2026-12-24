package fr.antoine.mirage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;

/**
 * Auto regear : les distributeurs de la station équipent l'armure, puis la barre d'objets et l'inventaire se remplissent,
 * comme avec une vraie machine. Tout est visuel : ni l'inventaire réel ni le serveur ne changent.
 */
public final class Regear {
	private static final int RAYON = 7;
	private record Etape(int quand, Runnable action) {}
	private static final Deque<Etape> etapes = new ArrayDeque<>();
	private static int horloge;

	private Regear() {}

	static void oublier() { etapes.clear(); }
	public static boolean enCours() { return !etapes.isEmpty(); }

	/** Distributeurs et droppers de la fausse base autour de ce bloc, les plus proches d'abord. */
	static List<BlockPos> sorties(ClientLevel l, BlockPos c) {
		List<BlockPos> r = new ArrayList<>();
		for (BlockPos p : BlockPos.betweenClosed(c.offset(-RAYON, -4, -RAYON), c.offset(RAYON, 6, RAYON))) if (l.getBlockState(p).getBlock() instanceof DispenserBlock && Blocs.estSchema(p)) r.add(p.immutable());
		r.sort(Comparator.comparingDouble(p -> p.distSqr(c)));
		return r;
	}

	/** Une station de regear a au moins quatre distributeurs, un par pièce d'armure. */
	public static boolean station(ClientLevel l, BlockPos c) { return sorties(l, c).size() >= 4; }

	/** Bouton, bloc musical ou levier actionné. Renvoie true si une station de regear est partie. */
	static boolean declencher(ClientLevel l, LocalPlayer j, BlockPos p) {
		if (!Cfg.c.regear || enCours()) return Cfg.c.regear && station(l, p);
		List<BlockPos> s = sorties(l, p);
		if (s.size() < 4) return false;
		servir(l, j, s);
		return true;
	}

	/** Kit complet sans station, depuis le menu ou la commande : les objets jaillissent autour du joueur. */
	public static void surPlace() {
		Minecraft mc = Minecraft.getInstance();
		if (!enCours()) servir(mc.level, mc.player, List.of());
	}

	private static void a(int quand, Runnable r) { etapes.add(new Etape(horloge + quand, r)); }

	private static void servir(ClientLevel l, LocalPlayer j, List<BlockPos> sorties) {
		Kits.Kit k = Kits.kit(Cfg.c.kit);
		EquipmentSlot[] tenue = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
		for (int i = 0; i < 4; i++) {
			ItemStack piece = k.armure()[i];
			int c = Decor.caseArmure(tenue[i]), n = i;
			a(3 + i * 3, () -> {
				tirer(l, sorties, n);
				stock(l, sorties, piece);
				Fantomes.mettre(j.getInventory(), c, piece);
				l.playLocalSound(j.getX(), j.getY(), j.getZ(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 1, 1, false);
			});
		}
		a(15, () -> { stock(l, sorties, k.secondaire()); jaillir(l, j, sorties, 4, k.secondaire(), () -> Fantomes.mettre(j.getInventory(), 40, k.secondaire())); });
		int t = 17;
		for (int i = 0; i < 36; i++) {
			ItemStack p = k.cases()[i];
			if (p == null) continue;
			int c = i, n = 5 + i;
			// Déjà en place et complet : la machine ne rend que ce qui manque.
			ItemStack la = Fantomes.voir(i, j.getInventory().getItem(i));
			if (Fantomes.a(i) && ItemStack.isSameItem(la, p) && la.getCount() >= p.getCount()) continue;
			a(t, () -> { stock(l, sorties, p); jaillir(l, j, sorties, n, p, () -> Fantomes.mettre(j.getInventory(), c, p)); });
			// La barre d'objets d'abord, posément, puis le reste en rafale.
			t += i < 9 ? 2 : i % 2;
		}
		a(t + 8, () -> {});
	}

	/** Bruit et fumée d'un distributeur. */
	private static void tirer(ClientLevel l, List<BlockPos> s, int n) {
		if (s.isEmpty()) return;
		BlockPos p = s.get(n % s.size());
		l.levelEvent(null, 1000, p, 0);
		BlockState b = l.getBlockState(p);
		if (b.getBlock() instanceof DispenserBlock) l.levelEvent(null, 2000, p, b.getValue(DispenserBlock.FACING).get3DDataValue());
	}

	private static void jaillir(ClientLevel l, LocalPlayer j, List<BlockPos> s, int n, ItemStack p, Runnable fin) {
		Vec3 d, e;
		if (s.isEmpty()) {
			double a = n * 2.4;
			d = j.position().add(Math.cos(a) * 1.8, 1.2, Math.sin(a) * 1.8);
			e = new Vec3(0, .12, 0);
		} else {
			BlockPos b = s.get(n % s.size());
			BlockState etat = l.getBlockState(b);
			Direction f = etat.getBlock() instanceof DispenserBlock ? etat.getValue(DispenserBlock.FACING) : Direction.UP;
			d = Vec3.atCenterOf(b).add(f.getStepX() * .7, f.getStepY() * .7 - .15, f.getStepZ() * .7);
			e = new Vec3(f.getStepX() * .2, .15 + f.getStepY() * .1, f.getStepZ() * .2);
			tirer(l, s, n);
		}
		Decor.lancer(l, d, e, p, 5, fin);
	}

	/** Retire l'objet servi des coffres de la station déjà ouverts : le stock baisse vraiment. */
	private static void stock(ClientLevel l, List<BlockPos> s, ItemStack p) { if (!s.isEmpty()) Coffres.prelever(s.getFirst(), RAYON + 3, p); }

	static void tick() {
		horloge++;
		if (Minecraft.getInstance().player == null) { etapes.clear(); return; }
		while (!etapes.isEmpty() && etapes.peek().quand <= horloge) etapes.poll().action.run();
	}

	/** Rend l'inventaire réel, sans rien d'autre toucher. */
	public static void rendre() { etapes.clear(); Fantomes.vider(); }
}

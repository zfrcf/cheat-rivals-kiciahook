package fr.antoine.mirage;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Lit une construction avant qu'elle soit posée : où s'y tenir debout, et vers quoi regarder. */
final class Visite {
	/** {@code pos} : les pieds du joueur ; {@code cap} : son regard, en degrés ; {@code salle} : il y a la place de se promener. */
	record Arrivee(Vec3 pos, float cap, boolean salle) {}

	private static final BlockState AIR = Blocks.AIR.defaultBlockState();
	private final Long2ObjectOpenHashMap<BlockState> m;
	private int x0 = Integer.MAX_VALUE, y0 = x0, z0 = x0, x1 = Integer.MIN_VALUE, y1 = x1, z1 = x1;
	/** Null si aucune salle ne convient. */
	final Arrivee arrivee;

	Visite(Schemas.Plan b, Rotation tour) {
		m = new Long2ObjectOpenHashMap<>(b.blocs().size());
		for (Schemas.Bloc c : b.blocs()) {
			BlockPos p = c.pos();
			m.put(p.asLong(), c.etat());
			x0 = Math.min(x0, p.getX()); y0 = Math.min(y0, p.getY()); z0 = Math.min(z0, p.getZ());
			x1 = Math.max(x1, p.getX()); y1 = Math.max(y1, p.getY()); z1 = Math.max(z1, p.getZ());
		}
		Schemas.Entite prevue = b.entites().stream().filter(e -> e.nbt().getStringOr("id", "").equals(Schemas.ARRIVEE)).findFirst().orElse(null);
		arrivee = prevue != null ? new Arrivee(prevue.pos(), Mth.wrapDegrees(prevue.nbt().getListOrEmpty("Rotation").getFloatOr(0, 0) + 90 * tour.ordinal()), true) : chercher();
	}

	private BlockState etat(int x, int y, int z) { return m.getOrDefault(BlockPos.asLong(x, y, z), AIR); }

	private boolean vide(int x, int y, int z) {
		for (int h = 0; h < 2; h++) {
			BlockState s = etat(x, y + h, z);
			if (!s.getFluidState().isEmpty() || !s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty()) return false;
		}
		return true;
	}

	/** On peut se tenir debout ici. */
	private boolean libre(int x, int y, int z) { return etat(x, y - 1, z).isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP) && vide(x, y, z); }

	private boolean dedans(int x, int z) { return x >= x0 && x <= x1 && z >= z0 && z <= z1; }

	private int course(int x, int y, int z, Direction d, int max) {
		int n = 0;
		while (n < max && dedans(x + d.getStepX() * (n + 1), z + d.getStepZ() * (n + 1)) && vide(x + d.getStepX() * (n + 1), y, z + d.getStepZ() * (n + 1))) n++;
		return n;
	}

	/** Le meilleur point d'arrivée couvert : du dégagement devant soi, de la place sur les côtés, et les coffres en vue. */
	private Arrivee chercher() {
		List<BlockPos> coffres = new ArrayList<>();
		m.long2ObjectEntrySet().forEach(e -> { if (Coffres.rangement(e.getValue()) && !(e.getValue().getBlock() instanceof HopperBlock)) coffres.add(BlockPos.of(e.getLongKey())); });
		double mieux = 0;
		boolean salle = false;
		BlockPos ou = null;
		Direction vers = Direction.SOUTH;
		for (int y = y0 + 1; y < y1 - 1; y++) for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
			if (!libre(x, y, z)) continue;
			boolean toit = false;
			for (int h = y + 2; h <= y1 && !toit; h++) toit = !etat(x, h, z).isAir();
			if (!toit) continue;
			for (Direction d : Direction.Plane.HORIZONTAL) {
				int avant = course(x, y, z, d, 40);
				if (avant < 3) continue;
				int cotes = Math.min(course(x, y, z, d.getClockWise(), 5), course(x, y, z, d.getCounterClockWise(), 5)), vus = 0;
				for (BlockPos q : coffres) {
					int dx = q.getX() - x, dz = q.getZ() - z, loin = dx * d.getStepX() + dz * d.getStepZ(), cote = Math.abs(dx * d.getStepZ() - dz * d.getStepX()), haut = q.getY() - y;
					if (loin > 0 && loin <= Math.min(18, avant + 1) && cote <= 7 && haut >= -1 && haut <= 6) vus++;
				}
				double note = Math.min(avant, 26) + cotes * 2 + Math.min(vus, 50) * .8 - course(x, y, z, d.getOpposite(), 12) * .9;
				if (note > mieux) { mieux = note; ou = new BlockPos(x, y, z); vers = d; salle = note >= 25 || avant >= 7 && cotes >= 2; }
			}
		}
		return ou == null ? null : new Arrivee(Vec3.atBottomCenterOf(ou), vers.toYRot(), salle);
	}

	/**
	 * Case où le joueur se tient quand la base pousse autour de lui : on avance dans la salle tant que c'est dégagé,
	 * pour que la caméra de la vue F5 ne bute pas contre l'entrée. Autour de lui, rien ne doit le coincer.
	 */
	BlockPos place(int recul) {
		BlockPos p = BlockPos.containing(arrivee.pos), bon = p;
		Direction d = Direction.fromYRot(arrivee.cap);
		boolean large = false;
		for (int i = 0; i <= recul + 3; i++) {
			BlockPos q = p.relative(d, i);
			if (!libre(q.getX(), q.getY(), q.getZ())) break;
			boolean aise = true;
			for (int a = -1; a <= 1; a++) for (int c = -1; c <= 1; c++) aise &= vide(q.getX() + a, q.getY(), q.getZ() + c);
			if (aise) { bon = q; large = true; } else if (!large) bon = q;
			if (i >= recul && large) break;
		}
		return bon;
	}
}

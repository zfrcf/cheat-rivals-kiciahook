package fr.antoine.mirage;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/** Blocs affichés uniquement chez soi : bases en schematic et faux spawners. Le serveur ne les connaît pas. */
public final class Blocs {
	private static final int DRAPEAUX = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
	private static final int PAR_TICK = 6000;

	/** Pile de spawners squelette posée. */
	public static final class Pile {
		public int nombre;
		public double os, fleches;
		public long dernier = System.currentTimeMillis();
		Pile(int n) { nombre = n; }

		/** Production depuis le dernier passage, plafonnée à la capacité affichée. */
		public void produire() {
			long t = System.currentTimeMillis();
			double q = nombre * Cfg.c.debitSkelly * (t - dernier) / 1000.0, max = CAPACITE / 2.0;
			os = Math.min(max, os + q);
			fleches = Math.min(max, fleches + q);
			dernier = t;
		}
	}
	public static final int CAPACITE = 45 * 64;

	private static final class Faux {
		final BlockState montre;
		BlockState reel;
		final Pile pile;
		Faux(BlockState montre, BlockState reel, Pile pile) { this.montre = montre; this.reel = reel; this.pile = pile; }
	}

	private static final Long2ObjectOpenHashMap<Faux> faux = new Long2ObjectOpenHashMap<>();
	private static final Long2ObjectOpenHashMap<LongOpenHashSet> parChunk = new Long2ObjectOpenHashMap<>();
	private static final Deque<Schemas.Bloc> file = new ArrayDeque<>();
	public static volatile boolean actif;

	private Blocs() {}

	public static void oublier() { Coffres.oublier(); Schemas.oublier(); aDegager = false; zone = null; faux.clear(); parChunk.clear(); file.clear(); actif = false; }
	public static int nombreSchema() { return (int) faux.values().stream().filter(f -> f.pile == null).count() + file.size(); }

	private static void ecrire(ClientLevel l, BlockPos p, BlockState s) {
		l.setBlock(p, s, DRAPEAUX);
		if (s.is(Blocks.SPAWNER) && l.getBlockEntity(p) instanceof SpawnerBlockEntity b) b.setEntityId(EntityType.SKELETON, l.getRandom());
	}

	private static void ajouter(ClientLevel l, BlockPos p, BlockState montre, Pile pile) {
		long k = p.asLong();
		Faux deja = faux.get(k);
		BlockState reel = deja != null ? deja.reel : l.getBlockState(p);
		faux.put(k, new Faux(montre, reel, pile));
		parChunk.computeIfAbsent(ChunkPos.asLong(p), x -> new LongOpenHashSet()).add(k);
		actif = true;
		if (l.isLoaded(p)) ecrire(l, p, montre);
	}

	/** Rend tous les blocs à la réalité, faux spawners compris. */
	public static void toutEnlever(ClientLevel l) {
		file.clear();
		if (l != null) for (long k : faux.keySet().toLongArray()) retirer(l, BlockPos.of(k));
		oublier();
	}

	public static void retirer(ClientLevel l, BlockPos p) {
		Faux f = faux.remove(p.asLong());
		if (f == null) return;
		LongOpenHashSet s = parChunk.get(ChunkPos.asLong(p));
		if (s != null) s.remove(p.asLong());
		if (faux.isEmpty()) actif = false;
		if (l.isLoaded(p)) ecrire(l, p, f.reel);
	}

	// ───────── Faux spawners ─────────

	public static Pile pile(BlockPos p) {
		if (!actif) return null;
		Faux f = faux.get(p.asLong());
		return f == null ? null : f.pile;
	}

	/** Un faux spawner se casse à la vitesse du vrai bloc qu'il cache. */
	public static BlockState reelSousPile(BlockGetter g, BlockPos p) {
		if (!(g instanceof ClientLevel)) return null;
		Faux f = faux.get(p.asLong());
		return f == null || f.pile == null ? null : f.reel;
	}

	public static void poserSpawner(ClientLevel l, BlockPos p, int n) { ajouter(l, p.immutable(), Blocks.SPAWNER.defaultBlockState(), new Pile(n)); }

	// ───────── Schematic ─────────

	public static boolean estSchema(BlockPos p) {
		if (!actif) return false;
		Faux f = faux.get(p.asLong());
		return f != null && f.pile == null;
	}

	private static boolean aDegager;

	private static AABB zone;

	public static void placer(List<Schemas.Bloc> blocs, boolean degager) {
		file.addAll(blocs);
		aDegager = degager;
		int x0 = Integer.MAX_VALUE, y0 = x0, z0 = x0, x1 = Integer.MIN_VALUE, y1 = x1, z1 = x1;
		for (Schemas.Bloc b : blocs) {
			BlockPos p = b.pos();
			x0 = Math.min(x0, p.getX()); y0 = Math.min(y0, p.getY()); z0 = Math.min(z0, p.getZ());
			x1 = Math.max(x1, p.getX()); y1 = Math.max(y1, p.getY()); z1 = Math.max(z1, p.getZ());
		}
		zone = blocs.isEmpty() ? null : new AABB(x0, y0 - 1, z0, x1 + 1, y1 + 9, z1 + 1);
	}

	/** Le joueur est-il dans l'emprise de la fausse base ? */
	public static boolean dansLaBase(Vec3 p, double marge) { return zone != null && zone.inflate(marge).contains(p); }

	public static void enleverSchema(ClientLevel l) {
		Coffres.oublier();
		Schemas.oublier();
		retirerSchema(l);
	}

	static void retirerSchema(ClientLevel l) {
		zone = null;
		file.clear();
		List<BlockPos> a = faux.long2ObjectEntrySet().stream().filter(e -> e.getValue().pile == null).map(e -> BlockPos.of(e.getLongKey())).toList();
		a.forEach(p -> retirer(l, p));
	}

	static void tick(ClientLevel l) {
		for (int i = 0; i < PAR_TICK && !file.isEmpty(); i++) {
			Schemas.Bloc b = file.poll();
			if (l.isInsideBuildHeight(b.pos().getY()) && pile(b.pos()) == null) ajouter(l, b.pos(), b.etat(), null);
		}
		if (file.isEmpty() && aDegager) { aDegager = false; degager(net.minecraft.client.Minecraft.getInstance().player); }
	}

	/** La base est apparue sur le joueur : on le remonte au premier endroit libre. */
	private static void degager(LocalPlayer j) {
		if (!Cfg.c.collisions) return;
		for (double dy = 0; dy <= 40; dy += .5) if (j.level().noCollision(j, j.getBoundingBox().move(0, dy, 0).deflate(.01))) {
			if (dy > 0) { Vec3 p = j.position().add(0, dy, 0); Corps.soulever(j); j.setPos(p); j.setDeltaMovement(Vec3.ZERO); }
			return;
		}
	}

	// ───────── Synchronisation avec le vrai monde ─────────

	/** Le serveur annonce l'état réel d'un bloc. Renvoie true si notre faux bloc doit rester affiché. */
	public static boolean etatReel(BlockPos p, BlockState s) {
		if (!actif) return false;
		Faux f = faux.get(p.asLong());
		if (f == null) return false;
		if (f.pile != null && !s.is(f.reel.getBlock())) {
			faux.remove(p.asLong());
			LongOpenHashSet k = parChunk.get(ChunkPos.asLong(p));
			if (k != null) k.remove(p.asLong());
			if (faux.isEmpty()) actif = false;
			return false;
		}
		f.reel = s;
		return true;
	}

	static void chunkCharge(ClientLevel l, LevelChunk c) {
		LongOpenHashSet s = actif ? parChunk.get(c.getPos().toLong()) : null;
		if (s == null) return;
		for (long k : s.toLongArray()) {
			BlockPos p = BlockPos.of(k);
			Faux f = faux.get(k);
			if (f != null && etatReel(p, l.getBlockState(p))) ecrire(l, p, f.montre);
		}
	}

	/** Vrai bloc du monde, sous la fausse base. */
	public static BlockState reel(ClientLevel l, BlockPos p) {
		Faux f = actif ? faux.get(p.asLong()) : null;
		return f == null ? l.getBlockState(p) : f.reel;
	}

	/** Change l'apparence d'un bloc de la fausse base (porte, baril). */
	static void changer(ClientLevel l, BlockPos p, BlockState s) {
		Faux f = faux.get(p.asLong());
		if (f == null || f.pile != null) return;
		faux.put(p.asLong(), new Faux(s, f.reel, null));
		ecrire(l, p, s);
	}

	/** Bloc à utiliser pour les collisions, ou null si l'état affiché convient. */
	public static BlockState pourCollision(BlockState etat, BlockGetter g, BlockPos p) {
		if (Cfg.c.collisions && !Corps.traverse() || !(g instanceof ClientLevel) && !(g instanceof LevelChunk c && c.getLevel().isClientSide())) return null;
		Faux f = faux.get(p.asLong());
		return f == null || f.pile != null || f.montre != etat || f.reel == etat ? null : f.reel;
	}

	static boolean enFile() { return !file.isEmpty(); }
}

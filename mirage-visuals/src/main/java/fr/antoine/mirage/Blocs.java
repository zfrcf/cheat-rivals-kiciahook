package fr.antoine.mirage;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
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

	/** Pile de faux spawners posée. os et fleches comptent les deux produits de la créature. */
	public static final class Pile {
		public int nombre;
		public double os, fleches;
		public long dernier = System.currentTimeMillis();
		public final Creature creature = Creature.actuelle();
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

	public static void oublier() { Coffres.oublier(); Schemas.oublier(); aDegager = false; zone = null; coque.clear(); base.clear(); enferme = dedans = false; pilesBase.clear(); Fondu.oublier(); faux.clear(); parChunk.clear(); file.clear(); actif = false; }
	public static int nombreSchema() { return (int) faux.long2ObjectEntrySet().stream().filter(e -> e.getValue().pile == null && !e.getValue().montre.isAir() && !coque.contains(e.getLongKey())).count() + file.size(); }

	private static void ecrire(ClientLevel l, BlockPos p, BlockState s) {
		l.setBlock(p, s, DRAPEAUX);
		if (s.is(Blocks.SPAWNER) && l.getBlockEntity(p) instanceof SpawnerBlockEntity b) { Pile n = pileOuverte(p); b.setEntityId((n == null ? Creature.actuelle() : n.creature).entite, l.getRandom()); }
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

	/** Piles des spawners de la fausse base, créées quand on les ouvre. */
	private static final java.util.Map<Long, Pile> pilesBase = new java.util.HashMap<>();

	static Pile pileBase(ClientLevel l, BlockPos p) {
		if (!estSchema(p) || !l.getBlockState(p).is(Blocks.SPAWNER)) return null;
		return pilesBase.computeIfAbsent(p.asLong(), k -> {
			Pile n = new Pile(64 * (1 + new java.util.Random(k * 31 + 7).nextInt(16)));
			n.dernier -= 600_000; // Déjà en marche depuis dix minutes
			return n;
		});
	}

	static void nouvellePile(BlockPos p, int n) { pilesBase.put(p.asLong(), new Pile(n)); }

	/** La pile affichée à cet endroit, dans la fausse base ou ailleurs. */
	public static Pile pileOuverte(BlockPos p) { Pile n = pile(p); return n != null ? n : estSchema(p) ? pilesBase.get(p.asLong()) : null; }

	/** Un bloc de la base est posé ou cassé, à l'écran seulement. */
	static void modifier(ClientLevel l, BlockPos p, BlockState s) {
		long k = p.asLong();
		coque.remove(k);
		base.add(k);
		if (!s.is(Blocks.SPAWNER)) pilesBase.remove(k);
		ajouter(l, p.immutable(), s, null);
		// Un trou dans le sol montre de la roche, pas le vrai terrain.
		if (enferme && p.getY() == y0 && !s.isSolidRender() && !base.contains(p.below().asLong())) garnir(l, p.below(), roche(p.getX(), y0 - 1, p.getZ()));
	}

	/** Paroi de roche autour de la base : on la traverse, on ne la casse pas. */
	static boolean estParoi(BlockPos p) { return coque.contains(p.asLong()) && !Minecraft.getInstance().level.getBlockState(p).is(Blocks.LIGHT); }

	// ───────── Schematic ─────────

	public static boolean estSchema(BlockPos p) {
		if (!actif) return false;
		Faux f = faux.get(p.asLong());
		return f != null && f.pile == null;
	}

	private static boolean aDegager;

	private static AABB zone;
	/** Au-delà, le terrain n'est pas dégagé ni l'extérieur caché : la construction est trop grande. */
	private static final long VOLUME_MAX = 1_500_000;
	private static int x0, y0, z0, x1, y1, z1;
	private static boolean cachable;

	public static void placer(List<Schemas.Bloc> blocs, boolean degager) {
		file.addAll(blocs);
		aDegager = degager;
		x0 = y0 = z0 = Integer.MAX_VALUE;
		x1 = y1 = z1 = Integer.MIN_VALUE;
		base.clear();
		for (Schemas.Bloc b : blocs) {
			BlockPos p = b.pos();
			x0 = Math.min(x0, p.getX()); y0 = Math.min(y0, p.getY()); z0 = Math.min(z0, p.getZ());
			x1 = Math.max(x1, p.getX()); y1 = Math.max(y1, p.getY()); z1 = Math.max(z1, p.getZ());
			base.add(p.asLong());
		}
		y1 += 6;
		zone = blocs.isEmpty() ? null : new AABB(x0, y0 - 1, z0, x1 + 1, y1 + 2, z1 + 1);
		cachable = zone != null && (long) (x1 - x0 + 3) * (y1 - y0 + 2) * (z1 - z0 + 3) <= VOLUME_MAX;
		if (cachable) vider(Minecraft.getInstance().level, x0, z0, x1, z1);
	}

	// ───────── Cacher l'extérieur ─────────

	/** Blocs de la construction elle-même, puis ceux de la paroi rocheuse montrée quand on est dedans. */
	private static final LongOpenHashSet base = new LongOpenHashSet(), coque = new LongOpenHashSet();
	private static boolean enferme;

	private static boolean dedans;

	/** Minicarte et coordonnées sont masquées : le joueur se promène dans la base. */
	public static boolean positionCachee() { return dedans && Cfg.c.cacherPosition; }

	/** Le joueur est dans la base et ne voit plus rien du dehors. */
	public static boolean enferme() { return enferme; }

	/** Efface de l'écran le vrai terrain qui dépasserait dans la base (arbres, collines, eau). */
	private static void vider(ClientLevel l, int xa, int za, int xb, int zb) {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int x = Math.max(xa, x0); x <= Math.min(xb, x1); x++) for (int z = Math.max(za, z0); z <= Math.min(zb, z1); z++) for (int y = y0 + 1; y <= y1; y++)
			if (!l.getBlockState(p.set(x, y, z)).isAir() && !base.contains(p.asLong()) && !faux.containsKey(p.asLong())) ajouter(l, p.immutable(), Blocks.AIR.defaultBlockState(), null);
	}

	/** Vérifie que l'enveloppe est complète : renvoie le premier trou, ou null (tests). */
	public static BlockPos trou(ClientLevel l) {
		for (BlockPos p : BlockPos.betweenClosed(x0 - 1, y0, z0 - 1, x1 + 1, y1 + 1, z1 + 1))
			if ((p.getX() < x0 || p.getX() > x1 || p.getZ() < z0 || p.getZ() > z1 || p.getY() > y1) && !l.getBlockState(p).isSolidRender()) return p.immutable();
		return null;
	}

	private static BlockState roche(int x, int y, int z) {
		int h = Math.floorMod((x * 73428767) ^ (y * 912931) ^ (z * 42317861), 100);
		return (h < 62 ? Blocks.DEEPSLATE : h < 82 ? Blocks.TUFF : h < 96 ? Blocks.COBBLED_DEEPSLATE : h < 98 ? Blocks.DEEPSLATE_DIAMOND_ORE : Blocks.DEEPSLATE_GOLD_ORE).defaultBlockState();
	}

	/** Entoure la base d'une paroi de roche qu'on traverse pour sortir, bouche les trous du sol et éclaire l'intérieur. */
	private static void enfermer(ClientLevel l) {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int x = x0 - 1; x <= x1 + 1; x++) for (int y = y0; y <= y1 + 1; y++) for (int z = z0 - 1; z <= z1 + 1; z++) {
			boolean lampe = false;
			if (y > y0 && y <= y1 && x >= x0 && x <= x1 && z >= z0 && z <= z1) {
				lampe = (x - x0) % 6 == 3 && (y - y0) % 6 == 3 && (z - z0) % 6 == 3;
				if (!lampe) continue;
			}
			p.set(x, y, z);
			boolean construit = base.contains(p.asLong());
			// Sous un sol en verre, on verrait le vrai terrain.
			if (y == y0 && construit && !l.getBlockState(p).isSolidRender()) garnir(l, new BlockPos(x, y - 1, z), roche(x, y - 1, z));
			if (construit || pile(p) != null || !l.isInsideBuildHeight(y)) continue;
			if (!lampe) garnir(l, p.immutable(), roche(x, y, z));
			else if (l.getBlockState(p).isAir()) garnir(l, p.immutable(), Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 13));
		}
	}

	private static void garnir(ClientLevel l, BlockPos p, BlockState s) {
		// Une case du terrain déjà vidée garde la trace de son vrai bloc.
		coque.add(p.asLong());
		ajouter(l, p, s, null);
	}

	private static void liberer(ClientLevel l) {
		for (long k : coque.toLongArray()) retirer(l, BlockPos.of(k));
		coque.clear();
		if (zone != null && cachable) vider(l, x0, z0, x1, z1);
	}

	private static boolean positionMasquee;

	private static void ajusterCoque(ClientLevel l, LocalPlayer j) {
		dedans = !Corps.traverse() && dansLaBase(j.position(), dedans ? .3 : 0);
		if (positionMasquee != positionCachee()) { positionMasquee = positionCachee(); Minecraft.getInstance().debugEntries.rebuildCurrentList(); }
		boolean voulu = Cfg.c.cacherExterieur && cachable && file.isEmpty() && !Corps.traverse() && dansLaBase(j.position(), enferme ? .3 : 0);
		if (voulu == enferme) return;
		enferme = voulu;
		Fondu.lancer();
		long t = System.nanoTime();
		if (voulu) enfermer(l); else liberer(l);
		Mirage.LOG.debug("Extérieur {} en {} ms", voulu ? "caché" : "rendu", (System.nanoTime() - t) / 1_000_000);
	}

	/** Des faux blocs sont affichés, ou une base est en train de l'être. */
	static boolean present() { return actif || zone != null; }

	/** La fausse base telle qu'elle est affichée, sans la paroi ni le terrain effacé. */
	static List<Schemas.Bloc> construction() {
		List<Schemas.Bloc> l = new java.util.ArrayList<>();
		for (long k : base.toLongArray()) { Faux f = faux.get(k); if (f != null && f.pile == null && !f.montre.isAir()) l.add(new Schemas.Bloc(BlockPos.of(k), f.montre)); }
		return l;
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
		enferme = false;
		coque.clear();
		base.clear();
		pilesBase.clear();
		file.clear();
		List<BlockPos> a = faux.long2ObjectEntrySet().stream().filter(e -> e.getValue().pile == null).map(e -> BlockPos.of(e.getLongKey())).toList();
		a.forEach(p -> retirer(l, p));
	}

	static void tick(ClientLevel l) {
		for (int i = 0; i < PAR_TICK && !file.isEmpty(); i++) {
			Schemas.Bloc b = file.poll();
			if (l.isInsideBuildHeight(b.pos().getY()) && pile(b.pos()) == null) ajouter(l, b.pos(), b.etat(), null);
		}
		if (file.isEmpty() && aDegager) { aDegager = false; degager(Minecraft.getInstance().player); }
		ajusterCoque(l, Minecraft.getInstance().player);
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
		if (zone != null && cachable) vider(l, c.getPos().getMinBlockX(), c.getPos().getMinBlockZ(), c.getPos().getMaxBlockX(), c.getPos().getMaxBlockZ());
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
		if (!(g instanceof ClientLevel) && !(g instanceof LevelChunk c && c.getLevel().isClientSide())) return null;
		// La paroi se traverse à pied pour sortir, mais son sol porte, et elle arrête un vol.
		if (Cfg.c.collisions && !Corps.traverse() && (p.getY() <= y0 || Vol.actif() || !coque.contains(p.asLong()))) return null;
		Faux f = faux.get(p.asLong());
		return f == null || f.pile != null || f.montre != etat || f.reel == etat ? null : f.reel;
	}

	static boolean enFile() { return !file.isEmpty(); }
}

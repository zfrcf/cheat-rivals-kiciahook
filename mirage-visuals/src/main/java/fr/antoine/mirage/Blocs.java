package fr.antoine.mirage;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.entity.DecoratedPotBlockEntity;
import net.minecraft.world.level.block.entity.ShelfBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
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
	/** Quatre pages de butin. */
	public static final int CAPACITE = 45 * 64 * 4;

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

	public static void oublier() { Vague.arreter(); ensuite = null; Coffres.oublier(); Schemas.oublier(); Decor.oublier(); Regear.oublier(); donnees.clear(); aDecorer = null; aDegager = aEntrer = false; arrivee = null; zone = null; coque.clear(); base.clear(); enferme = dedans = false; pilesBase.clear(); Fondu.oublier(); faux.clear(); parChunk.clear(); file.clear(); actif = false; }
	/** Faux spawners laissés dans une autre dimension : ils y seront encore au retour. */
	private static final java.util.Map<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>, java.util.Map<Long, Faux>> ailleurs = new java.util.HashMap<>();
	private static net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension;

	/** Portail, /spawn dans un autre monde : la base ne suit pas, chaque dimension garde ses faux spawners. */
	static void changerDeMonde(ClientLevel l) {
		java.util.Map<Long, Faux> piles = new java.util.HashMap<>();
		faux.long2ObjectEntrySet().forEach(e -> { if (e.getValue().pile != null) piles.put(e.getLongKey(), e.getValue()); });
		if (dimension != null && !piles.isEmpty()) ailleurs.put(dimension, piles);
		oublier();
		dimension = l.dimension();
		java.util.Map<Long, Faux> retour = ailleurs.remove(dimension);
		if (retour == null) return;
		retour.forEach((k, f) -> { faux.put((long) k, f); parChunk.computeIfAbsent(ChunkPos.asLong(BlockPos.of(k)), x -> new LongOpenHashSet()).add((long) k); });
		actif = true;
	}

	/** Connexion ou déconnexion : on repart de zéro, dans la dimension où l'on arrive. */
	static void oublierTout() {
		oublier();
		ailleurs.clear();
		ClientLevel l = Minecraft.getInstance().level;
		dimension = l == null ? null : l.dimension();
	}

	public static int nombreSchema() { return (int) faux.long2ObjectEntrySet().stream().filter(e -> e.getValue().pile == null && !e.getValue().montre.isAir() && !coque.contains(e.getLongKey())).count() + file.size(); }

	private static void ecrire(ClientLevel l, BlockPos p, BlockState s) {
		l.setBlock(p, s, DRAPEAUX);
		if (s.is(Blocks.SPAWNER) && l.getBlockEntity(p) instanceof SpawnerBlockEntity b) { Pile n = pileOuverte(p); b.setEntityId((n == null ? Creature.actuelle() : n.creature).entite, l.getRandom()); }
		CompoundTag t = donnees.isEmpty() ? null : donnees.get(p.asLong());
		if (t != null && s.hasBlockEntity()) garnir(l, l.getBlockEntity(p), t);
	}

	/** Contenus écrits dans le fichier : texte des panneaux, motifs, objets des étagères. */
	private static final Long2ObjectOpenHashMap<CompoundTag> donnees = new Long2ObjectOpenHashMap<>();
	private static List<Schemas.Entite> aDecorer;
	private static Rotation tourDecor = Rotation.NONE;

	private static boolean decoratif(BlockEntity e) {
		return e instanceof SignBlockEntity || e instanceof BannerBlockEntity || e instanceof SkullBlockEntity || e instanceof ShelfBlockEntity || e instanceof DecoratedPotBlockEntity || e instanceof CampfireBlockEntity;
	}

	private static void garnir(ClientLevel l, BlockEntity e, CompoundTag t) {
		if (!decoratif(e)) return;
		try { e.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, l.registryAccess(), t)); }
		catch (RuntimeException x) { Mirage.LOG.debug("Contenu de bloc ignoré", x); }
	}

	/** Contenus actuels, pour enregistrer la base. */
	static List<Schemas.Donnee> donnees(ClientLevel l) {
		List<Schemas.Donnee> r = new java.util.ArrayList<>();
		for (long k : base.toLongArray()) {
			BlockPos p = BlockPos.of(k);
			if (!(l.getBlockEntity(p) instanceof BlockEntity e) || !decoratif(e)) continue;
			TagValueOutput o = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, l.registryAccess());
			e.saveWithId(o);
			r.add(new Schemas.Donnee(p, o.buildResult()));
		}
		return r;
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
		Vague.arreter();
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
		if (l.isLoaded(p)) { ecrire(l, p, f.reel); prevenirCartes(l, p); }
	}

	/** Marques ajoutées aux tronçons par les cartes Xaero, quand elles sont installées. */
	private static java.lang.reflect.Field[] marques;

	/** Une carte Xaero ne relit une zone que si on la lui signale : sans cela, l'empreinte d'une base retirée y resterait. */
	private static void prevenirCartes(ClientLevel l, BlockPos p) {
		if (marques == null) marques = java.util.stream.Stream.of("xaero_chunkClean", "xaero_wm_chunkClean").map(n -> { try { return LevelChunk.class.getField(n); } catch (NoSuchFieldException e) { return null; } }).filter(java.util.Objects::nonNull).toArray(java.lang.reflect.Field[]::new);
		if (marques.length == 0) return;
		LevelChunk c = l.getChunkAt(p);
		try { for (java.lang.reflect.Field f : marques) f.setBoolean(c, false); }
		catch (IllegalAccessException e) { marques = new java.lang.reflect.Field[0]; }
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

	/** Affiche la construction d'un coup. */
	public static void placer(Schemas.Plan plan, Rotation tour) {
		preparer(plan, tour);
		file.addAll(plan.blocs());
		aDecorer = decor(plan);
		if (cachable) aVider(Minecraft.getInstance().level, x0, z0, x1, z1, p -> montrer(Minecraft.getInstance().level, p, Blocks.AIR.defaultBlockState()));
	}

	private static List<Schemas.Entite> decor(Schemas.Plan plan) { return plan.entites().stream().filter(e -> !e.nbt().getStringOr("id", "").equals(Schemas.ARRIVEE)).toList(); }

	/** Retient l'emprise et les contenus de la construction ; rien n'est encore affiché. */
	private static void preparer(Schemas.Plan plan, Rotation tour) {
		List<Schemas.Bloc> blocs = plan.blocs();
		ClientLevel monde = Minecraft.getInstance().level;
		aDegager = true;
		aEntrer = false;
		arrivee = null;
		pose = plan;
		tourDecor = tour;
		for (Schemas.Donnee d : plan.donnees()) {
			donnees.put(d.pos().asLong(), d.nbt());
			if (!d.nbt().contains("Items")) continue;
			NonNullList<ItemStack> objets = NonNullList.withSize(27, ItemStack.EMPTY);
			ContainerHelper.loadAllItems(TagValueInput.create(ProblemReporter.DISCARDING, monde.registryAccess(), d.nbt()), objets);
			Coffres.duFichier(d.pos(), objets);
		}
		x0 = y0 = z0 = Integer.MAX_VALUE;
		x1 = y1 = z1 = Integer.MIN_VALUE;
		base.clear();
		creux.clear();
		plan.creux().forEach(p -> creux.add(p.asLong()));
		niveau = plan.sol();
		for (Schemas.Bloc b : blocs) {
			BlockPos p = b.pos();
			x0 = Math.min(x0, p.getX()); y0 = Math.min(y0, p.getY()); z0 = Math.min(z0, p.getZ());
			x1 = Math.max(x1, p.getX()); y1 = Math.max(y1, p.getY()); z1 = Math.max(z1, p.getZ());
			base.add(p.asLong());
		}
		y1 += 6;
		zone = blocs.isEmpty() ? null : new AABB(x0, y0 - 1, z0, x1 + 1, y1 + 2, z1 + 1);
		cachable = zone != null && (long) (x1 - x0 + 3) * (y1 - y0 + 2) * (z1 - z0 + 3) <= VOLUME_MAX;
	}

	// ───────── Apparition et retrait en vague ─────────

	/** La base pousse du sol, à partir de la hauteur {@code sol}. {@code autour} : le joueur est dedans et ne bouge pas. */
	static void faireMonter(Schemas.Plan plan, Rotation tour, int sol, boolean autour) {
		ClientLevel l = Minecraft.getInstance().level;
		LocalPlayer j = Minecraft.getInstance().player;
		preparer(plan, tour);
		if (zone == null) return;
		Long2ObjectOpenHashMap<BlockState> fin = new Long2ObjectOpenHashMap<>(plan.blocs().size() * 2);
		for (Schemas.Bloc b : plan.blocs()) if (l.isInsideBuildHeight(b.pos().getY()) && pile(b.pos()) == null) fin.put(b.pos().asLong(), b.etat());
		if (cachable) aVider(l, x0, z0, x1, z1, p -> fin.put(p.asLong(), Blocks.AIR.defaultBlockState()));
		if (autour && cachable && Cfg.c.cacherExterieur) coque(l, p -> { BlockState s = fin.get(p.asLong()); return s != null ? s : l.getBlockState(p); }, (p, s) -> { coque.add(p.asLong()); fin.put(p.asLong(), s); });
		actif = true;
		int haut = autour ? plafond(j.blockPosition().atY(sol + 1), p -> fin.getOrDefault(p.asLong(), Blocks.AIR.defaultBlockState())) : y1 - 6;
		if (autour) { plancher = sol + 1; Corps.soulever(j, true); }
		Vague.monter(l, fin, coque::contains, Cfg.c.decor ? decor(plan) : List.of(), tour, sol, haut, y0, y1 - 6, j.position(), rayon(j), () -> { enferme = !coque.isEmpty(); });
	}

	/** Hauteur du plafond autour du joueur, ou sommet de la base s'il est à ciel ouvert. */
	private static int plafond(BlockPos pieds, java.util.function.Function<BlockPos, BlockState> etat) {
		int max = 0, ouverts = 0, n = 0;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int a = -14; a <= 14; a += 2) for (int b = -14; b <= 14; b += 2) {
			int x = pieds.getX() + a, z = pieds.getZ() + b, y = pieds.getY();
			if (x < x0 || x > x1 || z < z0 || z > z1 || etat.apply(p.set(x, y, z)).isSolidRender() || etat.apply(p.set(x, y + 1, z)).isSolidRender()) continue;
			while (y < y1 - 6 && !etat.apply(p.set(x, y, z)).isSolidRender()) y++;
			n++;
			if (y >= y1 - 6) ouverts++; else max = Math.max(max, y);
		}
		return n == 0 || ouverts * 5 > n ? y1 - 6 : Math.max(max, pieds.getY() + 3);
	}

	/** Distance du joueur au coin le plus éloigné de la base. */
	private static double rayon(LocalPlayer j) { return Math.hypot(Math.max(Math.abs(x0 - j.getX()), Math.abs(x1 - j.getX())), Math.max(Math.abs(z0 - j.getZ()), Math.abs(z1 - j.getZ()))); }

	/** La base rentre dans le sol et rend le vrai terrain. Le joueur reprend d'abord la place de son personnage. */
	public static void faireDisparaitre() {
		Minecraft mc = Minecraft.getInstance();
		if (zone == null || Vague.active()) return;
		if (!Cfg.c.vague || !file.isEmpty()) { enleverSchema(mc.level); return; }
		Corps.reprendre(mc.player);
		// Le ciel revient tout de suite : il se découvre à mesure que les murs descendent.
		enferme = false;
		Long2ObjectOpenHashMap<BlockState> vus = new Long2ObjectOpenHashMap<>(faux.size());
		for (var e : faux.long2ObjectEntrySet()) if (e.getValue().pile == null) vus.put(e.getLongKey(), e.getValue().montre);
		boolean dedans = dansLaBase(mc.player.position(), .3);
		int sol = Math.clamp(dedans ? net.minecraft.util.Mth.floor(mc.player.getY() + .07) - 1 : niveau, y0, y1 - 6);
		Vague.descendre(mc.level, vus, coque::contains, sol, dedans ? plafond(mc.player.blockPosition().atY(sol + 1), p -> coque.contains(p.asLong()) ? Blocks.AIR.defaultBlockState() : mc.level.getBlockState(p)) : y1 - 6, y0, y1 - 6, mc.player.position(), rayon(mc.player), () -> { enleverSchema(mc.level); remplacer(); });
	}

	/** Une fausse base est affichée, ou en train d'apparaître. */
	public static boolean posee() { return zone != null; }

	/** Raccourci clavier : la base choisie apparaît autour du joueur, ou disparaît. */
	static void basculer() {
		if (Vague.active()) return;
		if (zone != null) faireDisparaitre(); else Schemas.apparaitre(Cfg.c.fichier);
	}

	/** Base qui prendra la place de celle qui s'en va. */
	private static String ensuite;

	/** Raccourci clavier : la base affichée rentre dans le sol et la suivante de la même rubrique pousse à sa place. */
	static void suivante() {
		if (Vague.active()) return;
		List<String> l = Schemas.fichiers().stream().filter(n -> Schemas.rubrique(n) == Schemas.rubrique(Cfg.c.fichier)).toList();
		if (l.isEmpty()) return;
		Cfg.c.fichier = l.get((l.indexOf(Cfg.c.fichier) + 1) % l.size());
		Cfg.enregistrer();
		if (zone == null) { Schemas.apparaitre(Cfg.c.fichier); return; }
		Schemas.prechauffer();
		ensuite = Cfg.c.fichier;
		faireDisparaitre();
		if (zone == null) remplacer();
	}

	private static void remplacer() {
		String f = ensuite;
		ensuite = null;
		if (f != null) Schemas.apparaitre(f);
	}

	/** Change ce que montre une case, à l'écran seulement. */
	static void montrer(ClientLevel l, BlockPos p, BlockState s) { ajouter(l, p, s, null); }

	/** Vide une case de la base qui s'en va : le vrai terrain y reviendra, ou tout de suite s'il n'y avait que de l'air. */
	static void effacer(ClientLevel l, BlockPos p) {
		Faux f = faux.get(p.asLong());
		if (f == null) return;
		if (f.reel.isAir()) retirer(l, p); else changer(l, p, Blocks.AIR.defaultBlockState());
	}

	// ───────── Cacher l'extérieur ─────────

	/** Blocs de la construction elle-même, puis ceux de la paroi rocheuse montrée quand on est dedans. */
	private static final LongOpenHashSet base = new LongOpenHashSet(), coque = new LongOpenHashSet();
	private static boolean enferme;

	private static boolean dedans;

	/** Minicarte et coordonnées sont masquées : le joueur se promène dans la base. */
	public static boolean positionCachee() { return dedans && Cfg.c.cacherPosition; }

	/** Clarté ajoutée partout dans la base, de 0 à 1 : elle vient et s'en va avec les murs. */
	public static float clarte() { return (float) Cfg.c.clarte * presence(); }

	/** Part de la base visible autour du joueur, de 0 à 1. */
	private static float presence() { return enferme || Vague.active() && !coque.isEmpty() ? Vague.avancee() : 0; }

	/** Distance de la caméra en vue F5 ; hors de la base, celle du jeu. */
	public static float recul(float d) {
		float a = Cfg.c.reculCamera <= 4 ? 0 : presence();
		return a <= 0 ? d : Math.max(d, net.minecraft.util.Mth.lerp(a * a * (3 - 2 * a), d, (float) Cfg.c.reculCamera));
	}

	/** Le joueur est dans la base et ne voit plus rien du dehors. */
	public static boolean enferme() { return enferme; }

	/** Cases vides des caves, et niveau du sol : en dessous, le vrai terrain reste en place partout ailleurs. */
	private static final LongOpenHashSet creux = new LongOpenHashSet();
	private static int niveau;
	static List<BlockPos> creux() { return java.util.Arrays.stream(creux.toLongArray()).mapToObj(BlockPos::of).toList(); }

	/** Efface de l'écran le vrai terrain qui dépasserait dans la base (arbres, collines, eau). */
	private static void vider(ClientLevel l, int xa, int za, int xb, int zb) { aVider(l, xa, za, xb, zb, p -> montrer(l, p, Blocks.AIR.defaultBlockState())); }

	private static void aVider(ClientLevel l, int xa, int za, int xb, int zb, java.util.function.Consumer<BlockPos> sortie) {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int x = Math.max(xa, x0); x <= Math.min(xb, x1); x++) for (int z = Math.max(za, z0); z <= Math.min(zb, z1); z++) for (int y = y0 + 1; y <= y1; y++)
			if ((y > niveau || creux.contains(BlockPos.asLong(x, y, z))) && !l.getBlockState(p.set(x, y, z)).isAir() && !base.contains(p.asLong()) && !faux.containsKey(p.asLong())) sortie.accept(p.immutable());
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
	private static void enfermer(ClientLevel l) { coque(l, l::getBlockState, (p, s) -> garnir(l, p, s)); }

	/** Cases de la paroi, d'après ce que montre {@code etat}. */
	private static void coque(ClientLevel l, java.util.function.Function<BlockPos, BlockState> etat, java.util.function.BiConsumer<BlockPos, BlockState> sortie) {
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
			if (y == y0 && construit && !etat.apply(p).isSolidRender()) sortie.accept(new BlockPos(x, y - 1, z), roche(x, y - 1, z));
			if (construit || pile(p) != null || !l.isInsideBuildHeight(y)) continue;
			if (!lampe) sortie.accept(p.immutable(), roche(x, y, z));
			else if (etat.apply(p).isAir()) sortie.accept(p.immutable(), Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15));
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

	private static void positionMasquee() { if (positionMasquee != positionCachee()) { positionMasquee = positionCachee(); Minecraft.getInstance().debugEntries.rebuildCurrentList(); } }

	private static void ajusterCoque(ClientLevel l, LocalPlayer j) {
		dedans = !Corps.traverse() && dansLaBase(j.position(), dedans ? .3 : 0);
		positionMasquee();
		if (Vague.active()) return;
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
		Vague.arreter();
		Decor.retirer(l);
		donnees.clear();
		aDecorer = null;
		pose = null;
		arrivee = null;
		zone = null;
		enferme = false;
		coque.clear();
		base.clear();
		creux.clear();
		pilesBase.clear();
		file.clear();
		List<BlockPos> a = faux.long2ObjectEntrySet().stream().filter(e -> e.getValue().pile == null).map(e -> BlockPos.of(e.getLongKey())).toList();
		a.forEach(p -> retirer(l, p));
	}

	static void tick(ClientLevel l) {
		if (Vague.active()) {
			Vague.tick(l);
			// Le sol sous les pieds est en train de changer : on ne passe pas au travers.
			LocalPlayer j = Minecraft.getInstance().player;
			if (Vague.monte() && Corps.decale() && zone != null && j.getY() < plancher) { j.setPos(j.getX(), plancher, j.getZ()); j.setDeltaMovement(j.getDeltaMovement().multiply(1, 0, 1)); }
			if (Vague.active()) { if (Vague.monte()) ajusterCoque(l, j); return; }
		}
		for (int i = 0; i < PAR_TICK && !file.isEmpty(); i++) {
			Schemas.Bloc b = file.poll();
			if (l.isInsideBuildHeight(b.pos().getY()) && pile(b.pos()) == null) ajouter(l, b.pos(), b.etat(), null);
		}
		LocalPlayer j = Minecraft.getInstance().player;
		if (file.isEmpty() && aDecorer != null) { Decor.placer(l, aDecorer, tourDecor); aDecorer = null; }
		if (file.isEmpty() && aDegager) { aDegager = false; if (!aEntrer || !installer(j)) degager(j); aEntrer = false; pose = null; }
		ajusterCoque(l, Minecraft.getInstance().player);
	}

	private static boolean aEntrer;
	/** Construction en cours de pose, et l'endroit où le joueur s'y retrouvera. */
	private static Schemas.Plan pose;
	private static Visite.Arrivee arrivee;
	/** Hauteur des pieds du joueur quand la base pousse autour de lui. */
	static double plancher;

	/** Une fois la base posée, le joueur se retrouvera à l'intérieur, à l'entrée de la plus longue salle. */
	static void entrer() { aEntrer = true; arrivee = pose == null ? null : new Visite(pose, tourDecor).arrivee; }

	private static boolean installer(LocalPlayer j) {
		if (!Cfg.c.collisions || zone == null || !cachable || arrivee == null) return false;
		poser(j, arrivee.pos(), arrivee.cap());
		return true;
	}

	private static void poser(LocalPlayer j, Vec3 v, float cap) {
		Corps.soulever(j, false);
		j.setPos(v);
		j.setYRot(cap);
		j.setXRot(4);
		j.setOldPosAndRot();
		j.setDeltaMovement(Vec3.ZERO);
	}

	/** La base est apparue sur le joueur : on le remonte au premier endroit libre. */
	private static void degager(LocalPlayer j) {
		if (!Cfg.c.collisions) return;
		for (double dy = 0; dy <= 40; dy += .5) if (j.level().noCollision(j, j.getBoundingBox().move(0, dy, 0).deflate(.01))) {
			if (dy > 0) { Vec3 p = j.position().add(0, dy, 0); Corps.soulever(j, false); j.setPos(p); j.setDeltaMovement(Vec3.ZERO); }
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
		if (Cfg.c.collisions && Vague.monte() && Corps.decale()) { BlockState v = Vague.prevu(p); if (v != null && v != etat) return v; }
		// La paroi se traverse à pied pour sortir, mais son sol porte, et elle arrête un vol.
		if (Cfg.c.collisions && !Corps.traverse() && (p.getY() <= y0 || Vol.actif() || !coque.contains(p.asLong()))) return null;
		Faux f = faux.get(p.asLong());
		return f == null || f.pile != null || f.montre != etat || f.reel == etat ? null : f.reel;
	}

	static boolean enFile() { return !file.isEmpty(); }
}

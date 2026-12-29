package fr.antoine.mirage;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.datafixers.DSL;
import com.mojang.serialization.Dynamic;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.SharedConstants;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Lecture des .schem (WorldEdit), .litematic (Litematica) et .nbt (bloc de structure) : blocs, panneaux, coffres, cadres et armures. */
public final class Schemas {
	public record Bloc(BlockPos pos, BlockState etat) {}
	/** Cadre ou présentoir d'armure, avec sa position exacte. */
	public record Entite(Vec3 pos, CompoundTag nbt) {}
	/** Contenu d'un bloc : texte d'un panneau, objets d'un coffre, motif d'une bannière. */
	public record Donnee(BlockPos pos, CompoundTag nbt) {}
	/** {@code sol} : hauteur du sol, ou {@link #BAS} pour la couche la plus basse ; {@code creux} : cases vides sous ce sol (caves). */
	public record Plan(List<Bloc> blocs, List<Entite> entites, List<Donnee> donnees, List<BlockPos> creux, int sol) {
		Plan() { this(new ArrayList<>(), new ArrayList<>(), new ArrayList<>()); }
		public Plan(List<Bloc> blocs, List<Entite> entites, List<Donnee> donnees) { this(blocs, entites, donnees, new ArrayList<>(), BAS); }
	}
	static final int BAS = Integer.MIN_VALUE;
	/** Repère invisible écrit par nos constructions : où apparaître quand on entre. */
	static final String ARRIVEE = "mirage:arrivee";
	/** Construction d'un créateur : son titre, son auteur et l'adresse où elle est publiée. */
	public record Credit(String titre, String auteur, String lien) {}

	public static final int MAX = 400_000;
	private static final int MAX_ENTITES = 600;
	private static final Path JEU = FabricLoader.getInstance().getGameDir(), LITEMATICA = JEU.resolve("schematics");
	public static final Path DOSSIER = JEU.resolve("mirage").resolve("schematics");
	/** Préfixe des fichiers lus dans le dossier de Litematica, où arrivent aussi les téléchargements de Donut Schematics. */
	private static final String EXTERNE = "litematica/";

	private Schemas() {}

	// ───────── Fichiers ─────────

	private static final List<String> FOURNIES = new ArrayList<>();
	private static final Map<String, Credit> CREDITS = new HashMap<>();

	static void preparerDossier() {
		try (InputStream i = Schemas.class.getResourceAsStream("/schematics/liste.txt")) {
			Files.createDirectories(DOSSIER);
			if (i != null) for (String n : new String(i.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) if (!n.isBlank()) FOURNIES.add(n.trim() + ".schem");
			for (String n : FOURNIES) try (InputStream f = Schemas.class.getResourceAsStream("/schematics/" + n)) {
				// Les bases fournies suivent la version du mod ; les tiennes ne sont jamais touchées.
				if (f != null) Files.copy(f, DOSSIER.resolve(n), StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) { Mirage.LOG.warn("Dossier des schematics inaccessible", e); }
		for (ModContainer m : FabricLoader.getInstance().getAllMods()) if (m.getMetadata().containsCustomValue("mirage:schematics")) pack(m);
	}

	/** Pack de constructions : un .jar sans code, avec un liste.json qui donne titre, auteur et lien de chaque fichier. */
	private static void pack(ModContainer m) {
		String dossier = m.getMetadata().getCustomValue("mirage:schematics").getAsString();
		try {
			Path liste = m.findPath(dossier + "/liste.json").orElseThrow(() -> new IOException("liste.json absent"));
			for (JsonElement e : JsonParser.parseString(Files.readString(liste)).getAsJsonArray()) {
				JsonObject o = e.getAsJsonObject();
				String f = Path.of(o.get("fichier").getAsString()).getFileName().toString();
				if (!lisible(f)) continue;
				Path source = m.findPath(dossier + "/" + f).orElse(null);
				if (source == null) continue;
				Files.copy(source, DOSSIER.resolve(f), StandardCopyOption.REPLACE_EXISTING);
				CREDITS.put(f, new Credit(o.get("titre").getAsString(), o.get("auteur").getAsString(), o.has("lien") ? o.get("lien").getAsString() : ""));
			}
		} catch (IOException | RuntimeException e) { Mirage.LOG.warn("Pack de constructions illisible : {}", m.getMetadata().getId(), e); }
	}

	public static Credit credit(String f) { return CREDITS.get(f); }

	private static boolean lisible(String n) { String s = n.toLowerCase(Locale.ROOT); return s.endsWith(".schem") || s.endsWith(".litematic") || s.endsWith(".nbt"); }

	/** Toutes les constructions : fournies, ajoutées dans le dossier, et celles de Litematica. */
	public static List<String> fichiers() {
		List<String> l = new ArrayList<>();
		try (Stream<Path> s = Files.list(DOSSIER)) { s.map(p -> p.getFileName().toString()).filter(Schemas::lisible).sorted().forEach(l::add); }
		catch (IOException e) { Mirage.LOG.debug("Dossier illisible", e); }
		if (Files.isDirectory(LITEMATICA)) try (Stream<Path> s = Files.walk(LITEMATICA, 4)) {
			s.filter(p -> Files.isRegularFile(p) && lisible(p.getFileName().toString())).limit(400).map(p -> EXTERNE + LITEMATICA.relativize(p).toString().replace('\\', '/')).sorted().forEach(l::add);
		} catch (IOException e) { Mirage.LOG.debug("Dossier Litematica illisible", e); }
		return l;
	}

	/** Rubriques du menu : 0 stashs, 1 bases, 2 créateurs, 3 fichiers du joueur. */
	public static int rubrique(String f) { return CREDITS.containsKey(f) ? 2 : !FOURNIES.contains(f) ? 3 : f.startsWith("stash_") ? 0 : 1; }

	private static Path chemin(String nom) throws IOException {
		if (!nom.startsWith(EXTERNE)) return DOSSIER.resolve(Path.of(nom).getFileName());
		Path p = LITEMATICA.resolve(nom.substring(EXTERNE.length())).normalize();
		if (!p.startsWith(LITEMATICA)) throw new IOException("chemin refusé");
		return p;
	}

	/** Copie dans le dossier du mod les constructions glissées sur le menu : fichiers, dossiers ou .zip. */
	public static List<String> importer(List<Path> chemins) {
		List<String> l = new ArrayList<>();
		for (Path c : chemins) try {
			if (Files.isDirectory(c)) { try (Stream<Path> s = Files.walk(c, 4)) { l.addAll(importer(s.filter(p -> Files.isRegularFile(p) && lisible(p.getFileName().toString())).limit(200).toList())); } }
			else if (lisible(c.getFileName().toString())) { String n = c.getFileName().toString(); Files.copy(c, DOSSIER.resolve(n), StandardCopyOption.REPLACE_EXISTING); l.add(n); }
			else if (c.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".zip")) try (ZipFile z = new ZipFile(c.toFile())) {
				for (ZipEntry e : z.stream().filter(x -> !x.isDirectory() && lisible(x.getName())).limit(200).toList()) {
					String n = Path.of(e.getName()).getFileName().toString();
					try (InputStream i = z.getInputStream(e)) { Files.copy(i, DOSSIER.resolve(n), StandardCopyOption.REPLACE_EXISTING); l.add(n); }
				}
			}
		} catch (IOException | RuntimeException e) { Mirage.LOG.warn("Import impossible : {}", c, e); }
		return l;
	}

	/** palais_amethyste.schem → Palais violet */
	public static String titre(String f) {
		Credit k = CREDITS.get(f);
		if (k != null) return k.titre;
		String n = f.substring(f.lastIndexOf('/') + 1).replaceAll("(?i)\\.(schem|litematic|nbt)$", "").replace('_', ' ');
		String joli = switch (n) {
			case "palais amethyste" -> "Palais violet";
			case "base gilded" -> "Gilded";
			case "base copper" -> "Copper";
			case "coffre fort" -> "Coffre-fort";
			case "ferme a spawners" -> "Ferme à spawners";
			case "chateau" -> "Château";
			case "cathedrale" -> "Cathédrale";
			case "forteresse nether" -> "Forteresse Nether";
			case "citadelle end" -> "Citadelle de l'End";
			case "dome ocean" -> "Dôme océan";
			case "usine cuivre" -> "Usine de cuivre";
			case "stash amethyste" -> "Améthyste";
			case "stash foret" -> "Sous-bois";
			case "stash pale" -> "Chêne pâle";
			case "stash noel" -> "Noël";
			case "stash abysses" -> "Abysses";
			case "stash ocean" -> "Océan";
			default -> n.startsWith("stash ") && FOURNIES.contains(f) ? Character.toUpperCase(n.charAt(6)) + n.substring(7) : null;
		};
		if (joli != null) return joli;
		return n.isEmpty() ? f : Character.toUpperCase(n.charAt(0)) + n.substring(1);
	}

	// ───────── Placement ─────────

	private static String nom;
	private static BlockPos centre;
	private static Rotation tour = Rotation.NONE;
	private static int profondeur;

	/** Pose la base choisie, entrée face au joueur ({@code devant}) ou centrée sur lui. */
	public static int poser(ClientLevel l, LocalPlayer j, String fichier, boolean devant) throws IOException {
		Direction d = j.getDirection();
		tour = switch (d) { case WEST -> Rotation.CLOCKWISE_90; case NORTH -> Rotation.CLOCKWISE_180; case EAST -> Rotation.COUNTERCLOCKWISE_90; default -> Rotation.NONE; };
		nom = fichier;
		BlockPos p = j.blockPosition();
		Vague.arreter();
		Plan b = lire(l, fichier);
		int za = Integer.MAX_VALUE, zb = Integer.MIN_VALUE, bas = za, haut = zb;
		for (Bloc c : b.blocs) { za = Math.min(za, c.pos.getZ()); zb = Math.max(zb, c.pos.getZ()); bas = Math.min(bas, c.pos.getY()); haut = Math.max(haut, c.pos.getY()); }
		profondeur = zb - za + 1;
		centre = devant ? p.relative(d, profondeur / 2 + 3) : p;
		// Une cave plus profonde que le monde, ou une tour plus haute : on décale tout pour ne rien perdre.
		int sol = b.sol == BAS ? bas : b.sol, min = l.getMinY() + 1 + sol - bas, max = l.getMaxY() + 1 + sol - haut;
		centre = centre.atY(Math.max(min, Math.min(max, centre.getY())));
		if (!devant || !Cfg.c.vague) return rafraichir(l, b);
		Blocs.retirerSchema(l);
		Plan q = placer(b, centre, tour);
		Blocs.faireMonter(q, tour, centre.getY() - 1, false);
		return q.blocs.size();
	}

	/** Hauteur où se posera le sol de la base : celle des pieds, ou du sol dessous si le joueur saute. */
	private static int pieds(ClientLevel l, LocalPlayer j) {
		int y = net.minecraft.util.Mth.floor(j.getY() + .07);
		if (j.onGround() || j.getAbilities().flying) return y;
		BlockPos p = j.blockPosition();
		for (int i = 1; i <= 5; i++) if (!Blocs.reel(l, p.below(i)).getCollisionShape(l, p.below(i)).isEmpty()) return p.getY() - i + 1;
		return y;
	}

	/**
	 * La base pousse autour du joueur, qui ne bouge pas : son point d'arrivée vient se placer sous ses pieds,
	 * et la salle s'ouvre du côté que montre la caméra, vue F5 comprise.
	 */
	public static boolean apparaitre(String fichier) {
		var mc = net.minecraft.client.Minecraft.getInstance();
		ClientLevel l = mc.level;
		LocalPlayer j = mc.player;
		if (Vague.active()) return false;
		if (Vol.actif()) { Mirage.info("§cPose-toi avant de faire apparaître la base."); return false; }
		try {
			Memo m = memo(l.registryAccess().lookupOrThrow(Registries.BLOCK), fichier);
			if (!Cfg.c.collisions || !Cfg.c.vague) return arriver(fichier);
			// Une machine sans salle où se tenir : elle pousse devant le joueur.
			if (m.visite.arrivee == null || !m.visite.arrivee.salle()) {
				poser(l, j, fichier, true);
				Cfg.c.schema = true;
				Cfg.c.fichier = fichier;
				Cfg.enregistrer();
				return true;
			}
			var camera = mc.options.getCameraType();
			float vue = j.getYRot() + (camera.isMirrored() ? 180 : 0);
			Rotation r = Rotation.values()[Math.round(net.minecraft.util.Mth.wrapDegrees(vue - m.visite.arrivee.cap()) / 90) & 3];
			BlockPos repere = m.visite.place(camera.isFirstPerson() ? 0 : (int) Math.ceil(Cfg.c.reculCamera) + 1), cible = j.blockPosition().atY(pieds(l, j));
			// Pas la place sous les pieds pour les caves de cette base : on y entre par le fondu, à la bonne hauteur.
			int bas = m.plan.blocs.stream().mapToInt(c -> c.pos.getY()).min().orElse(0);
			if (cible.getY() - (repere.getY() - bas) < l.getMinY()) return arriver(fichier);
			Blocs.enleverSchema(l);
			tour = r;
			nom = fichier;
			centre = cible.subtract(repere.rotate(r)).offset(milieu(m.plan, r));
			Blocs.faireMonter(placer(m.plan, centre, r), r, cible.getY() - 1, true);
			Cfg.c.schema = true;
			Cfg.c.fichier = fichier;
			Cfg.enregistrer();
			return true;
		} catch (IOException | RuntimeException e) { Mirage.LOG.warn("Apparition impossible : {}", fichier, e); Mirage.info("§cFichier illisible : " + e.getMessage()); return false; }
	}

	/** Pose la base autour du joueur et l'emmène directement à l'intérieur. */
	public static boolean arriver(String fichier) {
		var mc = net.minecraft.client.Minecraft.getInstance();
		try {
			poser(mc.level, mc.player, fichier, false);
			Cfg.c.schema = true;
			Cfg.c.fichier = fichier;
			Cfg.enregistrer();
			Blocs.entrer();
			return true;
		} catch (IOException | RuntimeException e) { Mirage.info("§cFichier illisible : " + e.getMessage()); return false; }
	}

	public static boolean posee() { return centre != null; }
	static void oublier() { centre = null; }

	public static void tourner(ClientLevel l) throws IOException { tour = tour.getRotated(Rotation.CLOCKWISE_90); rafraichir(l, lire(l, nom)); }
	public static void decaler(ClientLevel l, int dy) throws IOException { centre = centre.above(dy); rafraichir(l, lire(l, nom)); }

	private static int rafraichir(ClientLevel l, Plan b) {
		Plan p = placer(b, centre, tour);
		Blocs.retirerSchema(l);
		Blocs.placer(p, tour);
		return p.blocs.size();
	}

	/** Blocs seuls, centrés sur {@code base} (sol au niveau des pieds - 1). */
	public static List<Bloc> charger(ClientLevel l, String nom, BlockPos base, Rotation tour) throws IOException { return placer(lire(l, nom), base, tour).blocs; }

	/** Point du plan tourné qui se pose sur le centre demandé : milieu de l'emprise, juste au-dessus du sol. */
	private static BlockPos milieu(Plan b, Rotation tour) {
		int x0 = Integer.MAX_VALUE, y0 = x0, z0 = x0, x1 = Integer.MIN_VALUE, z1 = x1;
		for (Bloc c : b.blocs) {
			BlockPos q = c.pos.rotate(tour);
			x0 = Math.min(x0, q.getX()); x1 = Math.max(x1, q.getX()); y0 = Math.min(y0, q.getY());
			z0 = Math.min(z0, q.getZ()); z1 = Math.max(z1, q.getZ());
		}
		return new BlockPos((x0 + x1) / 2, 1 + (b.sol == BAS ? y0 : b.sol), (z0 + z1) / 2);
	}

	/** Tourne le plan et le centre sur {@code base}. */
	static Plan placer(Plan b, BlockPos base, Rotation tour) {
		BlockPos d = base.subtract(milieu(b, tour));
		Vec3 v = Vec3.atLowerCornerOf(d);
		Plan r = new Plan(new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), b.sol == BAS ? BAS : base.getY() - 1);
		for (BlockPos c : b.creux) r.creux.add(c.rotate(tour).offset(d));
		for (Bloc c : b.blocs) r.blocs.add(new Bloc(c.pos.rotate(tour).offset(d), c.etat.rotate(tour)));
		for (Donnee c : b.donnees) r.donnees.add(new Donnee(c.pos.rotate(tour).offset(d), c.nbt));
		for (Entite e : b.entites) r.entites.add(new Entite(StructureTemplate.transform(e.pos, Mirror.NONE, tour, BlockPos.ZERO).add(v), e.nbt));
		return r;
	}

	// ───────── Lecture ─────────

	/** Dernière construction lue, gardée en mémoire : elle réapparaît sans attendre. */
	private record Memo(String nom, long date, Plan plan, Visite visite) {}
	private static volatile java.lang.ref.SoftReference<Memo> memo = new java.lang.ref.SoftReference<>(null);

	private static Memo memo(HolderLookup<Block> r, String nom) throws IOException {
		long date = Files.getLastModifiedTime(chemin(nom)).toMillis();
		Memo m = memo.get();
		if (m != null && m.nom.equals(nom) && m.date == date) return m;
		Plan b = lire(r, nom);
		m = new Memo(nom, date, b, new Visite(b, Rotation.NONE));
		memo = new java.lang.ref.SoftReference<>(m);
		return m;
	}

	/** Lit à l'avance la base choisie, en arrière-plan : rien ne saccade quand on appuie sur la touche. */
	public static void prechauffer() {
		var mc = net.minecraft.client.Minecraft.getInstance();
		if (mc.level == null || !Cfg.c.schema) return;
		HolderLookup<Block> r = mc.level.registryAccess().lookupOrThrow(Registries.BLOCK);
		String f = Cfg.c.fichier;
		net.minecraft.util.Util.backgroundExecutor().execute(() -> { try { memo(r, f); } catch (IOException | RuntimeException e) { Mirage.LOG.debug("Lecture anticipée impossible : {}", f, e); } });
	}

	public static Plan lire(ClientLevel l, String nom) throws IOException { return memo(l.registryAccess().lookupOrThrow(Registries.BLOCK), nom).plan; }

	private static Plan lire(HolderLookup<Block> r, String nom) throws IOException {
		CompoundTag t = NbtIo.readCompressed(chemin(nom), NbtAccounter.create(512L << 20));
		String n = nom.toLowerCase(Locale.ROOT);
		Plan b = new Plan();
		if (n.endsWith(".litematic")) litematic(t, r, b); else if (n.endsWith(".nbt")) structure(t, r, b); else sponge(t, r, b);
		if (b.blocs.isEmpty()) throw new IOException("aucun bloc");
		return t.contains("Mirage") && t.contains("Sol") ? new Plan(b.blocs, b.entites, b.donnees, b.creux, t.getIntOr("Sol", 0)) : b;
	}

	private static void ajouter(List<Bloc> b, int x, int y, int z, BlockState s) throws IOException {
		if (s == null || s.isAir() || s.is(Blocks.STRUCTURE_VOID)) return;
		if (b.size() >= MAX) throw new IOException("plus de " + MAX + " blocs");
		b.add(new Bloc(new BlockPos(x, y, z), s));
	}

	/** Met à jour des données écrites par une version plus ancienne du jeu (noms de blocs, textes des panneaux, équipement). */
	private static CompoundTag corriger(DSL.TypeReference type, CompoundTag t, int version) {
		int actuelle = SharedConstants.getCurrentVersion().dataVersion().version();
		if (version <= 0 || version >= actuelle) return t;
		try { return DataFixers.getDataFixer().update(type, new Dynamic<>(NbtOps.INSTANCE, t), version, actuelle).getValue() instanceof CompoundTag c ? c : t; }
		catch (RuntimeException e) { return t; }
	}

	private static Vec3 position(ListTag l) { return new Vec3(l.getDoubleOr(0, 0), l.getDoubleOr(1, 0), l.getDoubleOr(2, 0)); }

	private static void entite(Plan b, Vec3 p, CompoundTag t, int version) {
		if (t.getStringOr("id", "").equals(ARRIVEE)) b.entites.add(new Entite(p, t));
		else if (b.entites.size() < MAX_ENTITES && Decor.accepte(t.getStringOr("id", ""))) b.entites.add(new Entite(p, corriger(References.ENTITY, t, version)));
	}

	private static void donnee(Plan b, BlockPos p, CompoundTag t, int version) { if (!t.getStringOr("id", "").isEmpty()) b.donnees.add(new Donnee(p, corriger(References.BLOCK_ENTITY, t, version))); }

	private static void sponge(CompoundTag t, HolderLookup<Block> r, Plan b) throws IOException {
		if (t.contains("Schematic")) t = t.getCompoundOrEmpty("Schematic");
		int w = t.getShortOr("Width", (short) 0) & 0xFFFF, l = t.getShortOr("Length", (short) 0) & 0xFFFF, version = t.getIntOr("DataVersion", 0);
		CompoundTag v3 = t.getCompoundOrEmpty("Blocks");
		boolean trois = !v3.isEmpty();
		CompoundTag pal = (trois ? v3 : t).getCompoundOrEmpty("Palette");
		byte[] d = (trois ? v3.getByteArray("Data") : t.getByteArray("BlockData")).orElse(new byte[0]);
		if (w == 0 || l == 0 || d.length == 0) throw new IOException("format .schem non reconnu");
		BlockState[] p = new BlockState[pal.keySet().stream().mapToInt(k -> pal.getIntOr(k, 0)).max().orElse(0) + 1];
		for (String k : pal.keySet()) p[pal.getIntOr(k, 0)] = etat(r, k, version);
		for (int i = 0, n = 0; i < d.length; n++) {
			int v = 0, s = 0;
			do { v |= (d[i] & 127) << s; s += 7; } while (i < d.length && (d[i++] & 128) != 0 && i < d.length);
			if (v < p.length) { if (p[v] != null && p[v].is(Blocks.CAVE_AIR)) b.creux.add(new BlockPos(n % w, n / (w * l), n / w % l)); else ajouter(b.blocs, n % w, n / (w * l), n / w % l, p[v]); }
		}
		ListTag es = t.getListOrEmpty("Entities"), bs = (trois ? v3 : t).getListOrEmpty("BlockEntities");
		int[] o = t.getIntArray("Offset").orElse(new int[]{0, 0, 0});
		for (int i = 0; i < es.size(); i++) {
			CompoundTag e = es.getCompoundOrEmpty(i), q = e.contains("Data") ? e.getCompoundOrEmpty("Data").copy() : e.copy();
			q.putString("id", e.getStringOr("Id", q.getStringOr("id", "")));
			Vec3 v = position(e.getListOrEmpty("Pos"));
			// WorldEdit écrit les entités relativement à l'origine du copier ; les nôtres partent du coin.
			entite(b, trois || o.length < 3 || t.contains("Mirage") ? v : v.subtract(o[0], o[1], o[2]), q, version);
		}
		for (int i = 0; i < bs.size(); i++) {
			CompoundTag e = bs.getCompoundOrEmpty(i), q = e.contains("Data") ? e.getCompoundOrEmpty("Data").copy() : e.copy();
			int[] v = e.getIntArray("Pos").orElse(new int[0]);
			q.putString("id", e.getStringOr("Id", q.getStringOr("id", "")));
			if (v.length == 3) donnee(b, new BlockPos(v[0], v[1], v[2]), q, version);
		}
	}

	/** « minecraft:chain[axis=y] » → état de bloc, en passant par les anciens noms si besoin. */
	private static BlockState etat(HolderLookup<Block> r, String s, int version) {
		try { return BlockStateParser.parseForBlock(r, s, false).blockState(); }
		catch (CommandSyntaxException e) {
			CompoundTag t = new CompoundTag(), q = new CompoundTag();
			int i = s.indexOf('[');
			t.putString("Name", i < 0 ? s : s.substring(0, i));
			if (i > 0) for (String x : s.substring(i + 1, s.length() - 1).split(",")) { String[] kv = x.split("=", 2); if (kv.length == 2) q.putString(kv[0].trim(), kv[1].trim()); }
			if (!q.isEmpty()) t.put("Properties", q);
			return NbtUtils.readBlockState(r, corriger(References.BLOCK_STATE, t, version));
		}
	}

	private static BlockState[] palette(ListTag l, HolderLookup<Block> r, int version) {
		BlockState[] p = new BlockState[l.size()];
		for (int i = 0; i < p.length; i++) p[i] = NbtUtils.readBlockState(r, corriger(References.BLOCK_STATE, l.getCompoundOrEmpty(i), version));
		return p;
	}

	private static void structure(CompoundTag t, HolderLookup<Block> r, Plan b) throws IOException {
		int version = t.getIntOr("DataVersion", 0);
		ListTag bl = t.getListOrEmpty("blocks"), es = t.getListOrEmpty("entities");
		BlockState[] p = palette(t.getListOrEmpty("palette"), r, version);
		for (int i = 0; i < bl.size(); i++) {
			CompoundTag c = bl.getCompoundOrEmpty(i);
			ListTag o = c.getListOrEmpty("pos");
			int s = c.getIntOr("state", -1), x = o.getIntOr(0, 0), y = o.getIntOr(1, 0), z = o.getIntOr(2, 0);
			if (s >= 0 && s < p.length) ajouter(b.blocs, x, y, z, p[s]);
			if (c.contains("nbt")) donnee(b, new BlockPos(x, y, z), c.getCompoundOrEmpty("nbt").copy(), version);
		}
		for (int i = 0; i < es.size(); i++) { CompoundTag e = es.getCompoundOrEmpty(i); entite(b, position(e.getListOrEmpty("pos")), e.getCompoundOrEmpty("nbt").copy(), version); }
	}

	private static void litematic(CompoundTag t, HolderLookup<Block> r, Plan b) throws IOException {
		CompoundTag regions = t.getCompoundOrEmpty("Regions");
		int version = t.getIntOr("MinecraftDataVersion", 0);
		for (String nom : regions.keySet()) {
			CompoundTag g = regions.getCompoundOrEmpty(nom), pos = g.getCompoundOrEmpty("Position"), dim = g.getCompoundOrEmpty("Size");
			int sx = dim.getIntOr("x", 0), sy = dim.getIntOr("y", 0), sz = dim.getIntOr("z", 0), w = Math.abs(sx), h = Math.abs(sy), l = Math.abs(sz);
			int px = pos.getIntOr("x", 0), py = pos.getIntOr("y", 0), pz = pos.getIntOr("z", 0);
			int ox = px + (sx < 0 ? sx + 1 : 0), oy = py + (sy < 0 ? sy + 1 : 0), oz = pz + (sz < 0 ? sz + 1 : 0);
			BlockState[] p = palette(g.getListOrEmpty("BlockStatePalette"), r, version);
			long[] d = g.getLongArray("BlockStates").orElse(new long[0]);
			int bits = Math.max(2, 32 - Integer.numberOfLeadingZeros(Math.max(0, p.length - 1)));
			long masque = (1L << bits) - 1, total = (long) w * h * l;
			if ((total * bits + 63) / 64 > d.length) throw new IOException("litematic tronqué");
			for (long i = 0; i < total; i++) {
				long bit = i * bits;
				int m = (int) (bit >> 6), s = (int) (bit & 63);
				long v = d[m] >>> s;
				if (s + bits > 64) v |= d[m + 1] << (64 - s);
				int e = (int) (v & masque);
				if (e < p.length) ajouter(b.blocs, ox + (int) (i % w), oy + (int) (i / ((long) w * l)), oz + (int) (i / w % l), p[e]);
			}
			// Litematica : les blocs partent du coin le plus bas, les entités de la position de la région.
			ListTag bs = g.getListOrEmpty("TileEntities"), es = g.getListOrEmpty("Entities");
			for (int i = 0; i < bs.size(); i++) { CompoundTag c = bs.getCompoundOrEmpty(i).copy(); donnee(b, new BlockPos(ox + c.getIntOr("x", 0), oy + c.getIntOr("y", 0), oz + c.getIntOr("z", 0)), c, version); }
			for (int i = 0; i < es.size(); i++) { CompoundTag c = es.getCompoundOrEmpty(i).copy(); entite(b, position(c.getListOrEmpty("Pos")).add(px, py, pz), c, version); }
		}
	}

	// ───────── Enregistrement ─────────

	/** Écrit la base affichée, changements compris, dans un nouveau .schem ; renvoie son nom. */
	public static String enregistrer(ClientLevel l) throws IOException {
		Rotation inverse = tour == Rotation.CLOCKWISE_90 ? Rotation.COUNTERCLOCKWISE_90 : tour == Rotation.COUNTERCLOCKWISE_90 ? Rotation.CLOCKWISE_90 : tour;
		List<Bloc> b = Blocs.construction().stream().map(c -> new Bloc(c.pos.rotate(inverse), c.etat.rotate(inverse))).toList();
		if (b.isEmpty()) throw new IOException("aucune base affichée");
		int x0 = Integer.MAX_VALUE, y0 = x0, z0 = x0, x1 = Integer.MIN_VALUE, y1 = x1, z1 = x1;
		for (Bloc c : b) {
			x0 = Math.min(x0, c.pos.getX()); y0 = Math.min(y0, c.pos.getY()); z0 = Math.min(z0, c.pos.getZ());
			x1 = Math.max(x1, c.pos.getX()); y1 = Math.max(y1, c.pos.getY()); z1 = Math.max(z1, c.pos.getZ());
		}
		int w = x1 - x0 + 1, h = y1 - y0 + 1, p = z1 - z0 + 1;
		Map<String, Integer> pal = new java.util.LinkedHashMap<>();
		pal.put("minecraft:air", 0);
		int[] cases = new int[w * h * p];
		for (Bloc c : b) cases[((c.pos.getY() - y0) * p + c.pos.getZ() - z0) * w + c.pos.getX() - x0] = pal.computeIfAbsent(BlockStateParser.serialize(c.etat), k -> pal.size());
		for (BlockPos q : Blocs.creux()) {
			BlockPos c = q.rotate(inverse);
			int i = ((c.getY() - y0) * p + c.getZ() - z0) * w + c.getX() - x0;
			if (c.getX() >= x0 && c.getX() <= x1 && c.getY() >= y0 && c.getY() <= y1 && c.getZ() >= z0 && c.getZ() <= z1 && cases[i] == 0) cases[i] = pal.computeIfAbsent("minecraft:cave_air", k -> pal.size());
		}
		var d = new java.io.ByteArrayOutputStream(cases.length);
		for (int v : cases) { while (v > 127) { d.write(v & 127 | 128); v >>>= 7; } d.write(v); }
		CompoundTag t = new CompoundTag(), pt = new CompoundTag();
		pal.forEach(pt::putInt);
		t.putInt("Version", 2);
		t.putByte("Mirage", (byte) 1);
		t.putInt("Sol", centre.getY() - 1 - y0);
		t.putInt("DataVersion", SharedConstants.getCurrentVersion().dataVersion().version());
		t.putShort("Width", (short) w); t.putShort("Height", (short) h); t.putShort("Length", (short) p);
		t.putInt("PaletteMax", pal.size());
		t.put("Palette", pt);
		t.putByteArray("BlockData", d.toByteArray());
		ListTag es = new ListTag(), bs = new ListTag();
		for (Entite e : Decor.enregistrer(l, inverse)) {
			CompoundTag c = e.nbt.copy();
			c.putString("Id", c.getStringOr("id", ""));
			c.put("Pos", liste(e.pos.subtract(x0, y0, z0)));
			es.add(c);
		}
		for (Donnee e : Blocs.donnees(l)) {
			CompoundTag c = e.nbt.copy();
			BlockPos q = e.pos.rotate(inverse);
			c.putString("Id", c.getStringOr("id", ""));
			c.putIntArray("Pos", new int[]{q.getX() - x0, q.getY() - y0, q.getZ() - z0});
			bs.add(c);
		}
		t.put("Entities", es);
		t.put("BlockEntities", bs);
		String base = nom.substring(nom.lastIndexOf('/') + 1).replaceAll("(?i)\\.(schem|litematic|nbt)$", "").replaceAll("_perso\\d*$", "") + "_perso", f = base + ".schem";
		for (int i = 2; Files.exists(DOSSIER.resolve(f)); i++) f = base + i + ".schem";
		NbtIo.writeCompressed(t, DOSSIER.resolve(f));
		return f;
	}

	static ListTag liste(Vec3 v) { ListTag l = new ListTag(); l.add(DoubleTag.valueOf(v.x)); l.add(DoubleTag.valueOf(v.y)); l.add(DoubleTag.valueOf(v.z)); return l; }
}

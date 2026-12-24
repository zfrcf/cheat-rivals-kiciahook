package fr.antoine.mirage;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Lecture des .schem (WorldEdit), .litematic (Litematica) et .nbt (bloc de structure). */
public final class Schemas {
	public record Bloc(BlockPos pos, BlockState etat) {}
	public static final int MAX = 400_000;
	public static final Path DOSSIER = FabricLoader.getInstance().getGameDir().resolve("mirage").resolve("schematics");

	private Schemas() {}

	private static final List<String> FOURNIES = new ArrayList<>();

	static void preparerDossier() {
		try (InputStream i = Schemas.class.getResourceAsStream("/schematics/liste.txt")) {
			Files.createDirectories(DOSSIER);
			if (i != null) for (String n : new String(i.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).split("\\R")) if (!n.isBlank()) FOURNIES.add(n.trim() + ".schem");
			for (String n : FOURNIES) try (InputStream f = Schemas.class.getResourceAsStream("/schematics/" + n)) {
				// Les bases fournies suivent la version du mod ; les tiennes ne sont jamais touchées.
				if (f != null) Files.copy(f, DOSSIER.resolve(n), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) { Mirage.LOG.warn("Dossier des schematics inaccessible", e); }
	}

	/** palais_amethyste.schem → Palais amethyste */
	public static String titre(String f) {
		String n = f.replaceAll("\\.(schem|litematic|nbt)$", "").replace('_', ' ');
		String joli = switch (n) {
			case "palais amethyste" -> "Palais d'améthyste";
			case "base gilded" -> "Gilded";
			case "base copper" -> "Copper";
			case "coffre fort" -> "Coffre-fort";
			case "ferme a spawners" -> "Ferme à spawners";
			case "chateau" -> "Château";
			case "temple cerisier" -> "Temple cerisier";
			case "forteresse nether" -> "Forteresse Nether";
			case "citadelle end" -> "Citadelle de l'End";
			case "dome ocean" -> "Dôme océan";
			case "usine cuivre" -> "Usine de cuivre";
			default -> null;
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
		charger(l, fichier, p, tour);
		centre = devant ? p.relative(d, profondeur / 2 + 3) : p;
		return rafraichir(l, true);
	}

	public static boolean posee() { return centre != null; }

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
		java.util.Map<String, Integer> pal = new java.util.LinkedHashMap<>();
		pal.put("minecraft:air", 0);
		int[] cases = new int[w * h * p];
		for (Bloc c : b) cases[((c.pos.getY() - y0) * p + c.pos.getZ() - z0) * w + c.pos.getX() - x0] = pal.computeIfAbsent(BlockStateParser.serialize(c.etat), k -> pal.size());
		var d = new java.io.ByteArrayOutputStream(cases.length);
		for (int v : cases) { while (v > 127) { d.write(v & 127 | 128); v >>>= 7; } d.write(v); }
		CompoundTag t = new CompoundTag(), pt = new CompoundTag();
		pal.forEach(pt::putInt);
		t.putInt("Version", 2);
		t.putInt("DataVersion", net.minecraft.SharedConstants.getCurrentVersion().dataVersion().version());
		t.putShort("Width", (short) w); t.putShort("Height", (short) h); t.putShort("Length", (short) p);
		t.putInt("PaletteMax", pal.size());
		t.put("Palette", pt);
		t.putByteArray("BlockData", d.toByteArray());
		String base = nom.replaceAll("\\.(schem|litematic|nbt)$", "").replaceAll("_perso\\d*$", "") + "_perso", f = base + ".schem";
		for (int i = 2; Files.exists(DOSSIER.resolve(f)); i++) f = base + i + ".schem";
		NbtIo.writeCompressed(t, DOSSIER.resolve(f));
		return f;
	}
	static void oublier() { centre = null; }

	public static void tourner(ClientLevel l) throws IOException { tour = tour.getRotated(Rotation.CLOCKWISE_90); rafraichir(l, true); }
	public static void decaler(ClientLevel l, int dy) throws IOException { centre = centre.above(dy); rafraichir(l, true); }

	private static int rafraichir(ClientLevel l, boolean degager) throws IOException {
		List<Bloc> b = charger(l, nom, centre, tour);
		Blocs.retirerSchema(l);
		Blocs.placer(b, degager);
		return b.size();
	}

	public static List<String> fichiers() {
		try (Stream<Path> s = Files.list(DOSSIER)) {
			return s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".schem") || n.endsWith(".litematic") || n.endsWith(".nbt")).sorted().toList();
		} catch (IOException e) { return List.of(); }
	}

	/** Charge et centre la construction sur {@code base} (sol au niveau des pieds - 1). */
	public static List<Bloc> charger(ClientLevel l, String nom, BlockPos base, Rotation tour) throws IOException {
		CompoundTag t = NbtIo.readCompressed(DOSSIER.resolve(Path.of(nom).getFileName()), NbtAccounter.create(512L << 20));
		HolderLookup<Block> r = l.registryAccess().lookupOrThrow(Registries.BLOCK);
		List<Bloc> b = nom.endsWith(".litematic") ? litematic(t, r) : nom.endsWith(".nbt") ? structure(t, r) : sponge(t, r);
		if (b.isEmpty()) throw new IOException("aucun bloc");
		int za = Integer.MAX_VALUE, zb = Integer.MIN_VALUE;
		for (Bloc c : b) { za = Math.min(za, c.pos.getZ()); zb = Math.max(zb, c.pos.getZ()); }
		profondeur = zb - za + 1;
		if (tour != Rotation.NONE) b.replaceAll(c -> new Bloc(c.pos.rotate(tour), c.etat.rotate(tour)));
		int x0 = Integer.MAX_VALUE, y0 = x0, z0 = x0, x1 = Integer.MIN_VALUE, z1 = x1;
		for (Bloc c : b) {
			x0 = Math.min(x0, c.pos.getX()); x1 = Math.max(x1, c.pos.getX()); y0 = Math.min(y0, c.pos.getY());
			z0 = Math.min(z0, c.pos.getZ()); z1 = Math.max(z1, c.pos.getZ());
		}
		BlockPos d = new BlockPos(base.getX() - (x0 + x1) / 2, base.getY() - 1 - y0, base.getZ() - (z0 + z1) / 2);
		return b.stream().map(c -> new Bloc(c.pos.offset(d), c.etat)).toList();
	}

	private static void ajouter(List<Bloc> b, int x, int y, int z, BlockState s) throws IOException {
		if (s == null || s.isAir() || s.is(Blocks.STRUCTURE_VOID)) return;
		if (b.size() >= MAX) throw new IOException("plus de " + MAX + " blocs");
		b.add(new Bloc(new BlockPos(x, y, z), s));
	}

	private static List<Bloc> sponge(CompoundTag t, HolderLookup<Block> r) throws IOException {
		if (t.contains("Schematic")) t = t.getCompoundOrEmpty("Schematic");
		int w = t.getShortOr("Width", (short) 0) & 0xFFFF, l = t.getShortOr("Length", (short) 0) & 0xFFFF;
		CompoundTag v3 = t.getCompoundOrEmpty("Blocks");
		CompoundTag pal = v3.isEmpty() ? t.getCompoundOrEmpty("Palette") : v3.getCompoundOrEmpty("Palette");
		byte[] d = (v3.isEmpty() ? t.getByteArray("BlockData") : v3.getByteArray("Data")).orElse(new byte[0]);
		if (w == 0 || l == 0 || d.length == 0) throw new IOException("format .schem non reconnu");
		BlockState[] p = new BlockState[pal.keySet().stream().mapToInt(k -> pal.getIntOr(k, 0)).max().orElse(0) + 1];
		for (String k : pal.keySet()) p[pal.getIntOr(k, 0)] = etat(r, k);
		List<Bloc> b = new ArrayList<>();
		for (int i = 0, n = 0; i < d.length; n++) {
			int v = 0, s = 0;
			do { v |= (d[i] & 127) << s; s += 7; } while (i < d.length && (d[i++] & 128) != 0 && i < d.length);
			if (v < p.length) ajouter(b, n % w, n / (w * l), n / w % l, p[v]);
		}
		return b;
	}

	private static BlockState etat(HolderLookup<Block> r, String s) {
		try { return BlockStateParser.parseForBlock(r, s, false).blockState(); }
		catch (CommandSyntaxException e) { return null; }
	}

	private static List<Bloc> structure(CompoundTag t, HolderLookup<Block> r) throws IOException {
		ListTag pal = t.getListOrEmpty("palette"), bl = t.getListOrEmpty("blocks");
		BlockState[] p = palette(pal, r);
		List<Bloc> b = new ArrayList<>();
		for (int i = 0; i < bl.size(); i++) {
			CompoundTag c = bl.getCompoundOrEmpty(i);
			ListTag o = c.getListOrEmpty("pos");
			int s = c.getIntOr("state", -1);
			if (s >= 0 && s < p.length) ajouter(b, o.getIntOr(0, 0), o.getIntOr(1, 0), o.getIntOr(2, 0), p[s]);
		}
		return b;
	}

	private static BlockState[] palette(ListTag l, HolderLookup<Block> r) {
		BlockState[] p = new BlockState[l.size()];
		for (int i = 0; i < p.length; i++) p[i] = NbtUtils.readBlockState(r, l.getCompoundOrEmpty(i));
		return p;
	}

	private static List<Bloc> litematic(CompoundTag t, HolderLookup<Block> r) throws IOException {
		CompoundTag regions = t.getCompoundOrEmpty("Regions");
		List<Bloc> b = new ArrayList<>();
		for (String nom : regions.keySet()) {
			CompoundTag g = regions.getCompoundOrEmpty(nom), pos = g.getCompoundOrEmpty("Position"), dim = g.getCompoundOrEmpty("Size");
			int sx = dim.getIntOr("x", 0), sy = dim.getIntOr("y", 0), sz = dim.getIntOr("z", 0), w = Math.abs(sx), h = Math.abs(sy), l = Math.abs(sz);
			int ox = pos.getIntOr("x", 0) + (sx < 0 ? sx + 1 : 0), oy = pos.getIntOr("y", 0) + (sy < 0 ? sy + 1 : 0), oz = pos.getIntOr("z", 0) + (sz < 0 ? sz + 1 : 0);
			BlockState[] p = palette(g.getListOrEmpty("BlockStatePalette"), r);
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
				if (e < p.length) ajouter(b, ox + (int) (i % w), oy + (int) (i / ((long) w * l)), oz + (int) (i / w % l), p[e]);
			}
		}
		return b;
	}
}

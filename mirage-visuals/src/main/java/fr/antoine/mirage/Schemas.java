package fr.antoine.mirage;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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

	static void preparerDossier() {
		try {
			Files.createDirectories(DOSSIER);
			Path p = DOSSIER.resolve("palais_amethyste.schem");
			if (!Files.exists(p)) try (InputStream i = Schemas.class.getResourceAsStream("/schematics/palais_amethyste.schem")) { if (i != null) Files.copy(i, p); }
		} catch (IOException e) { Mirage.LOG.warn("Dossier des schematics inaccessible", e); }
	}

	public static List<String> fichiers() {
		try (Stream<Path> s = Files.list(DOSSIER)) {
			return s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".schem") || n.endsWith(".litematic") || n.endsWith(".nbt")).sorted().toList();
		} catch (IOException e) { return List.of(); }
	}

	/** Charge et centre la construction sur {@code base} (sol au niveau des pieds - 1). */
	public static List<Bloc> charger(ClientLevel l, String nom, BlockPos base) throws IOException {
		CompoundTag t = NbtIo.readCompressed(DOSSIER.resolve(Path.of(nom).getFileName()), NbtAccounter.create(512L << 20));
		HolderLookup<Block> r = l.registryAccess().lookupOrThrow(Registries.BLOCK);
		List<Bloc> b = nom.endsWith(".litematic") ? litematic(t, r) : nom.endsWith(".nbt") ? structure(t, r) : sponge(t, r);
		if (b.isEmpty()) throw new IOException("aucun bloc");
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

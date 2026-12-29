package fr.antoine.mirage;

import fr.antoine.mirage.gui.FauxCoffre;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/** Coffres, barils et portes de la fausse base : ils s'ouvrent, mais rien n'existe ailleurs que sur cet écran. */
public final class Coffres {
	private static final Map<Long, SimpleContainer> contenus = new HashMap<>();

	private Coffres() {}

	/** Rangements posés à la main : ils commencent vides. */
	private static final java.util.Set<Long> neufs = new java.util.HashSet<>();

	/** Objets trouvés dans le fichier de la construction. */
	private static final Map<Long, NonNullList<ItemStack>> fichier = new HashMap<>();
	static void duFichier(BlockPos p, NonNullList<ItemStack> l) { if (l.stream().anyMatch(x -> !x.isEmpty())) fichier.put(p.asLong(), l); }

	/** « Coffres pleins » a changé : les contenus sont refaits, ceux du fichier restent. */
	public static void refaire() { contenus.clear(); ender = null; }
	public static void oublier() { contenus.clear(); neufs.clear(); fichier.clear(); }
	static void neuf(BlockPos p) { neufs.add(p.asLong()); }

	/** Un rangement cassé perd son contenu ; l'autre moitié d'un coffre double devient un coffre simple, vide lui aussi. */
	static void casse(ClientLevel l, BlockPos p, BlockState s) {
		if (!rangement(s)) return;
		contenus.remove(p.asLong());
		neufs.remove(p.asLong());
		if (s.getBlock() instanceof ChestBlock && s.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
			BlockPos q = p.relative(ChestBlock.getConnectedDirection(s));
			contenus.remove(q.asLong());
			neuf(q);
		}
	}

	public static boolean rangement(BlockState s) {
		Block b = s.getBlock();
		return b instanceof AbstractChestBlock<?> || b instanceof BarrelBlock || b instanceof ShulkerBoxBlock || b instanceof HopperBlock || b instanceof DispenserBlock;
	}

	/** Clic droit sur un bloc de la fausse base. Renvoie true si quelque chose s'est ouvert. */
	public static boolean utiliser(ClientLevel l, BlockPos p, BlockState s) {
		if (rangement(s)) { ouvrir(l, p.immutable(), s); return true; }
		if (commande(l, p.immutable(), s)) return true;
		if (s.hasProperty(BlockStateProperties.OPEN) && (s.getBlock() instanceof DoorBlock || s.getBlock() instanceof TrapDoorBlock || s.getBlock() instanceof FenceGateBlock)) {
			boolean ouvre = !s.getValue(BlockStateProperties.OPEN);
			Blocs.changer(l, p, s.setValue(BlockStateProperties.OPEN, ouvre));
			if (s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
				BlockPos q = s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? p.above() : p.below();
				BlockState t = l.getBlockState(q);
				if (Blocs.estSchema(q) && t.is(s.getBlock())) Blocs.changer(l, q, t.setValue(BlockStateProperties.OPEN, ouvre));
			}
			son(l, p, ouvre ? SoundEvents.WOODEN_DOOR_OPEN : SoundEvents.WOODEN_DOOR_CLOSE);
			return true;
		}
		return false;
	}

	private static void son(ClientLevel l, BlockPos p, SoundEvent e) { l.playLocalSound(p, e, SoundSource.BLOCKS, .5f, .9f + l.random.nextFloat() * .1f, false); }

	/** Boutons, leviers et blocs musicaux : ils bougent, sonnent, et mettent en route l'auto regear voisin. */
	static boolean commande(ClientLevel l, BlockPos p, BlockState s) {
		var j = Minecraft.getInstance().player;
		Block b = s.getBlock();
		if (b instanceof NoteBlock) {
			int note = s.getValue(NoteBlock.NOTE);
			l.playLocalSound(p, s.getValue(NoteBlock.INSTRUMENT).getSoundEvent().value(), SoundSource.RECORDS, 3, NoteBlock.getPitchFromNote(note), false);
			l.addParticle(ParticleTypes.NOTE, p.getX() + .5, p.getY() + 1.2, p.getZ() + .5, note / 24.0, 0, 0);
			Regear.declencher(l, j, p);
			return true;
		}
		if (b instanceof ButtonBlock) {
			if (s.getValue(ButtonBlock.POWERED)) return true;
			Blocs.changer(l, p, s.setValue(ButtonBlock.POWERED, true));
			l.playLocalSound(p, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, .5f, .8f, false);
			Simulation.dans(20, () -> { if (Blocs.estSchema(p) && l.getBlockState(p).is(b)) { Blocs.changer(l, p, l.getBlockState(p).setValue(ButtonBlock.POWERED, false)); l.playLocalSound(p, SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS, .5f, .8f, false); } });
			Regear.declencher(l, j, p);
			return true;
		}
		if (b instanceof LeverBlock) {
			boolean mis = !s.getValue(LeverBlock.POWERED);
			Blocs.changer(l, p, s.setValue(LeverBlock.POWERED, mis));
			l.playLocalSound(p, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, .3f, mis ? .6f : .5f, false);
			if (!Regear.declencher(l, j, p)) for (BlockPos q : BlockPos.betweenClosed(p.offset(-14, -8, -14), p.offset(14, 12, 14))) {
				BlockState t = l.getBlockState(q);
				if ((t.is(Blocks.REDSTONE_LAMP) || t.getBlock() instanceof CopperBulbBlock) && t.getValue(BlockStateProperties.LIT) != mis && Blocs.estSchema(q)) Blocs.changer(l, q.immutable(), t.setValue(BlockStateProperties.LIT, mis));
			}
			return true;
		}
		return false;
	}

	private static BlockPos moitie(ClientLevel l, BlockPos p, BlockState s) {
		if (!(s.getBlock() instanceof ChestBlock) || s.getValue(ChestBlock.TYPE) == ChestType.SINGLE) return null;
		BlockPos q = p.relative(ChestBlock.getConnectedDirection(s));
		BlockState t = l.getBlockState(q);
		return t.is(s.getBlock()) && t.getValue(ChestBlock.TYPE) == s.getValue(ChestBlock.TYPE).getOpposite() ? q : null;
	}

	/** Tous les coffres de l'Ender ouvrent le même contenu, comme les vrais ; il survit au retrait de la base. */
	private static SimpleContainer ender;

	private static SimpleContainer ender() {
		if (ender != null) return ender;
		ender = new SimpleContainer(27);
		if (!Cfg.c.coffresPleins) return ender;
		ItemStack[] l = {
			Kits.shulker(Items.BLACK_SHULKER_BOX), Kits.shulker(Items.BLUE_SHULKER_BOX), Kits.shulker(Items.GREEN_SHULKER_BOX), Kits.boite(Items.LIGHT_BLUE_SHULKER_BOX, n(Items.DIAMOND_BLOCK)), Kits.boite(Items.PINK_SHULKER_BOX, n(Items.TOTEM_OF_UNDYING)),
			Kits.boite(Items.PURPLE_SHULKER_BOX, n(Items.SPAWNER)), Kits.boite(Items.RED_SHULKER_BOX, n(Items.END_CRYSTAL)), Kits.boite(Items.WHITE_SHULKER_BOX, n(Items.NETHERITE_BLOCK)), Kits.boite(Items.ORANGE_SHULKER_BOX, Kits.elytres()),
			Kits.shulker(Items.SHULKER_BOX), Kits.shulker(Items.SHULKER_BOX), Kits.boite(Items.SHULKER_BOX, n(Items.ANCIENT_DEBRIS)), Kits.boite(Items.SHULKER_BOX, n(Items.EXPERIENCE_BOTTLE)), Kits.boite(Items.SHULKER_BOX, n(Items.GOLDEN_APPLE)),
			new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 27), new ItemStack(Items.NETHERITE_INGOT, 41), Kits.masse(), Kits.pioche()};
		for (int i = 0; i < l.length; i++) ender.setItem(i, l[i]);
		return ender;
	}

	private static SimpleContainer contenu(ClientLevel l, BlockPos p, BlockState s, BlockPos autre) {
		if (s.getBlock() instanceof EnderChestBlock) return ender();
		BlockPos cle = autre != null && autre.asLong() < p.asLong() ? autre : p;
		boolean petit = s.getBlock() instanceof HopperBlock || s.getBlock() instanceof DispenserBlock;
		int taille = petit ? 9 : autre != null ? 54 : 27;
		SimpleContainer c = contenus.get(cle.asLong());
		// Deux coffres simples réunis à la main : on garde ce que contenait le premier.
		if (c != null && c.getContainerSize() != taille) {
			SimpleContainer grand = new SimpleContainer(taille);
			for (int i = 0; i < Math.min(taille, c.getContainerSize()); i++) grand.setItem(i, c.getItem(i));
			contenus.put(cle.asLong(), c = grand);
		}
		if (c != null) return c;
		NonNullList<ItemStack> a = fichier.get(p.asLong()), b = autre == null ? null : fichier.get(autre.asLong());
		if (neufs.contains(p.asLong()) || autre != null && neufs.contains(autre.asLong())) c = new SimpleContainer(taille);
		else if (a != null || b != null) {
			c = new SimpleContainer(taille);
			// La moitié droite d'un coffre double occupe les trois rangées du haut.
			boolean droite = autre == null || s.getValue(ChestBlock.TYPE) == ChestType.RIGHT;
			for (int i = 0; i < Math.min(27, taille); i++) {
				if (a != null) c.setItem((droite ? 0 : 27) + i, a.get(i).copy());
				if (b != null) c.setItem((droite ? 27 : 0) + i, b.get(i).copy());
			}
		} else c = !Cfg.c.coffresPleins ? new SimpleContainer(taille) : Decor.vitrine(p, autre) instanceof ItemStack v && !v.isEmpty() ? selon(v, taille, new Random(cle.asLong())) : Regear.station(l, p) ? reserve(l, p, autre, taille, cle) : remplir(taille, new Random(cle.asLong() * 31 + 7));
		contenus.put(cle.asLong(), c);
		return c;
	}

	private static void ouvrir(ClientLevel l, BlockPos p, BlockState s) {
		BlockPos voisin = moitie(l, p, s);
		SimpleContainer c = contenu(l, p, s, voisin);
		couvercle(l, p, voisin, true);
		Minecraft.getInstance().setScreen(FauxCoffre.rangement(c, s.getBlock().getName(), voisin != null, () -> { if (Minecraft.getInstance().level == l) couvercle(l, p, voisin, false); }));
	}

	/** Sert un objet du kit depuis un coffre de la station : ce qui sort est vraiment retiré du stock. */
	static void prelever(BlockPos centre, int rayon, ItemStack p) {
		for (Map.Entry<Long, SimpleContainer> e : contenus.entrySet()) {
			if (BlockPos.of(e.getKey()).distManhattan(centre) > rayon * 2) continue;
			SimpleContainer c = e.getValue();
			for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).is(p.getItem())) { c.removeItem(i, p.getCount()); return; }
		}
	}

	private static void couvercle(ClientLevel l, BlockPos p, BlockPos q, boolean ouvert) {
		BlockState s = l.getBlockState(p);
		Block b = s.getBlock();
		for (BlockPos x : q == null ? new BlockPos[]{p} : new BlockPos[]{p, q}) {
			BlockEntity e = l.getBlockEntity(x);
			if (e != null && (b instanceof AbstractChestBlock<?> || b instanceof ShulkerBoxBlock)) e.triggerEvent(1, ouvert ? 1 : 0);
		}
		if (b instanceof BarrelBlock && Blocs.estSchema(p)) Blocs.changer(l, p, s.setValue(BlockStateProperties.OPEN, ouvert));
		if (b instanceof HopperBlock || b instanceof DispenserBlock) return;
		son(l, p, b instanceof BarrelBlock ? (ouvert ? SoundEvents.BARREL_OPEN : SoundEvents.BARREL_CLOSE)
			: b instanceof ShulkerBoxBlock ? (ouvert ? SoundEvents.SHULKER_BOX_OPEN : SoundEvents.SHULKER_BOX_CLOSE)
			: b instanceof EnderChestBlock ? (ouvert ? SoundEvents.ENDER_CHEST_OPEN : SoundEvents.ENDER_CHEST_CLOSE)
			: ouvert ? SoundEvents.CHEST_OPEN : SoundEvents.CHEST_CLOSE);
	}

	// ───────── Contenu inventé ─────────

	private static ItemStack n(Item i) { ItemStack p = new ItemStack(i); p.setCount(p.getMaxStackSize()); return p; }

	/** Ce que l'on range près d'une station : le panneau voisin décide, sinon le hasard. */
	private static SimpleContainer reserve(ClientLevel l, BlockPos p, BlockPos autre, int taille, BlockPos cle) {
		String s = panneau(l, p) + " " + (autre == null ? "" : panneau(l, autre));
		Random r = new Random(cle.asLong() * 17 + 3);
		ItemStack x = s.contains("helmet") || s.contains("casque") ? Kits.casque() : s.contains("plastron") || s.contains("chestpl") ? Kits.plastron() : s.contains("legg") || s.contains("jamb") ? Kits.jambieres()
			: s.contains("boot") || s.contains("botte") ? Kits.bottes() : s.contains("totem") ? n(Items.TOTEM_OF_UNDYING) : s.contains("hotbar") || s.contains("barre") ? Kits.shulker(Items.RED_SHULKER_BOX)
			: s.contains("invent") ? Kits.shulker(Items.PURPLE_SHULKER_BOX) : switch (r.nextInt(11)) {
				case 0 -> Kits.casque(); case 1 -> Kits.plastron(); case 2 -> Kits.jambieres(); case 3 -> Kits.bottes(); case 4 -> n(Items.TOTEM_OF_UNDYING); case 5 -> n(Items.END_CRYSTAL);
				case 6 -> n(Items.OBSIDIAN); case 7 -> n(Items.EXPERIENCE_BOTTLE); case 8 -> n(Items.GOLDEN_APPLE); case 9 -> Kits.shulker(Items.RED_SHULKER_BOX); default -> Kits.shulker(Items.PURPLE_SHULKER_BOX);
			};
		SimpleContainer c = new SimpleContainer(taille);
		int plein = taille - r.nextInt(Math.max(1, taille / 5));
		for (int i = 0; i < plein; i++) c.setItem(i, x.copy());
		return c;
	}

	/** Texte des panneaux collés à ce bloc, en minuscules. */
	private static String panneau(ClientLevel l, BlockPos p) {
		StringBuilder b = new StringBuilder();
		for (Direction d : Direction.values()) if (l.getBlockEntity(p.relative(d)) instanceof SignBlockEntity s) for (var t : s.getFrontText().getMessages(false)) b.append(' ').append(t.getString().toLowerCase(java.util.Locale.ROOT));
		return b.toString();
	}

	/** Chaque coffre a un thème ; le même coffre garde le même contenu. Comme dans un vrai stash, on y range surtout une seule chose. */
	private static ItemStack[] theme(Random r) {
		return switch (r.nextInt(18)) {
			case 0 -> new ItemStack[]{n(Items.NETHERITE_INGOT)};
			case 1 -> new ItemStack[]{n(Items.NETHERITE_BLOCK)};
			case 2 -> new ItemStack[]{n(Items.DIAMOND_BLOCK), n(Items.DIAMOND_BLOCK), n(Items.EMERALD_BLOCK)};
			case 3 -> new ItemStack[]{Kits.elytres()};
			case 4 -> new ItemStack[]{n(Items.SPAWNER)};
			case 5 -> new ItemStack[]{n(Items.TOTEM_OF_UNDYING)};
			case 6 -> new ItemStack[]{n(Items.END_CRYSTAL)};
			case 7 -> new ItemStack[]{n(Items.GOLDEN_APPLE), n(Items.GOLDEN_APPLE), n(Items.ENCHANTED_GOLDEN_APPLE)};
			case 8 -> new ItemStack[]{n(Items.EXPERIENCE_BOTTLE)};
			case 9 -> new ItemStack[]{Kits.casque(), Kits.plastron(), Kits.jambieres(), Kits.bottes()};
			case 10 -> new ItemStack[]{Kits.epee(), Kits.pioche(), Kits.hache(), Kits.masse()};
			case 11 -> new ItemStack[]{Kits.shulker(Items.PURPLE_SHULKER_BOX)};
			case 12 -> new ItemStack[]{Kits.shulker(Items.RED_SHULKER_BOX), Kits.shulker(Items.BLACK_SHULKER_BOX)};
			case 13 -> new ItemStack[]{n(Items.OBSIDIAN), n(Items.OBSIDIAN), n(Items.RESPAWN_ANCHOR), n(Items.GLOWSTONE)};
			case 14 -> new ItemStack[]{n(Items.BONE), n(Items.ARROW)};
			case 15 -> new ItemStack[]{n(Items.ANCIENT_DEBRIS)};
			case 16 -> new ItemStack[]{n(Items.BEACON), n(Items.NETHER_STAR), n(Items.WITHER_SKELETON_SKULL), n(Items.DRAGON_HEAD)};
			default -> new ItemStack[]{n(Items.ENDER_PEARL)};
		};
	}

	/** Le cadre accroché au coffre annonce ce qu'il y a dedans. */
	private static SimpleContainer selon(ItemStack v, int n, Random r) {
		SimpleContainer c = new SimpleContainer(n);
		int plein = n - r.nextInt(n / 4 + 1);
		ItemStack p = v.is(net.minecraft.tags.ItemTags.SHULKER_BOXES) && !v.has(net.minecraft.core.component.DataComponents.CONTAINER) ? Kits.shulker(v.getItem()) : v;
		for (int i = 0; i < plein; i++) c.setItem(i, p.copyWithCount(p.getMaxStackSize()));
		if (p.getMaxStackSize() > 1) c.getItem(plein - 1).setCount(1 + r.nextInt(p.getMaxStackSize()));
		return c;
	}

	private static SimpleContainer remplir(int n, Random r) {
		SimpleContainer c = new SimpleContainer(n);
		ItemStack[] t = theme(r);
		int plein = r.nextInt(3) == 0 ? n / 2 + r.nextInt(n / 2 + 1) : n;
		// Une rangée par sorte d'objet, la dernière pile entamée.
		for (int i = 0; i < plein; i++) c.setItem(i, t[i / 9 % t.length].copy());
		if (plein > 0 && t[0].getMaxStackSize() > 1) c.getItem(plein - 1).setCount(1 + r.nextInt(c.getItem(plein - 1).getMaxStackSize()));
		return c;
	}
}

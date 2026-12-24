package fr.antoine.mirage;

import fr.antoine.mirage.gui.FauxCoffre;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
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

	public static void oublier() { contenus.clear(); neufs.clear(); }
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

	private static void ouvrir(ClientLevel l, BlockPos p, BlockState s) {
		BlockPos autre = null;
		if (s.getBlock() instanceof ChestBlock && s.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
			BlockPos q = p.relative(ChestBlock.getConnectedDirection(s));
			BlockState t = l.getBlockState(q);
			if (t.is(s.getBlock()) && t.getValue(ChestBlock.TYPE) == s.getValue(ChestBlock.TYPE).getOpposite()) autre = q;
		}
		BlockPos cle = autre != null && autre.asLong() < p.asLong() ? autre : p, voisin = autre;
		boolean petit = s.getBlock() instanceof HopperBlock || s.getBlock() instanceof DispenserBlock;
		int taille = petit ? 9 : autre != null ? 54 : 27;
		SimpleContainer c = contenus.get(cle.asLong());
		// Deux coffres simples réunis à la main : on garde ce que contenait le premier.
		if (c != null && c.getContainerSize() != taille) {
			SimpleContainer grand = new SimpleContainer(taille);
			for (int i = 0; i < Math.min(taille, c.getContainerSize()); i++) grand.setItem(i, c.getItem(i));
			contenus.put(cle.asLong(), c = grand);
		}
		if (c == null) {
			boolean vide = neufs.contains(p.asLong()) || autre != null && neufs.contains(autre.asLong());
			contenus.put(cle.asLong(), c = vide ? new SimpleContainer(taille) : remplir(taille, new Random(cle.asLong() * 31 + 7)));
		}
		couvercle(l, p, voisin, true);
		Minecraft.getInstance().setScreen(FauxCoffre.rangement(c, s.getBlock().getName(), autre != null, () -> { if (Minecraft.getInstance().level == l) couvercle(l, p, voisin, false); }));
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

	/** Chaque coffre a un thème ; le même coffre garde le même contenu. */
	private static final Item[][] THEMES = {
		{Items.NETHERITE_INGOT, Items.NETHERITE_BLOCK, Items.ANCIENT_DEBRIS, Items.NETHERITE_SCRAP},
		{Items.DIAMOND_BLOCK, Items.DIAMOND, Items.EMERALD_BLOCK, Items.GOLD_BLOCK},
		{Items.ELYTRA, Items.SHULKER_SHELL, Items.FIREWORK_ROCKET, Items.DRAGON_BREATH},
		{Items.SPAWNER},
		{Items.ENCHANTED_GOLDEN_APPLE, Items.GOLDEN_APPLE, Items.TOTEM_OF_UNDYING, Items.EXPERIENCE_BOTTLE},
		{Items.PURPLE_SHULKER_BOX, Items.BLACK_SHULKER_BOX, Items.WHITE_SHULKER_BOX, Items.RED_SHULKER_BOX, Items.LIGHT_BLUE_SHULKER_BOX},
		{Items.END_CRYSTAL, Items.OBSIDIAN, Items.RESPAWN_ANCHOR, Items.GLOWSTONE, Items.ENDER_PEARL},
		{Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS, Items.NETHERITE_SWORD, Items.NETHERITE_PICKAXE, Items.MACE},
		{Items.BONE, Items.ARROW, Items.BONE_BLOCK},
		{Items.BEACON, Items.NETHER_STAR, Items.WITHER_SKELETON_SKULL, Items.DRAGON_HEAD}};

	private static SimpleContainer remplir(int n, Random r) {
		SimpleContainer c = new SimpleContainer(n);
		if (!Cfg.c.coffresPleins) return c;
		Item[] t = THEMES[r.nextInt(THEMES.length)];
		double plein = .7 + r.nextDouble() * .3;
		for (int i = 0; i < n; i++) if (r.nextDouble() < plein) {
			ItemStack p = new ItemStack(t[r.nextInt(t.length)]);
			p.setCount(r.nextInt(5) == 0 ? 1 + r.nextInt(p.getMaxStackSize()) : p.getMaxStackSize());
			c.setItem(i, p);
		}
		return c;
	}
}

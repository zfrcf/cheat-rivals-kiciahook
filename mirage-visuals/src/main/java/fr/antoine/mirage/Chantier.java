package fr.antoine.mirage;

import fr.antoine.mirage.gui.FauxCoffre;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;

/** Poser et casser des blocs dans la fausse base. Rien n'est envoyé au serveur, aucun vrai objet n'est utilisé. */
public final class Chantier {
	private static BlockPos cible;
	private static float progres;
	private static int coups, attente;

	private Chantier() {}

	/** Le clic vise la fausse base, ou le joueur s'y promène : tout se passe sur cet écran. */
	public static boolean local(BlockPos p) { return Blocs.estSchema(p) || Corps.decale() && Blocs.pile(p) == null; }

	private static ItemStack enMain(LocalPlayer j) { return Fantomes.voir(j.getInventory().getSelectedSlot(), j.getMainHandItem()); }

	private static void son(ClientLevel l, BlockPos p, SoundEvent e, SoundType t, float volume, float ton) { l.playLocalSound(p, e, SoundSource.BLOCKS, volume, t.getPitch() * ton, false); }

	// ───────── Clic droit ─────────

	static InteractionResult clic(LocalPlayer j, InteractionHand m, BlockHitResult h) {
		if (m == InteractionHand.OFF_HAND) return InteractionResult.PASS;
		ClientLevel l = Minecraft.getInstance().level;
		BlockPos p = h.getBlockPos();
		ItemStack vu = enMain(j);
		Blocs.Pile pile = Blocs.pileBase(l, p);
		if (pile != null) {
			if (!empiler(j, l, p, pile, vu)) Minecraft.getInstance().setScreen(FauxCoffre.spawners(p.immutable(), pile));
			return InteractionResult.SUCCESS;
		}
		if (!j.isShiftKeyDown() && Blocs.estSchema(p) && (Coffres.utiliser(l, p, l.getBlockState(p)) || Gestes.utiliser(j, l, h, l.getBlockState(p), vu))) return InteractionResult.SUCCESS;
		ItemStack montre = Apparences.montrer(vu);
		return !vu.isEmpty() && montre.getItem() instanceof BlockItem b && poser(j, l, m, h, montre, b) ? InteractionResult.SUCCESS : InteractionResult.PASS;
	}

	/** Ajoute les spawners tenus en main à une pile. */
	static boolean empiler(LocalPlayer j, ClientLevel l, BlockPos p, Blocs.Pile pile, ItemStack vu) {
		if (vu.isEmpty() || !Apparences.montrer(vu).is(Items.SPAWNER)) return false;
		int n = j.isShiftKeyDown() ? vu.getCount() : 1;
		pile.produire();
		pile.nombre += n;
		Fantomes.enlever(j.getInventory(), j.getInventory().getSelectedSlot(), n);
		l.playLocalSound(p, SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 1, 1, false);
		j.displayClientMessage(Component.literal("§c" + Texte.t("Spawner ajouté ! Il y en a maintenant " + pile.nombre + " dans la pile.", "You added another spawner! There are now " + pile.nombre + " spawners in this stack.")), true);
		return true;
	}

	private static boolean poser(LocalPlayer j, ClientLevel l, InteractionHand m, BlockHitResult h, ItemStack objet, BlockItem b) {
		BlockPlaceContext c = new BlockPlaceContext(j, m, objet, h);
		if (!c.canPlace()) return false;
		BlockPos p = c.getClickedPos().immutable();
		BlockState s = b.getPlacementState(c);
		if (s == null || !l.isInsideBuildHeight(p.getY()) || Blocs.estParoi(p)) return false;
		BlockPos autre = null;
		BlockState moitie = null;
		if (s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) { autre = p.above(); moitie = s.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER); }
		else if (s.getBlock() instanceof BedBlock) { autre = p.relative(s.getValue(BedBlock.FACING)); moitie = s.setValue(BedBlock.PART, BedPart.HEAD); }
		if (autre != null && (!l.getBlockState(autre).canBeReplaced() || Blocs.estParoi(autre))) return false;
		Blocs.modifier(l, p, s);
		if (autre != null) Blocs.modifier(l, autre, moitie);
		if (s.is(Blocks.SPAWNER)) Blocs.nouvellePile(p, 1);
		if (Coffres.rangement(s)) Coffres.neuf(p);
		voisins(l, p, 0);
		SoundType t = s.getSoundType();
		son(l, p, t.getPlaceSound(), t, (t.getVolume() + 1) / 2, .8f);
		if (!j.getAbilities().instabuild) Fantomes.enlever(j.getInventory(), j.getInventory().getSelectedSlot(), 1);
		if (l.getBlockEntity(p) instanceof net.minecraft.world.level.block.entity.SignBlockEntity e) Gestes.ecrire(j, e);
		return true;
	}

	/** Clôtures, coffres doubles, portes, torches : les voisins fictifs s'adaptent. */
	private static void voisins(ClientLevel l, BlockPos p, int profondeur) {
		for (Direction d : Direction.values()) {
			BlockPos q = p.relative(d);
			if (!Blocs.estSchema(q) || Blocs.estParoi(q)) continue;
			BlockState s = l.getBlockState(q), n = Block.updateFromNeighbourShapes(s, l, q);
			if (n == s || s.isAir()) continue;
			Blocs.modifier(l, q, n);
			if (n.isAir() && profondeur < 16) voisins(l, q, profondeur + 1);
		}
	}

	// ───────── Clic gauche ─────────

	/** Appelé au clic puis à chaque tour tant que le bouton est tenu. */
	public static boolean frapper(BlockPos p) {
		Minecraft mc = Minecraft.getInstance();
		ClientLevel l = mc.level;
		LocalPlayer j = mc.player;
		BlockState s = l.getBlockState(p);
		if (s.isAir() || !Blocs.estSchema(p) || Blocs.estParoi(p)) { arreter(); return false; }
		if (attente > 0) { attente--; return true; }
		// Frapper le bloc musical d'une station la met en route ; accroupi, on peut quand même le casser.
		if (cible == null && !j.isShiftKeyDown() && s.getBlock() instanceof net.minecraft.world.level.block.NoteBlock && Regear.station(l, p)) { Coffres.commande(l, p.immutable(), s); attente = 10; return true; }
		if (!p.equals(cible)) { arreter(); cible = p.immutable(); }
		progres += j.getAbilities().instabuild ? 1 : vitesse(j, l, p, s);
		SoundType t = s.getSoundType();
		if (progres >= 1) {
			BlockPos q = cible;
			arreter();
			casser(j, l, q, s);
			attente = 5;
			return true;
		}
		if (coups++ % 4 == 0) son(l, p, t.getHitSound(), t, (t.getVolume() + 1) / 8, .5f);
		l.destroyBlockProgress(j.getId(), cible, (int) (progres * 10));
		return true;
	}

	public static void arreter() {
		Minecraft mc = Minecraft.getInstance();
		if (cible != null && mc.level != null && mc.player != null) mc.level.destroyBlockProgress(mc.player.getId(), cible, -1);
		cible = null;
		progres = 0;
		coups = 0;
	}

	/** Vitesse de l'outil visible en main ; à mains nues, jamais plus d'une seconde et quart. */
	private static float vitesse(LocalPlayer j, ClientLevel l, BlockPos p, BlockState s) {
		float dur = s.getDestroySpeed(l, p);
		if (dur == 0) return 1;
		ItemStack o = Apparences.montrer(enMain(j));
		boolean bon = !s.requiresCorrectToolForDrops() || o.isCorrectToolForDrops(s);
		return Math.max(.04f, dur < 0 ? 0 : o.getDestroySpeed(s) / dur / (bon ? 30 : 100));
	}

	private static void casser(LocalPlayer j, ClientLevel l, BlockPos p, BlockState s) {
		SoundType t = s.getSoundType();
		l.addDestroyBlockEffect(p, s);
		son(l, p, t.getBreakSound(), t, (t.getVolume() + 1) / 2, .8f);
		int n = 1;
		if (s.is(Blocks.SPAWNER)) { Blocs.Pile pile = Blocs.pileBase(l, p); if (pile != null) n = Math.min(64, pile.nombre); }
		Coffres.casse(l, p, s);
		Decor.blocCasse(j, l, p);
		Blocs.modifier(l, p, Blocks.AIR.defaultBlockState());
		voisins(l, p, 0);
		ItemStack objet = new ItemStack(s.getBlock().asItem(), n);
		if (!objet.isEmpty() && !j.getAbilities().instabuild) Fantomes.ranger(j.getInventory(), objet);
	}

	// ───────── Clic molette ─────────

	/** Met 64 exemplaires visuels du bloc visé dans la main. */
	public static void prelever(BlockPos p) {
		Minecraft mc = Minecraft.getInstance();
		ItemStack o = new ItemStack(mc.level.getBlockState(p).getBlock().asItem());
		if (o.isEmpty()) return;
		Inventory inv = mc.player.getInventory();
		Fantomes.mettre(inv, inv.getSelectedSlot(), o.copyWithCount(o.getMaxStackSize()));
	}
}

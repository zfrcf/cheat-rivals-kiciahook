package fr.antoine.mirage;

import fr.antoine.mirage.gui.FauxCoffre;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;

/** Clic droit sur les faux blocs et pose des faux spawners. */
public final class Interactions {
	private static BlockPos aPoser;
	private static Block bloc;

	private Interactions() {}

	/** Perché sur la fausse base, on ne touche pas au vrai monde. */
	public static boolean loin() { return Corps.loin(Minecraft.getInstance().player); }

	/** Pose une pile de faux spawners devant le joueur, sans objet en main. */
	public static boolean poserPile(LocalPlayer j, int n) {
		ClientLevel l = Minecraft.getInstance().level;
		BlockPos b = BlockPos.containing(j.position().add(j.getLookAngle().multiply(1, 0, 1).normalize().scale(2.5)).add(0, .1, 0));
		for (int dy : new int[]{0, 1, -1, 2, -2}) {
			BlockPos p = b.above(dy);
			if (l.getBlockState(p).canBeReplaced() && !l.getBlockState(p.below()).canBeReplaced() && Blocs.pile(p) == null) {
				Blocs.poserSpawner(l, p, n);
				l.playLocalSound(p, SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 1, 1, false);
				return true;
			}
		}
		return false;
	}

	/** Renvoie un résultat pour intercepter le clic, null pour laisser le jeu faire. */
	public static InteractionResult avant(LocalPlayer j, InteractionHand m, BlockHitResult h) {
		aPoser = null;
		if (Vol.retenir()) return InteractionResult.PASS;
		ClientLevel l = Minecraft.getInstance().level;
		BlockPos p = h.getBlockPos();
		if (Blocs.estSchema(p)) {
			if (m == InteractionHand.MAIN_HAND && !j.isShiftKeyDown() && Coffres.utiliser(l, p, l.getBlockState(p))) return InteractionResult.SUCCESS;
			return InteractionResult.PASS;
		}
		ItemStack main = j.getItemInHand(m);
		boolean skelly = Apparences.estSkelly(main);
		Blocs.Pile pile = Blocs.pile(p);
		if (pile != null) {
			if (m == InteractionHand.OFF_HAND) return InteractionResult.PASS;
			int i = j.getInventory().getSelectedSlot();
			ItemStack vu = Fantomes.voir(i, main);
			if (skelly && !vu.isEmpty()) {
				int n = j.isShiftKeyDown() ? vu.getCount() : 1;
				pile.produire();
				pile.nombre += n;
				Fantomes.enlever(j.getInventory(), i, n);
				l.playLocalSound(p, SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 1, 1, false);
				j.displayClientMessage(Component.literal("§c" + Texte.t("Spawner ajouté ! Il y en a maintenant " + pile.nombre + " dans la pile.", "You added another spawner! There are now " + pile.nombre + " spawners in this stack.")), true);
			} else Minecraft.getInstance().setScreen(FauxCoffre.spawners(p.immutable(), pile));
			return InteractionResult.SUCCESS;
		}
		if (loin()) return InteractionResult.PASS;
		if (skelly && main.getItem() instanceof BlockItem b) {
			if (Fantomes.voir(j.getInventory().getSelectedSlot(), main).isEmpty()) return InteractionResult.PASS;
			BlockPlaceContext c = new BlockPlaceContext(j, m, main, h);
			if (c.canPlace()) { aPoser = c.getClickedPos().immutable(); bloc = b.getBlock(); }
		}
		return null;
	}

	public static void apres(LocalPlayer j, InteractionResult r) {
		BlockPos p = aPoser;
		aPoser = null;
		if (p == null || r == null || !r.consumesAction()) return;
		ClientLevel l = Minecraft.getInstance().level;
		if (l.getBlockState(p).is(bloc)) Blocs.poserSpawner(l, p, 1);
	}
}

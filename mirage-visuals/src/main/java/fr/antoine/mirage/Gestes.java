package fr.antoine.mirage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.HangingSignEditScreen;
import net.minecraft.client.gui.screens.inventory.SignEditScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.ShelfBlock;
import net.minecraft.world.level.block.entity.HangingSignBlockEntity;
import net.minecraft.world.level.block.entity.ShelfBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.OptionalInt;

/** Petits gestes dans la fausse base : bougies, cloches, étagères et panneaux réagissent comme les vrais, sur cet écran seulement. */
final class Gestes {
	private Gestes() {}

	private static void son(ClientLevel l, BlockPos p, SoundEvent e, float volume) { l.playLocalSound(p, e, SoundSource.BLOCKS, volume, .95f + l.random.nextFloat() * .1f, false); }

	/** Clic droit. {@code vu} : l'objet que le joueur voit dans sa main. */
	static boolean utiliser(LocalPlayer j, ClientLevel l, BlockHitResult h, BlockState s, ItemStack vu) {
		BlockPos p = h.getBlockPos().immutable();
		var b = s.getBlock();
		if (b instanceof AbstractCandleBlock) return bougie(j, l, p, s, vu);
		if (b instanceof BellBlock) {
			if (l.getBlockEntity(p) == null) return false;
			l.getBlockEntity(p).triggerEvent(1, (h.getDirection().getAxis().isVertical() ? Direction.NORTH : h.getDirection()).get3DDataValue());
			son(l, p, SoundEvents.BELL_BLOCK, 2);
			return true;
		}
		if (b instanceof ShelfBlock e) return etagere(j, l, p, e.getHitSlot(h, s.getValue(ShelfBlock.FACING)), vu);
		return l.getBlockEntity(p) instanceof SignBlockEntity e && !e.isWaxed() && ecrire(j, e);
	}

	private static boolean bougie(LocalPlayer j, ClientLevel l, BlockPos p, BlockState s, ItemStack vu) {
		boolean allumee = s.getValue(AbstractCandleBlock.LIT);
		if (s.hasProperty(CandleBlock.CANDLES) && vu.is(s.getBlock().asItem())) {
			int n = s.getValue(CandleBlock.CANDLES);
			if (n >= 4) return false;
			Blocs.changer(l, p, s.setValue(CandleBlock.CANDLES, n + 1));
			son(l, p, SoundEvents.CANDLE_PLACE, 1);
			if (!j.getAbilities().instabuild) Fantomes.enlever(j.getInventory(), j.getInventory().getSelectedSlot(), 1);
			return true;
		}
		if (!vu.isEmpty() && !vu.is(Items.FLINT_AND_STEEL) && !vu.is(Items.FIRE_CHARGE) || allumee && !vu.isEmpty()) return false;
		Blocs.changer(l, p, s.setValue(AbstractCandleBlock.LIT, !allumee));
		if (allumee) for (int i = 0; i < 3; i++) l.addParticle(ParticleTypes.SMOKE, p.getX() + .35 + l.random.nextFloat() * .3, p.getY() + .55, p.getZ() + .35 + l.random.nextFloat() * .3, 0, .05, 0);
		son(l, p, allumee ? SoundEvents.CANDLE_EXTINGUISH : SoundEvents.FLINTANDSTEEL_USE, 1);
		return true;
	}

	/** On échange ce qu'on tient avec l'objet visé sur l'étagère. */
	private static boolean etagere(LocalPlayer j, ClientLevel l, BlockPos p, OptionalInt place, ItemStack vu) {
		if (place.isEmpty() || !(l.getBlockEntity(p) instanceof ShelfBlockEntity e)) return false;
		ItemStack pris = e.getItems().get(place.getAsInt()).copy();
		if (pris.isEmpty() && vu.isEmpty()) return false;
		e.getItems().set(place.getAsInt(), Apparences.montrer(vu).copy());
		Fantomes.mettre(j.getInventory(), j.getInventory().getSelectedSlot(), pris);
		son(l, p, vu.isEmpty() ? SoundEvents.SHELF_TAKE_ITEM : pris.isEmpty() ? SoundEvents.SHELF_PLACE_ITEM : SoundEvents.SHELF_SINGLE_SWAP, 1);
		return true;
	}

	/** Ouvre l'éditeur du jeu ; ce qu'on écrit reste ici (voir AbstractSignEditScreenMixin). */
	static boolean ecrire(LocalPlayer j, SignBlockEntity e) {
		boolean avant = e.isFacingFrontText(j);
		Minecraft.getInstance().setScreen(e instanceof HangingSignBlockEntity ? new HangingSignEditScreen(e, avant, false) : new SignEditScreen(e, avant, false));
		return true;
	}
}

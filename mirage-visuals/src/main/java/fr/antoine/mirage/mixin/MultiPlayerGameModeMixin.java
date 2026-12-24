package fr.antoine.mirage.mixin;

import fr.antoine.mirage.Blocs;
import fr.antoine.mirage.Chantier;
import fr.antoine.mirage.Corps;
import fr.antoine.mirage.Decor;
import fr.antoine.mirage.Interactions;
import fr.antoine.mirage.Vol;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
abstract class MultiPlayerGameModeMixin {
	@Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
	private void mirage$avant(LocalPlayer j, InteractionHand m, BlockHitResult h, CallbackInfoReturnable<InteractionResult> cir) {
		InteractionResult r = Interactions.avant(j, m, h);
		if (r != null) cir.setReturnValue(r);
	}

	@Inject(method = "useItemOn", at = @At("RETURN"))
	private void mirage$apres(LocalPlayer j, InteractionHand m, BlockHitResult h, CallbackInfoReturnable<InteractionResult> cir) { Interactions.apres(j, cir.getReturnValue()); }

	@Inject(method = "useItem", at = @At("HEAD"), cancellable = true)
	private void mirage$fusee(Player p, InteractionHand m, CallbackInfoReturnable<InteractionResult> cir) {
		// Le personnage attend à l'entrée : il peut manger, pas lancer de perle ni vider un seau.
		if (Corps.decale() && !Vol.actif() && !p.getItemInHand(m).has(DataComponents.CONSUMABLE)) { cir.setReturnValue(InteractionResult.PASS); return; }
		if (!Vol.actif() || !(p instanceof LocalPlayer j)) return;
		if (j.getItemInHand(m).is(Items.FIREWORK_ROCKET)) { Vol.fusee(j, j.getItemInHand(m)); cir.setReturnValue(InteractionResult.SUCCESS); }
		else if (Vol.retenir()) cir.setReturnValue(InteractionResult.PASS);
	}

	@Inject(method = {"startDestroyBlock", "continueDestroyBlock"}, at = @At("HEAD"), cancellable = true)
	private void mirage$casser(BlockPos p, Direction d, CallbackInfoReturnable<Boolean> cir) {
		if (Vol.retenir()) cir.setReturnValue(false);
		else if (Chantier.local(p)) cir.setReturnValue(Chantier.frapper(p));
		else if (Interactions.loin()) cir.setReturnValue(false);
	}

	@Inject(method = "stopDestroyBlock", at = @At("HEAD"))
	private void mirage$relacher(CallbackInfo ci) { Chantier.arreter(); }

	@Inject(method = "handlePickItemFromBlock", at = @At("HEAD"), cancellable = true)
	private void mirage$molette(BlockPos p, boolean donnees, CallbackInfo ci) {
		if (Vol.retenir()) ci.cancel();
		else if (Chantier.local(p)) { Chantier.prelever(p); ci.cancel(); }
	}

	@Inject(method = "destroyBlock", at = @At("HEAD"))
	private void mirage$detruit(BlockPos p, CallbackInfoReturnable<Boolean> cir) { if (Blocs.pile(p) != null) Blocs.retirer(Minecraft.getInstance().level, p); }

	/** Pendant le vol fantôme, le corps réel est ailleurs : on n'attaque ni n'interagit. */
	@Inject(method = "attack", at = @At("HEAD"), cancellable = true)
	private void mirage$attaque(Player p, Entity e, CallbackInfo ci) { if (Decor.est(e)) { if (p instanceof LocalPlayer j) Decor.frapper(j, e); ci.cancel(); } else if (Vol.retenir() || Interactions.loin()) ci.cancel(); }

	@Inject(method = "interact", at = @At("HEAD"), cancellable = true)
	private void mirage$interagir(Player p, Entity e, InteractionHand m, CallbackInfoReturnable<InteractionResult> cir) {
		if (Decor.est(e)) { if (m == InteractionHand.MAIN_HAND && p instanceof LocalPlayer j) Decor.utiliser(j, e); cir.setReturnValue(InteractionResult.SUCCESS); }
		else if (Vol.retenir() || Interactions.loin()) cir.setReturnValue(InteractionResult.PASS);
	}

	@Inject(method = "handlePickItemFromEntity", at = @At("HEAD"), cancellable = true)
	private void mirage$molette(Entity e, boolean donnees, CallbackInfo ci) { if (Decor.est(e) || Vol.retenir() || Interactions.loin()) ci.cancel(); }

	@Inject(method = "interactAt", at = @At("HEAD"), cancellable = true)
	private void mirage$interagirA(Player p, Entity e, EntityHitResult h, InteractionHand m, CallbackInfoReturnable<InteractionResult> cir) { if (Decor.est(e) || Vol.retenir() || Interactions.loin()) cir.setReturnValue(InteractionResult.PASS); }
}

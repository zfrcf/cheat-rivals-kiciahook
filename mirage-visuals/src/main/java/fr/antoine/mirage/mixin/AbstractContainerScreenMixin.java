package fr.antoine.mirage.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.antoine.mirage.Apparences;
import fr.antoine.mirage.Cfg;
import fr.antoine.mirage.Fantomes;
import fr.antoine.mirage.Texte;
import fr.antoine.mirage.gui.FauxCoffre;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
abstract class AbstractContainerScreenMixin {
	@Unique private static boolean mirage$fantome(Slot s) { return s != null && s.container instanceof Inventory && Fantomes.a(s.getContainerSlot()); }
	@Unique private static ItemStack mirage$voir(Slot s, ItemStack p) { return s.container instanceof Inventory ? Fantomes.voir(s.getContainerSlot(), p) : p; }

	@WrapOperation(method = "renderSlot", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/Slot;getItem()Lnet/minecraft/world/item/ItemStack;", ordinal = 0))
	private ItemStack mirage$case(Slot s, Operation<ItemStack> op) { return mirage$voir(s, op.call(s)); }

	@WrapOperation(method = "renderTooltip", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/Slot;hasItem()Z"))
	private boolean mirage$aObjet(Slot s, Operation<Boolean> op) { return mirage$fantome(s) ? !mirage$voir(s, ItemStack.EMPTY).isEmpty() : op.call(s); }

	@WrapOperation(method = "renderTooltip", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/Slot;getItem()Lnet/minecraft/world/item/ItemStack;"))
	private ItemStack mirage$objet(Slot s, Operation<ItemStack> op) {
		Apparences.survolFaux = mirage$fantome(s) || (Object) this instanceof FauxCoffre f && !(s.container instanceof Inventory) && f.objetFictif(s);
		return mirage$voir(s, op.call(s));
	}

	@Inject(method = "renderTooltip", at = @At("RETURN"))
	private void mirage$finSurvol(CallbackInfo ci) { Apparences.survolFaux = false; }

	/** Cliquer une case surchargée la rend à la réalité, sans rien envoyer au serveur. */
	@Inject(method = "slotClicked", at = @At("HEAD"), cancellable = true)
	private void mirage$clic(Slot s, int i, int b, ClickType t, CallbackInfo ci) {
		if (!((Object) this instanceof FauxCoffre) && mirage$fantome(s)) { Fantomes.retirer(s.getContainerSlot()); ci.cancel(); }
	}

	@WrapOperation(method = "renderLabels", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)V"))
	private void mirage$titre(GuiGraphics g, Font f, Component c, int x, int y, int k, boolean o, Operation<Void> op) {
		op.call(g, f, Cfg.c.commandes ? Texte.remplacer(c, Texte.pseudoReel(), Cfg.c.pseudoCommandes) : c, x, y, k, o);
	}
}

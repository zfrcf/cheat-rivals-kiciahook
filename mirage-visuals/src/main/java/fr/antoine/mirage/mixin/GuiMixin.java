package fr.antoine.mirage.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.antoine.mirage.Apparences;
import fr.antoine.mirage.Cfg;
import fr.antoine.mirage.Fantomes;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
abstract class GuiMixin {
	@WrapOperation(method = "renderItemHotbar", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;getItem(I)Lnet/minecraft/world/item/ItemStack;"))
	private ItemStack mirage$barre(Inventory inv, int i, Operation<ItemStack> op) { return Fantomes.voir(i, op.call(inv, i)); }

	@WrapOperation(method = "renderSelectedItemName", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getHoverName()Lnet/minecraft/network/chat/Component;"))
	private Component mirage$nom(ItemStack p, Operation<Component> op) { return op.call(Apparences.montrer(p)); }

	@WrapOperation(method = "renderSelectedItemName", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getRarity()Lnet/minecraft/world/item/Rarity;"))
	private Rarity mirage$rarete(ItemStack p, Operation<Rarity> op) { return op.call(Apparences.montrer(p)); }

	@Inject(method = "renderScoreboardSidebar", at = @At("HEAD"), cancellable = true)
	private void mirage$tableau(GuiGraphics g, DeltaTracker d, CallbackInfo ci) { if (Cfg.c.stats) ci.cancel(); }
}

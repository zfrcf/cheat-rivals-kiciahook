package fr.antoine.mirage.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.antoine.mirage.Apparences;
import fr.antoine.mirage.Cfg;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import fr.antoine.mirage.Fantomes;
import fr.antoine.mirage.Fondu;
import fr.antoine.mirage.Hud;
import fr.antoine.mirage.Tableau;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
abstract class GuiMixin {
	@WrapOperation(method = "renderItemHotbar", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;getItem(I)Lnet/minecraft/world/item/ItemStack;"))
	private ItemStack mirage$barre(Inventory inv, int i, Operation<ItemStack> op) { return Fantomes.voir(i, op.call(inv, i)); }

	@WrapOperation(method = "renderItemHotbar", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getOffhandItem()Lnet/minecraft/world/item/ItemStack;"))
	private ItemStack mirage$secondaire(Player p, Operation<ItemStack> op) { return p == Minecraft.getInstance().player ? Fantomes.voir(40, op.call(p)) : op.call(p); }

	@WrapOperation(method = "renderArmor", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getArmorValue()I"))
	private static int mirage$armure(Player p, Operation<Integer> op) { return p == Minecraft.getInstance().player ? Fantomes.armure(p, op.call(p)) : op.call(p); }

	@WrapOperation(method = "renderSelectedItemName", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getHoverName()Lnet/minecraft/network/chat/Component;"))
	private Component mirage$nom(ItemStack p, Operation<Component> op) { return op.call(Apparences.montrer(p)); }

	@WrapOperation(method = "renderSelectedItemName", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getRarity()Lnet/minecraft/world/item/Rarity;"))
	private Rarity mirage$rarete(ItemStack p, Operation<Rarity> op) { return op.call(Apparences.montrer(p)); }

	/** Le tableau du serveur garde ses icônes : seules ses valeurs changent. Sans statistique reconnue, le nôtre le remplace. */
	@WrapMethod(method = "displayScoreboardSidebar")
	private void mirage$tableau(GuiGraphics g, Objective o, Operation<Void> op) {
		if (!Cfg.c.stats) { op.call(g, o); return; }
		if (!Hud.tableauServeur(o)) return;
		Tableau.enCours = true;
		try { op.call(g, o); } finally { Tableau.enCours = false; }
	}

	@Inject(method = "render", at = @At("HEAD"))
	private void mirage$fondu(GuiGraphics g, DeltaTracker d, CallbackInfo ci) { Fondu.rendre(g); }
}

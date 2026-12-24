package fr.antoine.mirage.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.antoine.mirage.Apparences;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Screen.class)
abstract class ScreenMixin {
	@WrapOperation(method = "getTooltipFromItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;getTooltipLines(Lnet/minecraft/world/item/Item$TooltipContext;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/TooltipFlag;)Ljava/util/List;"))
	private static List<Component> mirage$infobulle(ItemStack p, net.minecraft.world.item.Item.TooltipContext c, net.minecraft.world.entity.player.Player j, net.minecraft.world.item.TooltipFlag f, Operation<List<Component>> op) {
		return Apparences.infobulle(p, op.call(Apparences.montrer(p), c, j, f));
	}
}

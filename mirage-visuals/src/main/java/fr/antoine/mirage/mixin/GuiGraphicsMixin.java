package fr.antoine.mirage.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import fr.antoine.mirage.Apparences;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(GuiGraphics.class)
abstract class GuiGraphicsMixin {
	@WrapMethod(method = "renderItemDecorations(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;IILjava/lang/String;)V")
	private void mirage$decorations(Font f, ItemStack p, int x, int y, String s, Operation<Void> op) {
		op.call(f, Apparences.montrer(p), x, y, s);
		Apparences.etiquette((GuiGraphics) (Object) this, f, p, x, y);
	}
}

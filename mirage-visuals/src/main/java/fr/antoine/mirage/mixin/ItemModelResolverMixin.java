package fr.antoine.mirage.mixin;

import fr.antoine.mirage.Apparences;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Point unique de rendu des objets : interface, main, sol, cadres. */
@Mixin(ItemModelResolver.class)
abstract class ItemModelResolverMixin {
	@ModifyVariable(method = "updateForTopItem", at = @At("HEAD"), argsOnly = true)
	private ItemStack mirage$montrer(ItemStack p) { return Apparences.montrer(p); }
}

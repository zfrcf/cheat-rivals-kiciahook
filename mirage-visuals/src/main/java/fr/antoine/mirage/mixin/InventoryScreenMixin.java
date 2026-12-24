package fr.antoine.mirage.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(InventoryScreen.class)
abstract class InventoryScreenMixin {
	@ModifyReturnValue(method = "extractRenderState", at = @At("RETURN"))
	private static EntityRenderState mirage$sansEtiquette(EntityRenderState s) { s.nameTag = null; if (s instanceof AvatarRenderState a) a.scoreText = null; return s; }
}

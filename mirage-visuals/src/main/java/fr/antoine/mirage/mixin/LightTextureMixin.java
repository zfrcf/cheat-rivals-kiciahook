package fr.antoine.mirage.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import fr.antoine.mirage.Blocs;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LightTexture.class)
abstract class LightTextureMixin {
	/** Dans la base, une lumière neutre s'ajoute à celle des lampes. */
	@ModifyExpressionValue(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/dimension/DimensionType;ambientLight()F"))
	private float mirage$clarte(float v) { return Math.max(v, Blocs.clarte()); }
}

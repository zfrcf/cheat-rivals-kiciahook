package fr.antoine.mirage.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import fr.antoine.mirage.Blocs;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.level.material.FogType;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FogRenderer.class)
abstract class FogRendererMixin {
	/** Le fond de l'image est noir dans la base ; sous l'eau d'un bassin, la couleur reste celle du jeu. */
	@ModifyExpressionValue(method = "setupFog", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/fog/FogRenderer;computeFogColor(Lnet/minecraft/client/Camera;FLnet/minecraft/client/multiplayer/ClientLevel;IF)Lorg/joml/Vector4f;"))
	private Vector4f mirage$fond(Vector4f v, @Local(argsOnly = true) Camera c) { return Blocs.enferme() && c.getFluidInCamera() == FogType.NONE ? new Vector4f(0, 0, 0, 1) : v; }
}

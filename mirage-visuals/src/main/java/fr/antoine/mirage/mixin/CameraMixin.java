package fr.antoine.mirage.mixin;

import fr.antoine.mirage.Blocs;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Camera.class)
abstract class CameraMixin {
	/** Vue F5 dans la fausse base : la caméra recule à mesure que les murs montent, puis revient avec eux. */
	@ModifyVariable(method = "getMaxZoom", at = @At("HEAD"), argsOnly = true)
	private float mirage$recul(float d) { return Blocs.recul(d); }
}

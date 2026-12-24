package fr.antoine.mirage.mixin;

import fr.antoine.mirage.Blocs;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
abstract class LevelRendererMixin {
	/** Dans la base, ni ciel, ni nuages, ni pluie : même une paroi pas encore dessinée ne laisse rien deviner du dehors. */
	@Inject(method = {"addSkyPass", "addCloudsPass", "addWeatherPass"}, at = @At("HEAD"), cancellable = true)
	private void mirage$ciel(CallbackInfo ci) { if (Blocs.enferme()) ci.cancel(); }
}

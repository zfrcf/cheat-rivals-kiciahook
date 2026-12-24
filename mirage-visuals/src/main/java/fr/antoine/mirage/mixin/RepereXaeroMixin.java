package fr.antoine.mirage.mixin;

import fr.antoine.mirage.Blocs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Les repères Xaero dessinés dans le monde (distance et nom) trahiraient la vraie position. Sans effet si le mod n'est pas installé. */
@Pseudo
@Mixin(targets = "xaero.hud.minimap.element.render.world.MinimapElementWorldRendererHandler", remap = false)
abstract class RepereXaeroMixin {
	@Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
	private void mirage$cacher(CallbackInfo ci) { if (Blocs.positionCachee()) ci.cancel(); }
}

package fr.antoine.mirage.mixin;

import fr.antoine.mirage.Vol;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {
	@Inject(method = "sendPosition", at = @At("HEAD"), cancellable = true)
	private void mirage$retenir(CallbackInfo ci) { if (Vol.retenir()) ci.cancel(); }
}

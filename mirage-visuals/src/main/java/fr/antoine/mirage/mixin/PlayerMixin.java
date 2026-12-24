package fr.antoine.mirage.mixin;

import fr.antoine.mirage.Vol;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
abstract class PlayerMixin {
	/** Le serveur n'est pas prévenu : pour lui, le plastron reste un plastron. */
	@Inject(method = "tryToStartFallFlying", at = @At("HEAD"), cancellable = true)
	private void mirage$vol(CallbackInfoReturnable<Boolean> cir) {
		if ((Object) this instanceof LocalPlayer j && Vol.demarrer(j)) cir.setReturnValue(false);
	}
}

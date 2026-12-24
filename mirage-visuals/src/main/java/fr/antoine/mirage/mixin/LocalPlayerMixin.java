package fr.antoine.mirage.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import fr.antoine.mirage.Corps;
import fr.antoine.mirage.Vol;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {
	@Inject(method = "sendPosition", at = @At("HEAD"), cancellable = true)
	private void mirage$retenir(CallbackInfo ci) { if (Vol.retenir()) ci.cancel(); else Corps.avancer((LocalPlayer) (Object) this); }

	// Sur la fausse base en multijoueur, le serveur reçoit la position du corps réel (voir Corps).
	@ModifyExpressionValue(method = "sendPosition", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;position()Lnet/minecraft/world/phys/Vec3;"))
	private Vec3 mirage$position(Vec3 v) { return Corps.decale() ? Corps.position() : v; }
	@ModifyExpressionValue(method = "sendPosition", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getX()D"))
	private double mirage$x(double v) { return Corps.decale() ? Corps.position().x : v; }
	@ModifyExpressionValue(method = "sendPosition", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getY()D"))
	private double mirage$y(double v) { return Corps.decale() ? Corps.position().y : v; }
	@ModifyExpressionValue(method = "sendPosition", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getZ()D"))
	private double mirage$z(double v) { return Corps.decale() ? Corps.position().z : v; }
	@ModifyExpressionValue(method = "sendPosition", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;onGround()Z"))
	private boolean mirage$sol(boolean v) { return Corps.decale() ? Corps.auSol() : v; }
	@ModifyExpressionValue(method = "sendPosition", at = @At(value = "FIELD", target = "Lnet/minecraft/client/player/LocalPlayer;horizontalCollision:Z"))
	private boolean mirage$choc(boolean v) { return Corps.decale() ? Corps.heurte() : v; }
}

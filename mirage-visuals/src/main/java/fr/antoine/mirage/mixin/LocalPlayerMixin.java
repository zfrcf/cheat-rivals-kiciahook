package fr.antoine.mirage.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import fr.antoine.mirage.Corps;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import fr.antoine.mirage.Fantomes;
import fr.antoine.mirage.Vol;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
abstract class LocalPlayerMixin {
	@Inject(method = "drop(Z)Z", at = @At("HEAD"), cancellable = true)
	private void mirage$jeter(boolean tout, CallbackInfoReturnable<Boolean> cir) { if (Fantomes.jeter((LocalPlayer) (Object) this, tout)) cir.setReturnValue(false); }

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
	private boolean mirage$sol(boolean v) { return Corps.decale() || v; }
	@ModifyExpressionValue(method = "sendPosition", at = @At(value = "FIELD", target = "Lnet/minecraft/client/player/LocalPlayer;horizontalCollision:Z"))
	private boolean mirage$choc(boolean v) { return !Corps.decale() && v; }
	@ModifyExpressionValue(method = "sendPosition", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getYRot()F"))
	private float mirage$lacet(float v) { return Corps.decale() ? Corps.lacet() : v; }
	@ModifyExpressionValue(method = "sendPosition", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getXRot()F"))
	private float mirage$tangage(float v) { return Corps.decale() ? Corps.tangage() : v; }
	@ModifyExpressionValue(method = "sendIsSprintingIfNeeded", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;isSprinting()Z"))
	private boolean mirage$course(boolean v) { return !Corps.decale() && v; }

	@WrapWithCondition(method = "swing", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V"))
	private boolean mirage$bras(ClientPacketListener c, Packet<?> p) { return !Corps.decale() && !Vol.retenir(); }

	/** Le personnage immobile n'appuie sur aucune touche. */
	@WrapWithCondition(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V"))
	private boolean mirage$touches(ClientPacketListener c, Packet<?> p) { return !(p instanceof ServerboundPlayerInputPacket) || !Corps.decale() && !Vol.retenir(); }
}

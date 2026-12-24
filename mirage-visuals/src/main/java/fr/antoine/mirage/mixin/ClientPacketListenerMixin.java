package fr.antoine.mirage.mixin;

import fr.antoine.mirage.Corps;
import fr.antoine.mirage.Vol;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin {
	@Inject(method = "handleMovePlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;isPassenger()Z"))
	private void mirage$position(ClientboundPlayerPositionPacket p, CallbackInfo ci) { Vol.positionImposee(Minecraft.getInstance().player); Corps.avantCorrection(Minecraft.getInstance().player); }

	@Inject(method = "handleMovePlayer", at = @At("TAIL"))
	private void mirage$corrige(ClientboundPlayerPositionPacket p, CallbackInfo ci) { Corps.apresCorrection(Minecraft.getInstance().player); }
}

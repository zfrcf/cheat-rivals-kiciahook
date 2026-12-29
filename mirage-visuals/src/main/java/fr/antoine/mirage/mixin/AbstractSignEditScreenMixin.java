package fr.antoine.mirage.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import fr.antoine.mirage.Blocs;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractSignEditScreen.class)
abstract class AbstractSignEditScreenMixin {
	@Shadow @Final protected SignBlockEntity sign;

	/** Un panneau de la fausse base s'écrit sur cet écran : le serveur, qui ne le connaît pas, n'en reçoit rien. */
	@WrapWithCondition(method = "removed", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V"))
	private boolean mirage$garder(ClientPacketListener c, Packet<?> p) { return !Blocs.estSchema(this.sign.getBlockPos()); }
}

package fr.antoine.mirage.mixin;

import fr.antoine.mirage.Blocs;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.prediction.BlockStatePredictionHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
	@Shadow @Final private BlockStatePredictionHandler blockStatePredictionHandler;

	@Inject(method = "setServerVerifiedBlockState", at = @At("HEAD"), cancellable = true)
	private void mirage$verifie(BlockPos p, BlockState s, int f, CallbackInfo ci) {
		if (Blocs.actif && Blocs.etatReel(p, s)) { this.blockStatePredictionHandler.updateKnownServerState(p, s); ci.cancel(); }
	}

	@Inject(method = "syncBlockState", at = @At("HEAD"), cancellable = true)
	private void mirage$synchro(BlockPos p, BlockState s, Vec3 v, CallbackInfo ci) { if (Blocs.actif && Blocs.etatReel(p, s)) ci.cancel(); }
}

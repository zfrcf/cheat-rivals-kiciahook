package fr.antoine.mirage.mixin;

import fr.antoine.mirage.Blocs;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockBehaviour.BlockStateBase.class)
abstract class BlockStateBaseMixin {
	@Shadow protected abstract BlockState asState();

	@Inject(method = "getDestroyProgress", at = @At("HEAD"), cancellable = true)
	private void mirage$casse(Player j, BlockGetter g, BlockPos p, CallbackInfoReturnable<Float> cir) {
		if (!Blocs.actif) return;
		BlockState r = Blocs.reelSousPile(g, p);
		if (r != null && r != this.asState()) cir.setReturnValue(r.getDestroyProgress(j, g, p));
	}

	@Inject(method = "getCollisionShape(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/phys/shapes/CollisionContext;)Lnet/minecraft/world/phys/shapes/VoxelShape;", at = @At("HEAD"), cancellable = true)
	private void mirage$collision(BlockGetter g, BlockPos p, CollisionContext c, CallbackInfoReturnable<VoxelShape> cir) {
		if (!Blocs.actif) return;
		BlockState r = Blocs.pourCollision(this.asState(), g, p);
		if (r != null) cir.setReturnValue(r.getCollisionShape(g, p, c));
	}
}

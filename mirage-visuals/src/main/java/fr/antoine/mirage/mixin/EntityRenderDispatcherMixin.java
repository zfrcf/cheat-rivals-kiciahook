package fr.antoine.mirage.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fr.antoine.mirage.Blocs;
import fr.antoine.mirage.Decor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderDispatcher.class)
abstract class EntityRenderDispatcherMixin {
	/** Dans la fausse base, ni joueurs ni animaux du dehors ne traversent les murs. */
	@ModifyReturnValue(method = "shouldRender", at = @At("RETURN"))
	private boolean mirage$dehors(boolean r, Entity e, Frustum f, double x, double y, double z) {
		return r && (!Blocs.enferme() || e == Minecraft.getInstance().player || Decor.est(e));
	}
}

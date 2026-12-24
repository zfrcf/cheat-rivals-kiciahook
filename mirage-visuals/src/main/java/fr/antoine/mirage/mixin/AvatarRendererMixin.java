package fr.antoine.mirage.mixin;

import fr.antoine.mirage.Cfg;
import fr.antoine.mirage.Texte;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EntityAttachment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
abstract class AvatarRendererMixin {
	/** Module Média : étiquette au-dessus de ma propre tête, en vue extérieure. */
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("RETURN"))
	private void mirage$etiquette(Avatar a, AvatarRenderState s, float f, CallbackInfo ci) {
		if (!Cfg.c.media || !Cfg.c.etiquette || a != Minecraft.getInstance().player) return;
		s.nameTag = Texte.pseudoMedia();
		s.nameTagAttachment = a.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, a.getYRot(f));
	}
}

package fr.antoine.mirage.mixin;

import fr.antoine.mirage.Argent;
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
	/** Mon étiquette en vue extérieure, et l'argent écrit sous les pseudos, comme sur le serveur. */
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("RETURN"))
	private void mirage$etiquette(Avatar a, AvatarRenderState s, float f, CallbackInfo ci) {
		Cfg c = Cfg.c;
		boolean moi = a == Minecraft.getInstance().player;
		if (moi && c.media && c.etiquette) {
			s.nameTag = Texte.pseudoMedia();
			s.nameTagAttachment = a.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, a.getYRot(f));
			if (c.argentTete && (c.solde || c.stats)) s.scoreText = Texte.argent(c.montant);
		} else if (!moi && c.majSolde && c.argentTete && s.nameTag != null && s.distanceToCameraSq < 4096) {
			Double v = Argent.soldeConnu(a.getName().getString());
			if (v != null) s.scoreText = Texte.argent(v);
		}
	}
}

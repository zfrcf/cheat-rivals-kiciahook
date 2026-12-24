package fr.antoine.mirage.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fr.antoine.mirage.Cfg;
import fr.antoine.mirage.Texte;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerTabOverlay.class)
abstract class PlayerTabOverlayMixin {
	@ModifyReturnValue(method = "getNameForDisplay", at = @At("RETURN"))
	private Component mirage$nom(Component c, PlayerInfo i) {
		return Cfg.c.media && i.getProfile().id().equals(Minecraft.getInstance().getUser().getProfileId()) ? Texte.pseudoMedia() : c;
	}
}

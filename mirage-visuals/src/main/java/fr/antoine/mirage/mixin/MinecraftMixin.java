package fr.antoine.mirage.mixin;

import fr.antoine.mirage.Blocs;
import fr.antoine.mirage.Mirage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftMixin {
	/** Dans la fausse base, la grande carte Xaero et ses listes de repères montreraient la vraie position. */
	@Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
	private void mirage$carte(Screen s, CallbackInfo ci) {
		if (s == null || !Blocs.positionCachee()) return;
		String n = s.getClass().getName();
		if (!n.startsWith("xaero.") || !n.contains("GuiMap") && !n.contains("Waypoint")) return;
		Mirage.info("§eCarte cachée dans la fausse base.");
		ci.cancel();
	}
}

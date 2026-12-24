package fr.antoine.mirage.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.antoine.mirage.Blocs;
import net.minecraft.client.gui.components.debug.DebugEntrySectionPosition;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.client.gui.components.debug.DebugScreenEntryList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(DebugScreenEntryList.class)
abstract class DebugScreenEntryListMixin {
	/** F3 dans la base : le jeu sait déjà masquer tout ce qui situe le joueur (« infos réduites »). */
	@WrapOperation(method = "rebuildCurrentList", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/debug/DebugScreenEntry;isAllowed(Z)Z"))
	private boolean mirage$reduire(DebugScreenEntry e, boolean reduit, Operation<Boolean> op) {
		if (!Blocs.positionCachee()) return op.call(e, reduit);
		return !(e instanceof DebugEntrySectionPosition) && op.call(e, true);
	}
}

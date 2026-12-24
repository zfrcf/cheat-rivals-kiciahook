package fr.antoine.mirage.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fr.antoine.mirage.Tableau;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.scores.PlayerScoreEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerScoreEntry.class)
abstract class PlayerScoreEntryMixin {
	@ModifyReturnValue(method = "formatValue", at = @At("RETURN"))
	private MutableComponent mirage$score(MutableComponent c) {
		if (!Tableau.enCours) return c;
		Component r = Tableau.score(c);
		return r instanceof MutableComponent m ? m : c;
	}
}

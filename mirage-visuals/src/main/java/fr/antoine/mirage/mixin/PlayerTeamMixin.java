package fr.antoine.mirage.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fr.antoine.mirage.Tableau;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.scores.PlayerTeam;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerTeam.class)
abstract class PlayerTeamMixin {
	@ModifyReturnValue(method = "formatNameForTeam", at = @At("RETURN"))
	private static MutableComponent mirage$ligne(MutableComponent c) {
		if (!Tableau.enCours) return c;
		Component r = Tableau.ligne(c);
		return r instanceof MutableComponent m ? m : c;
	}
}

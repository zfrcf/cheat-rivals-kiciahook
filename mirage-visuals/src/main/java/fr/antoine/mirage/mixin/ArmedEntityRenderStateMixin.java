package fr.antoine.mirage.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import fr.antoine.mirage.Fantomes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ArmedEntityRenderState.class)
abstract class ArmedEntityRenderStateMixin {
	/** En vue F5, mes mains tiennent ce que montrent les cases. */
	@WrapOperation(method = "extractArmedEntityRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getItemHeldByArm(Lnet/minecraft/world/entity/HumanoidArm;)Lnet/minecraft/world/item/ItemStack;"))
	private static ItemStack mirage$mains(LivingEntity e, HumanoidArm b, Operation<ItemStack> op) {
		ItemStack r = op.call(e, b);
		return e instanceof LocalPlayer j && j == Minecraft.getInstance().player ? Fantomes.voir(b == j.getMainArm() ? j.getInventory().getSelectedSlot() : 40, r) : r;
	}
}

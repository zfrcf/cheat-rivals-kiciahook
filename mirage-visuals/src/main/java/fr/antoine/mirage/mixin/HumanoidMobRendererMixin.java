package fr.antoine.mirage.mixin;

import fr.antoine.mirage.Apparences;
import net.minecraft.world.item.Items;
import net.minecraft.client.Minecraft;
import fr.antoine.mirage.Cfg;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidMobRenderer.class)
abstract class HumanoidMobRendererMixin {
	@Unique private static final ItemStack AILES = new ItemStack(Items.ELYTRA);

	@Unique private static ItemStack mirage$porte(LivingEntity e, EquipmentSlot s, ItemStack affiche) {
		ItemStack r = e.getItemBySlot(s), f = Apparences.montrer(r);
		return f == r ? affiche : f;
	}

	@Inject(method = "extractHumanoidRenderState", at = @At("RETURN"))
	private static void mirage$tenue(LivingEntity e, HumanoidRenderState s, float f, ItemModelResolver r, CallbackInfo ci) {
		if (!(e instanceof Player)) return;
		if (Cfg.c.elytre && e == Minecraft.getInstance().player) s.chestEquipment = AILES;
		s.headEquipment = mirage$porte(e, EquipmentSlot.HEAD, s.headEquipment);
		if (!Cfg.c.elytre || e != Minecraft.getInstance().player) s.chestEquipment = mirage$porte(e, EquipmentSlot.CHEST, s.chestEquipment);
		s.legsEquipment = mirage$porte(e, EquipmentSlot.LEGS, s.legsEquipment);
		s.feetEquipment = mirage$porte(e, EquipmentSlot.FEET, s.feetEquipment);
	}
}

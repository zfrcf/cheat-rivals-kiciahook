package fr.antoine.mirage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Vol avec une fausse elytra.
 * Solo : le personnage vole vraiment (le monde t'appartient).
 * Serveur privé : le corps réel reste au sol au point de départ, seul ton écran vole, puis tu y reviens.
 * Serveur public : désactivé — voler ailleurs que sa position réelle serait une triche (repérage).
 */
public final class Vol {
	private static boolean actif;
	private static Vec3 depart;
	private static float lacet, tangage, vie;
	private static int poussee, duree;

	private Vol() {}

	public static boolean actif() { return actif; }
	private static boolean solo() { return Minecraft.getInstance().hasSingleplayerServer(); }
	/** Les déplacements ne doivent pas partir vers le serveur. */
	public static boolean retenir() { return actif && !solo(); }
	public static void oublier() { actif = false; poussee = 0; decollage = 0; }

	private static boolean porteFausseElytra(LocalPlayer j) {
		ItemStack r = j.getItemBySlot(EquipmentSlot.CHEST);
		return !r.is(Items.ELYTRA);
	}

	/** Appelé quand le joueur appuie sur saut en l'air. Renvoie true si le faux vol démarre. */
	public static boolean demarrer(LocalPlayer j) {
		if (actif || !Cfg.c.elytre || j.onGround() || j.isInWater() || j.isPassenger() || j.getAbilities().flying || !porteFausseElytra(j)) return false;
		if (!Mirage.terrainPrive()) { Mirage.info("§eVol Mirage : solo et serveurs privés uniquement (risque de bannissement ailleurs)."); return false; }
		if (!solo()) {
			// Le corps réel est reposé au sol : sinon le serveur le verrait flotter et l'expulserait.
			Double sol = sol(j);
			if (sol == null) { Mirage.info("§eSaute depuis le sol pour lancer le vol."); return false; }
			depart = new Vec3(j.getX(), sol, j.getZ());
			j.connection.send(new ServerboundMovePlayerPacket.Pos(depart, true, false));
		}
		lacet = j.getYRot(); tangage = j.getXRot(); vie = j.getHealth();
		actif = true; duree = 0; poussee = 0;
		j.setSharedFlag(7, true);
		return true;
	}

	private static int decollage;

	/** Bouton « Décoller » : saute, puis lance le vol avec une fusée. */
	public static void decoller(LocalPlayer j) {
		if (!Mirage.terrainPrive()) { Mirage.info("§eVol Mirage : solo et serveurs privés uniquement (risque de bannissement ailleurs)."); return; }
		if (!j.onGround()) return;
		j.jumpFromGround();
		decollage = 6;
	}

	private static Double sol(LocalPlayer j) {
		AABB b = j.getBoundingBox();
		for (double d = 0; d <= 3; d += .0625) if (!j.level().noCollision(j, b.move(0, -d - .0625, 0))) return j.getY() - d;
		return null;
	}

	public static void fusee(LocalPlayer j, ItemStack p) {
		var f = p.get(DataComponents.FIREWORKS);
		poussee = 10 * (1 + (f == null ? 1 : f.flightDuration())) + 6;
		j.level().playLocalSound(j.getX(), j.getY(), j.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.AMBIENT, 3, 1, false);
		if (Cfg.c.fuseeConsommee) Fantomes.enlever(j.getInventory(), j.getInventory().getSelectedSlot(), 1);
	}

	static void tick(LocalPlayer j) {
		if (decollage > 0 && --decollage == 0 && demarrer(j)) {
			j.setXRot(-35);
			poussee = 30;
			j.level().playLocalSound(j.getX(), j.getY(), j.getZ(), SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.AMBIENT, 3, 1, false);
		}
		if (!actif) return;
		duree++;
		boolean touche = j.onGround() && duree > 3 || j.isInWater() || j.isInLava() || j.onClimbable();
		if (touche || !Cfg.c.elytre || !porteFausseElytra(j) || j.isPassenger() || !j.isAlive() || j.getHealth() < vie && !solo()) { arreter(j); return; }
		if (!solo()) {
			double max = Math.max(48, Minecraft.getInstance().options.getEffectiveRenderDistance() * 16 - 32), d = Math.hypot(j.getX() - depart.x, j.getZ() - depart.z);
			if (d > max) { arreter(j); return; }
			if (d > max * .8) Mirage.info("§eLimite de la zone chargée : fais demi-tour.");
		}
		j.setSharedFlag(7, true);
		if (poussee > 0) {
			poussee--;
			Vec3 r = j.getLookAngle(), v = j.getDeltaMovement();
			j.setDeltaMovement(v.add(r.x * .1 + (r.x * 1.5 - v.x) * .5, r.y * .1 + (r.y * 1.5 - v.y) * .5, r.z * .1 + (r.z * 1.5 - v.z) * .5));
			j.level().addParticle(ParticleTypes.FIREWORK, j.getX(), j.getY(), j.getZ(), j.getRandom().nextGaussian() * .05, -v.y * .5, j.getRandom().nextGaussian() * .05);
		}
		if (solo()) sansDegats(j);
	}

	private static void sansDegats(LocalPlayer j) {
		IntegratedServer s = Minecraft.getInstance().getSingleplayerServer();
		if (s != null) s.execute(() -> { Player p = s.getPlayerList().getPlayer(j.getUUID()); if (p != null) p.resetFallDistance(); });
	}

	public static void arreter(LocalPlayer j) {
		if (!actif) return;
		boolean retour = !solo();
		oublier();
		j.setSharedFlag(7, false);
		if (retour) {
			j.snapTo(depart.x, depart.y, depart.z, lacet, tangage);
			j.setDeltaMovement(Vec3.ZERO);
		} else sansDegats(j);
	}

	/** Le serveur impose une position : elle prime toujours sur le vol local. */
	public static void positionImposee(LocalPlayer j) {
		if (!retenir()) return;
		arreter(j);
	}
}

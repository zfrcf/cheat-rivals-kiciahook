package fr.antoine.mirage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Vol avec une fausse elytra.
 * Le vol n'existe que sur cet écran : le vrai personnage reste debout au point de départ, et on y revient en se posant.
 * Serveur public : même principe, mais tout près du corps réel, pour que le vol ne serve pas à repérer des bases.
 * Solo : un réglage permet de vraiment voler.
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
	public static boolean retenir() { return actif && !vraiVol(); }
	private static boolean vraiVol() { return solo() && Cfg.c.volReel; }

	/** Rayon autorisé autour du corps réel. */
	private static double rayon() {
		return Mirage.terrainPrive() ? Math.max(48, Minecraft.getInstance().options.getEffectiveRenderDistance() * 16 - 32) : 40;
	}
	public static void oublier() { actif = false; poussee = 0; decollage = 0; }

	/** Seul un plastron en cuivre, affiché en élytres, permet le faux vol. */
	private static boolean porteFausseElytra(LocalPlayer j) { return j.getItemBySlot(EquipmentSlot.CHEST).is(Items.COPPER_CHESTPLATE); }

	/** Appelé quand le joueur appuie sur saut en l'air. Renvoie true si le faux vol démarre. */
	public static boolean demarrer(LocalPlayer j) {
		if (actif || !Cfg.c.elytre || j.onGround() || j.isInWater() || j.isPassenger() || j.getAbilities().flying || !porteFausseElytra(j)) return false;
		if (!vraiVol()) {
			// Le corps réel est reposé au sol : sinon le serveur le verrait flotter et l'expulserait.
			Double sol = sol(j);
			if (sol == null) { Mirage.info("§eSaute depuis le sol pour lancer le vol."); return false; }
			depart = new Vec3(j.getX(), sol, j.getZ());
			if (!Corps.decale()) j.connection.send(new ServerboundMovePlayerPacket.Pos(depart, true, false));
		}
		lacet = j.getYRot(); tangage = j.getXRot(); vie = j.getHealth();
		actif = true; duree = 0; poussee = 0;
		if (retenir()) j.connection.send(new ServerboundPlayerInputPacket(Input.EMPTY));
		j.setSharedFlag(7, true);
		return true;
	}

	private static int decollage;

	/** Bouton « Décoller » : saute, puis lance le vol avec une fusée. */
	public static void decoller(LocalPlayer j) {
		if (!porteFausseElytra(j)) { Mirage.info("§eÉquipe d'abord un plastron en cuivre : ce sont tes élytres."); return; }
		if (!j.onGround()) return;
		j.jumpFromGround();
		decollage = 6;
	}

	/** Hauteur exacte du sol sous le joueur, ou null s'il est trop haut. */
	private static Double sol(LocalPlayer j) {
		double d = Entity.collideBoundingBox(j, new Vec3(0, -4, 0), j.getBoundingBox(), j.level(), List.of()).y;
		return d <= -3.99 ? null : j.getY() + d;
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
		if (touche || !Cfg.c.elytre || !porteFausseElytra(j) || j.isPassenger() || !j.isAlive() || j.getHealth() < vie && !vraiVol()) { arreter(j); return; }
		if (!vraiVol()) borner(j);
		j.setSharedFlag(7, true);
		if (poussee > 0) {
			poussee--;
			Vec3 r = j.getLookAngle(), v = j.getDeltaMovement();
			double f = Cfg.c.puissance;
			j.setDeltaMovement(v.add(r.x * .1 + (r.x * f - v.x) * .5, r.y * .1 + (r.y * f - v.y) * .5, r.z * .1 + (r.z * f - v.z) * .5));
			j.level().addParticle(ParticleTypes.FIREWORK, j.getX(), j.getY(), j.getZ(), j.getRandom().nextGaussian() * .05, -v.y * .5, j.getRandom().nextGaussian() * .05);
		}
		if (vraiVol()) sansDegats(j);
	}

	/** Mur invisible au bord de la zone autorisée. */
	private static void borner(LocalPlayer j) {
		Vec3 depart = Corps.decale() ? Corps.position() : Vol.depart;
		double max = Corps.decale() ? Math.max(rayon(), Vol.depart.distanceTo(depart) + 12) : rayon(), dx = j.getX() - depart.x, dz = j.getZ() - depart.z, d = Math.hypot(dx, dz);
		Vec3 v = j.getDeltaMovement();
		if (d > max) {
			double nx = dx / d, nz = dz / d, sortie = v.x * nx + v.z * nz;
			j.setPos(depart.x + nx * max, j.getY(), depart.z + nz * max);
			if (sortie > 0) v = v.subtract(nx * sortie, 0, nz * sortie);
			j.setDeltaMovement(v);
		}
		if (j.getY() > depart.y + max) {
			j.setPos(j.getX(), depart.y + max, j.getZ());
			j.setDeltaMovement(v.x, Math.min(0, v.y), v.z);
		}
		if (d > max * .85) Mirage.info("§eLimite de la zone de vol : fais demi-tour.");
	}

	private static void sansDegats(LocalPlayer j) {
		IntegratedServer s = Minecraft.getInstance().getSingleplayerServer();
		if (s != null) s.execute(() -> { Player p = s.getPlayerList().getPlayer(j.getUUID()); if (p != null) p.resetFallDistance(); });
	}

	public static void arreter(LocalPlayer j) {
		if (!actif) return;
		boolean retour = retenir();
		oublier();
		j.setSharedFlag(7, false);
		if (retour) {
			j.snapTo(depart.x, depart.y, depart.z, lacet, tangage);
			j.setDeltaMovement(Vec3.ZERO);
			if (!Corps.decale()) j.connection.send(new ServerboundPlayerInputPacket(j.input.keyPresses));
		} else sansDegats(j);
	}

	/** Le serveur impose une position : elle prime toujours sur le vol local. */
	public static void positionImposee(LocalPlayer j) {
		if (!retenir()) return;
		arreter(j);
	}
}

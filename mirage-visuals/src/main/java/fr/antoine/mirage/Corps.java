package fr.antoine.mirage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/**
 * Fausse base : dès que le joueur y entre, son vrai personnage s'immobilise à l'entrée pour le serveur
 * (position, regard, touches), et seul cet écran se promène. En sortant, on reprend là où le personnage attend.
 * Pendant ce temps, aucune action sur le vrai monde n'est possible, et prendre des dégâts ramène au personnage.
 */
public final class Corps {
	/** Sur un serveur public, on ne s'éloigne pas plus du personnage, même dans une très grande base. */
	private static final double MAX_PUBLIC = 80;
	private static Vec3 reel, avant;
	private static float lacet, tangage, vie;
	/** fige : le personnage attend. interieur : on est entré par la base, pas en montant sur un faux spawner. */
	private static boolean fige, interieur, libre;

	private Corps() {}

	public static boolean decale() { return fige; }
	public static Vec3 position() { return reel; }
	public static float lacet() { return lacet; }
	public static float tangage() { return tangage; }
	/** Le personnage attend dans la base elle-même : on la laisse traverser pour en sortir vraiment. */
	public static boolean traverse() { return libre; }
	/** Trop loin du personnage pour agir honnêtement sur le vrai monde. */
	public static boolean loin(LocalPlayer j) { return fige && reel.distanceTo(j.position()) > .7; }
	public static void oublier() { fige = interieur = libre = false; reel = avant = null; }

	private static boolean concerne(LocalPlayer j) {
		return Cfg.c.collisions && !j.isPassenger() && !j.isSpectator() && !Vol.actif() && Blocs.present();
	}

	/** Appelé juste avant l'envoi de la position. */
	public static void avancer(LocalPlayer j) {
		Vec3 p = j.position();
		if (!concerne(j)) {
			libre = false;
			if (fige) rentrer(j, null);
			avant = j.position();
			return;
		}
		boolean dedans = Blocs.dansLaBase(p, fige || libre ? .3 : 0);
		if (libre) {
			if (!dedans) libre = false;
			avant = p;
			return;
		}
		if (!fige) {
			if (dedans || surFaux(j, p)) entrer(j, avant == null ? p : avant, dedans, false); else avant = p;
			return;
		}
		if (j.getHealth() < vie - .01f) { rentrer(j, "§cTon personnage prend des dégâts : tu es revenu à lui."); return; }
		vie = j.getHealth();
		interieur |= dedans;
		if (!Mirage.terrainPrive() && Math.hypot(p.x - reel.x, p.z - reel.z) > MAX_PUBLIC) { rentrer(j, "§eServeur public : tu étais trop loin de ton personnage."); return; }
		if (!dedans && (interieur || j.onGround()) && !surFaux(j, p)) rentrer(j, null);
	}

	private static void entrer(LocalPlayer j, Vec3 ou, boolean base, boolean muet) {
		reel = ou;
		// Le personnage doit attendre debout : s'il entre en sautant, il est reposé sur le vrai sol.
		if (!j.getAbilities().flying) {
			AABB b = boite(j, reel);
			Vec3 chute = pousser(new Vec3(0, -4, 0), b, formes(j, b.expandTowards(0, -4, 0)));
			if (chute.y <= -3.99) { avant = j.position(); return; }
			reel = reel.add(chute);
		}
		fige = true;
		interieur = base;
		lacet = j.getYRot(); tangage = j.getXRot(); vie = j.getHealth();
		j.connection.send(new ServerboundPlayerInputPacket(Input.EMPTY));
		if (base && !muet) Mirage.info("§7Ton personnage attend à l'entrée. Traverse la paroi de roche pour sortir.");
	}

	private static void rentrer(LocalPlayer j, String message) { rentrer(j, message, false); }

	private static void rentrer(LocalPlayer j, String message, boolean muet) {
		fige = interieur = false;
		if (!Vol.actif()) { j.setPos(reel); j.setDeltaMovement(Vec3.ZERO); }
		avant = reel;
		j.connection.send(new ServerboundPlayerInputPacket(j.input.keyPresses));
		libre = Blocs.dansLaBase(reel, .3);
		if (libre && !muet) message = "§eTon personnage est dans la base : sors en marchant, elle te laisse passer.";
		if (message != null) Mirage.info(message);
	}

	/** Bouton « Revenir à mon personnage ». */
	public static void revenir(LocalPlayer j) { if (fige) rentrer(j, null); }

	/** Avant que la base ne s'efface : la vue revient au personnage, qui regarde là où il regardait. */
	static void reprendre(LocalPlayer j) {
		if (!fige) return;
		boolean loin = loin(j);
		float a = lacet, b = tangage;
		rentrer(j, null, true);
		if (!loin) return;
		j.setYRot(a);
		j.setXRot(b);
		j.setOldPosAndRot();
		j.yBodyRot = j.yBodyRotO = j.yHeadRot = j.yHeadRotO = a;
	}

	/** La base apparaît sur le joueur : le personnage, lui, reste où il est. {@code muet} : sans message à l'écran. */
	static void soulever(LocalPlayer j, boolean muet) { if (concerne(j) && !fige) entrer(j, j.position(), true, muet); }

	/** Le joueur tient sur un bloc fictif, ou occupe un vrai bloc masqué. */
	private static boolean surFaux(LocalPlayer j, Vec3 p) {
		AABB b = boite(j, p);
		if (touche(j, b.deflate(.001))) return true;
		return j.onGround() && !touche(j, b.move(0, -.06, 0));
	}

	private static AABB boite(LocalPlayer j, Vec3 p) { return j.getBoundingBox().move(p.subtract(j.position())); }

	/** Formes des blocs réels, sans la fausse base. */
	private static List<VoxelShape> formes(LocalPlayer j, AABB b) {
		ClientLevel l = Minecraft.getInstance().level;
		CollisionContext c = CollisionContext.of(j);
		List<VoxelShape> r = new ArrayList<>();
		for (BlockPos p : BlockPos.betweenClosed(Mth.floor(b.minX - 1e-7) - 1, Mth.floor(b.minY - 1e-7) - 1, Mth.floor(b.minZ - 1e-7) - 1, Mth.floor(b.maxX) + 1, Mth.floor(b.maxY) + 1, Mth.floor(b.maxZ) + 1)) {
			BlockState s = Blocs.reel(l, p);
			if (s.isAir()) continue;
			VoxelShape f = s.getCollisionShape(l, p, c);
			if (!f.isEmpty()) r.add(f.move(p.getX(), p.getY(), p.getZ()));
		}
		return r;
	}

	private static boolean touche(LocalPlayer j, AABB b) {
		VoxelShape v = Shapes.create(b);
		for (VoxelShape f : formes(j, b)) if (Shapes.joinIsNotEmpty(f, v, net.minecraft.world.phys.shapes.BooleanOp.AND)) return true;
		return false;
	}

	private static Vec3 pousser(Vec3 v, AABB b, List<VoxelShape> l) {
		Vec3 r = Vec3.ZERO;
		for (Direction.Axis a : Direction.axisStepOrder(v)) {
			double d = v.get(a);
			if (d != 0) r = r.with(a, Shapes.collide(a, b.move(r), l, d));
		}
		return r;
	}

	// ───────── Le serveur déplace le personnage ─────────

	private static Vec3 vue;

	/** Avant la correction : elle doit s'appliquer au personnage, pas à la vue. */
	public static void avantCorrection(LocalPlayer j) {
		vue = fige ? j.position() : null;
		if (vue != null) j.setPos(reel);
	}

	public static void apresCorrection(LocalPlayer j) {
		Vec3 r = j.position();
		if (vue == null) { avant = r; libre = false; return; }
		boolean proche = r.distanceTo(reel) < 6;
		reel = r;
		if (proche) j.setPos(vue); else { fige = interieur = false; avant = r; }
		vue = null;
	}
}

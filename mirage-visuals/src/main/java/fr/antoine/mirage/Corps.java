package fr.antoine.mirage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

/**
 * Marcher sur la fausse base en multijoueur. Le serveur ne connaît pas ces blocs : il verrait le joueur flotter et l'expulserait.
 * Un « corps réel » suit donc le joueur sur le vrai terrain, avec les vraies collisions, et c'est lui que le serveur reçoit.
 * Un vrai obstacle arrête aussi le joueur. Depuis les hauteurs, aucune action sur le vrai monde n'est possible.
 */
public final class Corps {
	/** Écart maximal sur un serveur public : celui d'une vue à la troisième personne, pas de quoi repérer au loin. */
	private static final double MAX_PUBLIC = 4;
	private static Vec3 reel, avant;
	private static boolean decale, sol, choc;
	private static double vy;

	private Corps() {}

	public static boolean decale() { return decale; }
	public static Vec3 position() { return reel; }
	public static boolean auSol() { return sol; }
	public static boolean heurte() { return choc; }
	/** Trop loin du corps réel pour agir honnêtement sur le vrai monde. */
	public static boolean loin(LocalPlayer j) { return decale && reel.distanceTo(j.position()) > .7; }
	public static void oublier() { decale = false; reel = avant = null; vy = 0; }

	/** Le joueur va être remonté dans la fausse base : le corps réel, lui, reste où il est. */
	static void soulever(LocalPlayer j) {
		if (!concerne(j) || decale) return;
		reel = j.position();
		decale = true;
		sol = j.onGround();
		vy = 0;
	}
	static void suivre(LocalPlayer j) { avant = j.position(); }

	private static boolean concerne(LocalPlayer j) {
		return Cfg.c.collisions && !Minecraft.getInstance().hasSingleplayerServer() && !j.isPassenger() && !j.isSpectator()
			&& !j.getAbilities().flying && !j.isFallFlying() && !Vol.actif() && (Blocs.actif || decale);
	}

	/** Appelé juste avant l'envoi de la position. */
	public static void avancer(LocalPlayer j) {
		Vec3 p = j.position();
		if (!concerne(j)) {
			if (decale) { Vec3 r = reel; oublier(); if (!Vol.actif()) { j.setPos(r); j.setDeltaMovement(Vec3.ZERO); } }
			reel = avant = j.position();
			return;
		}
		if (reel == null) reel = avant = p;
		if (!decale) {
			if (!surFaux(j, p)) { reel = avant = p; sol = j.onGround(); return; }
			decale = true;
			vy = 0;
			sol = touche(j, boite(j, reel).move(0, -.06, 0));
		}
		double dy = p.y - avant.y, limite = Mirage.terrainPrive() ? 400 : MAX_PUBLIC;
		if (p.y - reel.y > limite && dy > 0) {
			j.setPos(avant);
			j.setDeltaMovement(Vec3.ZERO);
			p = avant;
			dy = 0;
			Mirage.info("§eServeur public : tu ne peux pas monter plus haut dans la fausse base.");
		}
		// Un saut se voit aussi sur le corps réel ; une marche d'escalier fictive, non.
		if (sol && dy > .3 && !j.onGround()) vy = dy;
		else vy = sol ? -.0784 : (vy - .08) * .98;
		Vec3 voulu = new Vec3(p.x - reel.x, vy, p.z - reel.z), fait = deplacer(j, voulu);
		sol = vy < 0 && fait.y > vy + 1e-7;
		if (Math.abs(fait.y - vy) > 1e-7) vy = 0;
		choc = Math.abs(fait.x - voulu.x) > 1e-5 || Math.abs(fait.z - voulu.z) > 1e-5;
		reel = reel.add(fait);
		if (choc) { j.setPos(reel.x, p.y, reel.z); p = j.position(); }
		avant = p;
		if (Math.abs(p.y - reel.y) < .02 && !surFaux(j, p)) { decale = false; reel = p; }
	}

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

	private static Vec3 deplacer(LocalPlayer j, Vec3 v) {
		AABB b = boite(j, reel);
		List<VoxelShape> l = formes(j, b.expandTowards(v).inflate(.1).expandTowards(0, 1, 0));
		Vec3 r = pousser(v, b, l);
		if (!sol || Math.abs(r.x - v.x) < 1e-7 && Math.abs(r.z - v.z) < 1e-7) return r;
		// Marche d'un vrai demi-bloc
		Vec3 haut = pousser(new Vec3(0, j.maxUpStep(), 0), b, l), loin = pousser(new Vec3(v.x, 0, v.z), b.move(haut), l);
		if (loin.horizontalDistanceSqr() <= r.horizontalDistanceSqr() + 1e-9) return r;
		Vec3 t = haut.add(loin);
		return t.add(pousser(new Vec3(0, -haut.y - .0784, 0), b.move(t), l));
	}

	// ───────── Le serveur corrige la position ─────────

	private static Vec3 ecart;

	/** Avant la correction : elle doit s'appliquer au corps réel. */
	public static void avantCorrection(LocalPlayer j) {
		ecart = decale ? j.position().subtract(reel) : null;
		if (ecart != null) j.setPos(reel);
	}

	public static void apresCorrection(LocalPlayer j) {
		if (ecart == null) { reel = avant = j.position(); return; }
		Vec3 r = j.position(), vue = r.add(0, ecart.y, 0);
		boolean proche = r.distanceTo(reel) < 6;
		reel = r;
		vy = 0;
		ecart = null;
		if (proche && j.level().noCollision(j, boite(j, vue))) { j.setPos(vue); avant = vue; }
		else { decale = false; avant = r; }
	}
}

package fr.antoine.mirage;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongPredicate;

/**
 * La base pousse du sol : couche par couche à partir des pieds du joueur, chaque bloc grandit depuis son centre pendant que le vrai terrain s'efface.
 * Pour repartir, elle fait le chemin inverse. Le monde affiché change une fois par tour ; les blocs en mouvement sont dessinés à chaque image.
 */
public final class Vague {
	/** Case qui change. {@code etat} : le bloc montré quand la base est là ; {@code animee} : il est assez visible pour qu'on le voie grandir. */
	private static final class Case {
		final BlockPos p;
		final BlockState etat;
		final boolean animee;
		Copie copie;
		Case(BlockPos p, BlockState etat, boolean animee) { this.p = p; this.etat = etat; this.animee = animee; }
	}
	private record Objet(int casier, Schemas.Entite neuf, Entity pose) {}

	private static final class Copie {
		final BlockPos p;
		final BlockState etat;
		final int debut;
		final BakedQuad[] faces;
		final int[] teintes;
		final RenderType couche;
		/** Lumière devant chaque face, puis la plus forte des six pour les plantes et les modèles spéciaux. */
		final int[] lumiere = new int[7];
		/** Tour où le vrai bloc a pris sa place (montée) ou l'a quittée (retrait) ; 0 : pas encore. */
		int change, age;
		double instant;
		/** Instant où un bloc qui s'en va commence à rétrécir : une fois son double retiré du décor. */
		double depart = -1;

		Copie(ClientLevel l, BlockPos p, BlockState s, int debut) {
			this.p = p;
			this.etat = s;
			this.debut = debut;
			List<BakedQuad> f = new ArrayList<>(6);
			Minecraft mc = Minecraft.getInstance();
			if (s.getRenderShape() == RenderShape.MODEL) for (BlockModelPart m : mc.getBlockRenderer().getBlockModel(s).collectParts(RandomSource.create(s.getSeed(p)))) {
				for (Direction d : Direction.values()) f.addAll(m.getQuads(d));
				f.addAll(m.getQuads(null));
			}
			faces = f.toArray(BakedQuad[]::new);
			teintes = new int[faces.length];
			for (int i = 0; i < faces.length; i++) teintes[i] = faces[i].isTinted() ? mc.getBlockColors().getColor(s, l, p, faces[i].tintIndex()) : -1;
			couche = ItemBlockRenderTypes.getMovingBlockRenderType(s);
			eclairer(l);
		}

		private static final Direction[] FACES = Direction.values();

		/** Un bloc plein est noir en son centre : chaque face prend la lumière de la case qui lui fait face. */
		void eclairer(ClientLevel l) {
			int bloc = 0, ciel = 0;
			for (Direction d : FACES) {
				int v = lumiere[d.ordinal()] = LevelRenderer.getLightColor(l, voisin.setWithOffset(p, d));
				bloc = Math.max(bloc, LightTexture.block(v));
				ciel = Math.max(ciel, LightTexture.sky(v));
			}
			lumiere[6] = LightTexture.pack(bloc, ciel);
		}

		/** Une face qu'on vient de découvrir n'a pas encore reçu sa lumière : elle emprunte celle d'à côté. */
		int eclat(int face) { int v = lumiere[face]; return v != 0 ? v : lumiere[6] != 0 ? lumiere[6] : LightTexture.pack(8, 8); }
	}

	private static final BlockPos.MutableBlockPos voisin = new BlockPos.MutableBlockPos();

	/** Un casier rassemble les cases qui partent dans les mêmes millisecondes. */
	private static final int PAS = 8, HASARD = 90, PAR_TICK = 9000, MAX_COPIES = 40_000, AVANCE = 50, MAINTIEN = 60, PATIENCE = 400;
	/**
	 * Les colonnes de tronçons sont réparties en groupes servis à tour de rôle : le moteur de rendu n'a qu'un tiers des zones à refaire à chaque tour.
	 * Les copies, elles, bougent à chaque image : on n'y voit rien.
	 */
	private static final int GROUPES = 3;

	/** Par groupe, puis par casier. */
	private static List<List<List<Case>>> casiers;
	private static int nombre;
	private static List<Objet> objets;
	private static final List<Copie> copies = new ArrayList<>();
	private static Long2ObjectOpenHashMap<BlockState> prevus;
	private static boolean monte;
	private static Rotation tour = Rotation.NONE;
	private static final int[] commences = new int[GROUPES], finis = new int[GROUPES];
	private static int croissance;
	private static double temps, aJour, vitesse;
	private static long horloge;
	/** Nombre de tours au-delà duquel la vague n'attend plus le moteur de rendu. */
	private static int limite;
	/** Dernier tour dont tous les changements sont dessinés, et dernier tour connu de l'image précédente. */
	private static int dessines, vus;
	private static Runnable fin;
	/** Mesures pour les essais, en microsecondes : tour le plus long, image la plus longue à dessiner. */
	public static long pire, pireImage;
	public static int tours;
	private static long image;

	private Vague() {}

	public static boolean active() { return casiers != null; }
	public static boolean monte() { return casiers != null && monte; }
	public static int copies() { return copies.size(); }
	/** Pour filmer image par image : durée d'un tour en millisecondes, ou -1 pour suivre l'horloge. */
	public static double cadence = -1;
	/** Pour les essais : instant de la vague, dernier instant entièrement dessiné, copies en vol. */
	public static String etat() { return String.format("%.0f ms, dessiné %.0f ms, vitesse %.2f, %d copies", temps, aJour, vitesse, copies.size()); }

	/** Instant de la vague à cette image, entre deux tours. */
	private static double maintenant() { return cadence >= 0 ? temps : temps + Math.min(Util.getMillis() - horloge, 75) * vitesse; }

	/** Part de la base déjà là, de 0 à 1. */
	static float avancee() {
		if (casiers == null) return 1;
		float a = Mth.clamp((float) (maintenant() / (nombre * PAS)), 0, 1);
		return monte ? a : 1 - a;
	}

	/** Bloc plein qui va apparaître ici : on marche dessus et on bute contre lui avant même qu'il soit dessiné. */
	static BlockState prevu(BlockPos p) { return monte && prevus != null ? prevus.get(p.asLong()) : null; }

	static void arreter() { casiers = null; objets = null; prevus = null; fin = null; copies.clear(); }

	// ───────── Préparation ─────────

	/** Déroulé de la vague : du sol vers le haut, un peu plus tôt près du joueur. {@code vu} : hauteur du plafond ; toits et tours, hors de vue, suivent d'un trait. */
	private record Horaire(int sol, double vu, double haut, double bas, double cx, double cz, double rayon, int duree, boolean monte) {
		int casier(BlockPos p) {
			double y = p.getY() - sol, h = y < 0 ? Math.min(1, -y / bas) * .5 : y <= vu + 1 || vu + 1 >= haut ? Math.min(1, y / Math.min(vu + 1, haut)) * .92 : .92 + .08 * Math.min(1, (y - vu - 1) / (haut - vu - 1));
			double r = Math.min(1, Math.hypot(p.getX() + .5 - cx, p.getZ() + .5 - cz) / rayon), t = h * .84 + r * .16;
			int hasard = Math.floorMod(p.getX() * 73428767 ^ p.getY() * 912931 ^ p.getZ() * 42317861, HASARD);
			return (int) (((monte ? t : 1 - t) * duree + hasard) / PAS);
		}
	}

	private static Horaire horaire(int sol, int plafond, int y0, int y1, Vec3 c, double rayon, boolean monte) {
		int duree = (int) (Cfg.c.dureeVague * 1000);
		croissance = Mth.clamp((int) (duree * .16), 130, 600);
		Horaire h = new Horaire(sol, Math.max(1, plafond - sol), Math.max(1, y1 - sol), Math.max(1, sol - y0), c.x, c.z, Math.max(1, rayon), duree, monte);
		nombre = (duree + HASARD) / PAS + 2;
		casiers = new ArrayList<>();
		for (int g = 0; g < GROUPES; g++) {
			List<List<Case>> l = new ArrayList<>(nombre);
			for (int i = 0; i < nombre; i++) l.add(new ArrayList<>());
			casiers.add(l);
			commences[g] = finis[g] = 0;
		}
		objets = new ArrayList<>();
		copies.clear();
		Vague.monte = monte;
		temps = aJour = -AVANCE;
		vitesse = 1;
		horloge = Util.getMillis();
		limite = duree / 50 * 3 + 30;
		dessines = vus = 0;
		pire = pireImage = 0;
		tours = 0;
		return h;
	}

	private static void ranger(Horaire h, Case c) { casiers.get(Math.floorMod((c.p.getX() >> 4) + (c.p.getZ() >> 4), GROUPES)).get(h.casier(c.p)).add(c); }

	/** Un bloc entouré de blocs pleins ne se voit jamais grandir. */
	private static boolean visible(BlockPos p, BlockPos.MutableBlockPos q, java.util.function.Function<BlockPos, BlockState> etat) {
		for (Direction d : Direction.values()) if (!etat.apply(q.setWithOffset(p, d)).isSolidRender()) return true;
		return false;
	}

	/** {@code cases} : état final de tout ce qui change ; {@code paroi} : cases posées sans animation, hors de vue. */
	static void monter(ClientLevel l, Long2ObjectOpenHashMap<BlockState> cases, LongPredicate paroi, List<Schemas.Entite> decor, Rotation tourDecor, int sol, int plafond, int y0, int y1, Vec3 centre, double rayon, Runnable ensuite) {
		Horaire h = horaire(sol, plafond, y0, y1, centre, rayon, true);
		BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
		prevus = new Long2ObjectOpenHashMap<>(cases.size());
		for (Long2ObjectMap.Entry<BlockState> e : cases.long2ObjectEntrySet()) {
			BlockPos p = BlockPos.of(e.getLongKey());
			BlockState s = e.getValue();
			boolean mur = paroi.test(e.getLongKey());
			if (!mur && !s.isAir()) prevus.put(e.getLongKey(), s);
			ranger(h, new Case(p, s, !mur && !s.isAir() && visible(p, q, x -> cases.getOrDefault(x.asLong(), Blocks.AIR.defaultBlockState()))));
		}
		tour = tourDecor;
		for (Schemas.Entite e : decor) objets.add(new Objet(h.casier(BlockPos.containing(e.pos())) + (croissance + 60) / PAS, e, null));
		fin = ensuite;
	}

	/** {@code cases} : ce qui est affiché en ce moment et doit rendre la place au vrai terrain. */
	static void descendre(ClientLevel l, Long2ObjectOpenHashMap<BlockState> cases, LongPredicate paroi, int sol, int plafond, int y0, int y1, Vec3 centre, double rayon, Runnable ensuite) {
		Horaire h = horaire(sol, plafond, y0, y1, centre, rayon, false);
		BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
		for (Long2ObjectMap.Entry<BlockState> e : cases.long2ObjectEntrySet()) {
			BlockPos p = BlockPos.of(e.getLongKey());
			BlockState s = e.getValue();
			ranger(h, new Case(p, s, !s.isAir() && !paroi.test(e.getLongKey()) && visible(p, q, l::getBlockState)));
		}
		for (Entity e : Decor.liste()) objets.add(new Objet(Math.max(0, h.casier(e.blockPosition()) - 60 / PAS), null, e));
		fin = ensuite;
	}

	// ───────── Un tour ─────────

	static void tick(ClientLevel l) {
		long t0 = System.nanoTime(), t = Util.getMillis();
		tours++;
		// Un à-coup ralentit la vague au lieu de lui faire sauter des couches. Si le moteur de rendu prend du retard, elle lève un peu le pied :
		// en attendant, les copies restent affichées à la place des blocs, il n'y a pas de trou.
		boolean force = tours > limite;
		vitesse = force ? 1 : Mth.clamp(1.6 - (temps - aJour) / 400, .5, 1);
		temps += cadence >= 0 ? cadence : Math.min(t - horloge, 75) * vitesse;
		horloge = t;
		int g = tours % GROUPES, reste = PAR_TICK, avance = AVANCE * GROUPES;
		List<List<Case>> groupe = casiers.get(g);
		Case bruit = null;
		while (commences[g] < nombre && commences[g] * PAS <= temps + avance && reste > 0) {
			for (Case c : groupe.get(commences[g])) { if (commencer(l, c, commences[g] * PAS)) reste--; if (c.animee && (bruit == null || l.random.nextInt(24) == 0)) bruit = c; }
			commences[g]++;
		}
		while (finis[g] < commences[g] && finis[g] * PAS + croissance <= temps + AVANCE / 2 && reste > 0) {
			for (Case c : groupe.get(finis[g])) if (finir(l, c)) reste--;
			finis[g]++;
		}
		// Trop de travail d'un coup : la vague marque le pas plutôt que de laisser des trous.
		if (reste <= 0) temps = Math.min(temps, Math.max(commences[g], 1) * PAS);
		for (var i = objets.iterator(); i.hasNext(); ) {
			Objet o = i.next();
			if (o.casier * PAS > temps) continue;
			i.remove();
			if (o.neuf != null) Decor.poser(l, o.neuf, tour); else Decor.enlever(l, o.pose);
		}
		if (monte) copies.removeIf(c -> c.change > 0 && (c.change <= dessines && temps > c.instant + MAINTIEN || force));
		else for (Copie c : copies) if (c.depart < 0 && (c.change <= dessines || force || temps > c.debut + PATIENCE)) c.depart = Math.max(c.debut, temps);
		if (!monte) copies.removeIf(c -> c.depart >= 0 && temps > c.depart + croissance);
		for (int i = 0; i < copies.size(); i++) { Copie c = copies.get(i); if (c.age++ < 3 || (i + tours) % 5 == 0) c.eclairer(l); }
		if (bruit != null && Cfg.c.sonVague) {
			SoundType s = bruit.etat.getSoundType();
			float a = commences[g] / (float) nombre;
			LocalPlayer j = Minecraft.getInstance().player;
			l.playLocalSound(j.getX(), j.getEyeY(), j.getZ(), s.getPlaceSound(), SoundSource.BLOCKS, .45f, s.getPitch() * (.65f + .7f * (monte ? a : 1 - a)), false);
		}
		pire = Math.max(pire, (System.nanoTime() - t0) / 1000);
		if (finis[0] >= nombre && finis[1] >= nombre && finis[2] >= nombre && copies.isEmpty() && objets.isEmpty()) { Runnable r = fin; arreter(); r.run(); }
	}

	private static boolean commencer(ClientLevel l, Case c, int debut) {
		if (monte) {
			// La place se libère, le bloc grandit dedans.
			boolean plein = !l.getBlockState(c.p).isAir();
			if (c.etat.isAir()) { if (plein) Blocs.montrer(l, c.p, c.etat); return plein; }
			if (!c.animee) return false;
			if (plein) Blocs.montrer(l, c.p, Blocks.AIR.defaultBlockState());
			copier(l, c, debut);
			return plein;
		}
		if (!c.animee) return false;
		copier(l, c, debut);
		Blocs.effacer(l, c.p);
		return true;
	}

	private static boolean finir(ClientLevel l, Case c) {
		if (!monte) { Blocs.retirer(l, c.p); return true; }
		if (c.etat.isAir()) return false;
		Blocs.montrer(l, c.p, c.etat);
		// La copie reste en place jusqu'à ce que le vrai bloc soit dessiné.
		if (c.copie != null) { c.copie.change = tours; c.copie.instant = temps; c.copie = null; }
		return true;
	}

	private static void copier(ClientLevel l, Case c, int debut) {
		if (copies.size() >= MAX_COPIES) return;
		Copie k = new Copie(l, c.p, c.etat, debut);
		if (!monte) k.change = tours;
		if (k.faces.length == 0 && !c.etat.hasBlockEntity()) return;
		copies.add(k);
		c.copie = k;
	}

	// ───────── Dessin ─────────

	private static float echelle(Copie c, double t) {
		float u = monte ? (float) Mth.clamp((t - c.debut) / croissance, 0, 1) : c.depart < 0 ? 0 : (float) Mth.clamp((t - c.depart) / croissance, 0, 1);
		// Arrivée à sa taille, la copie reste un cheveu plus petite : le vrai bloc la recouvre dès qu'il est dessiné.
		return monte ? .998f * (1 - (1 - u) * (1 - u) * (1 - u)) : 1 - u * u;
	}

	/** Appelé à chaque image, avant les entités. */
	public static void rendre(WorldRenderContext c) {
		ClientLevel l = Minecraft.getInstance().level;
		if (casiers == null || l == null) return;
		// Plus rien en attente à cette image : ce qui avait changé avant la précédente est dessiné.
		if (Minecraft.getInstance().levelRenderer.hasRenderedAllSections()) { dessines = vus; aJour = temps; }
		vus = tours;
		pireImage = Math.max(pireImage, image / 1000);
		image = 0;
		if (copies.isEmpty()) return;
		double t = maintenant();
		var camera = c.worldState().cameraRenderState;
		Vec3 cam = camera.pos;
		Vector3f vers = camera.orientation.transform(new Vector3f(0, 0, -1));
		PoseStack m = c.matrices();
		for (RenderType r : new RenderType[]{RenderTypes.solidMovingBlock(), RenderTypes.cutoutMovingBlock(), RenderTypes.translucentMovingBlock()})
			c.commandQueue().submitCustomGeometry(m, r, (pose, v) -> dessiner(l, pose, v, r, t, cam, vers));
		for (Copie k : copies) {
			if (k.faces.length > 0) continue;
			// Coffres, têtes, bannières : le modèle du jeu, agrandi.
			float e = echelle(k, t);
			if (e < .02f) continue;
			m.pushPose();
			m.translate(k.p.getX() + .5 - cam.x, k.p.getY() + .5 - cam.y, k.p.getZ() + .5 - cam.z);
			m.scale(e, e, e);
			if (k.etat.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) m.mulPose(Axis.YP.rotationDegrees(-k.etat.getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot()));
			m.translate(-.5, -.5, -.5);
			c.commandQueue().submitBlock(m, k.etat, k.eclat(6), OverlayTexture.NO_OVERLAY, 0);
			m.popPose();
		}
	}

	private static void dessiner(ClientLevel l, PoseStack.Pose pose, VertexConsumer v, RenderType couche, double t, Vec3 cam, Vector3f vers) {
		long t0 = System.nanoTime();
		boolean plein = couche == RenderTypes.solidMovingBlock();
		for (Copie c : copies) {
			if (c.couche != couche || c.faces.length == 0) continue;
			float e = echelle(c, t);
			if (e < .02f) continue;
			float x = (float) (c.p.getX() + .5 - cam.x), y = (float) (c.p.getY() + .5 - cam.y), z = (float) (c.p.getZ() + .5 - cam.z);
			// Derrière la caméra : rien à dessiner.
			if (x * vers.x + y * vers.y + z * vers.z < -1) continue;
			for (int i = 0; i < c.faces.length; i++) {
				BakedQuad q = c.faces[i];
				Vector3fc n = q.direction().getUnitVec3f(), a = q.position0();
				if (plein && (x + (a.x() - .5f) * e) * n.x() + (y + (a.y() - .5f) * e) * n.y() + (z + (a.z() - .5f) * e) * n.z() >= 0) continue;
				float ombre = l.getShade(q.direction(), q.shade());
				int k = c.teintes[i], rouge = (int) ((k >> 16 & 255) * ombre), vert = (int) ((k >> 8 & 255) * ombre), bleu = (int) ((k & 255) * ombre), lum = LightTexture.lightCoordsWithEmission(c.eclat(plein ? q.direction().ordinal() : 6), q.lightEmission());
				for (int s = 0; s < 4; s++) {
					Vector3fc b = q.position(s);
					long uv = q.packedUV(s);
					v.addVertex(pose, x + (b.x() - .5f) * e, y + (b.y() - .5f) * e, z + (b.z() - .5f) * e).setColor(rouge, vert, bleu, 255).setUv(UVPair.unpackU(uv), UVPair.unpackV(uv)).setOverlay(OverlayTexture.NO_OVERLAY).setLight(lum).setNormal(pose, n.x(), n.y(), n.z());
				}
			}
		}
		image += System.nanoTime() - t0;
	}
}

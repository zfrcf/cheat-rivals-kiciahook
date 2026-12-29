package fr.antoine.mirage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ItemPickupParticle;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Cadres, présentoirs d'armure et objets qui volent : des entités qui n'existent que sur cet écran. Le serveur n'en entend jamais parler. */
public final class Decor {
	private static final Set<String> ACCEPTES = Set.of("minecraft:armor_stand", "minecraft:item_frame", "minecraft:glow_item_frame", "minecraft:painting", "minecraft:item_display", "minecraft:block_display");
	/** Les vrais numéros d'entités sont positifs. */
	private static int suivant = -1_000_000;
	private static final Map<Integer, Entity> fixes = new HashMap<>();

	private record Vol(ItemEntity objet, int arrivee, Runnable effet) {}
	private static final List<Vol> volants = new ArrayList<>();
	private static int horloge;
	private static Entity touche;
	private static int coups, dernierCoup;

	private Decor() {}

	static boolean accepte(String id) { return ACCEPTES.contains(id); }
	static void oublier() { fixes.clear(); volants.clear(); touche = null; }

	/** Cette entité est-elle à nous ? */
	public static boolean est(Entity e) { return e != null && e.getId() < 0 && (fixes.get(e.getId()) == e || e instanceof ItemEntity i && volants.stream().anyMatch(v -> v.objet == i)); }
	public static int nombre() { return fixes.size(); }
	public static List<Entity> liste() { return List.copyOf(fixes.values()); }

	/** Objet montré par un cadre accroché à l'un de ces deux blocs. */
	static ItemStack vitrine(BlockPos p, BlockPos autre) {
		for (Entity e : fixes.values()) if (e instanceof ItemFrame c && !c.getItem().isEmpty()) {
			BlockPos q = c.getPos().relative(c.getDirection().getOpposite());
			if (q.equals(p) || q.equals(autre)) return c.getItem();
		}
		return ItemStack.EMPTY;
	}

	// ───────── Présence dans le monde affiché ─────────

	private static Entity creer(ClientLevel l, Vec3 p, CompoundTag nbt, Rotation tour) {
		CompoundTag t = nbt.copy();
		BlockPos b = BlockPos.containing(p);
		t.put("Pos", Schemas.liste(p));
		t.putIntArray("block_pos", new int[]{b.getX(), b.getY(), b.getZ()});
		for (String k : new String[]{"UUID", "Passengers", "Motion", "CustomName", "Tags"}) t.remove(k);
		Entity e = EntityType.create(TagValueInput.create(ProblemReporter.DISCARDING, l.registryAccess(), t), l, EntitySpawnReason.LOAD).orElse(null);
		if (e == null) return null;
		float a = e.rotate(tour);
		e.snapTo(p.x, p.y, p.z, a, e.getXRot());
		e.setYBodyRot(a);
		e.setYHeadRot(a);
		e.setNoGravity(true);
		e.setSilent(true);
		return e;
	}

	static void placer(ClientLevel l, List<Schemas.Entite> liste, Rotation tour) {
		retirer(l);
		if (Cfg.c.decor) for (Schemas.Entite x : liste) poser(l, x, tour);
	}

	static void poser(ClientLevel l, Schemas.Entite x, Rotation tour) {
		try {
			Entity e = creer(l, x.pos(), x.nbt(), tour);
			if (e == null) return;
			e.setId(suivant--);
			l.addEntity(e);
			fixes.put(e.getId(), e);
		} catch (RuntimeException ex) { Mirage.LOG.debug("Décor ignoré : {}", x.nbt().getStringOr("id", "?"), ex); }
	}

	static void retirer(ClientLevel l) {
		if (l != null) for (Entity e : fixes.values()) l.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED);
		if (l != null) for (Vol v : volants) l.removeEntity(v.objet.getId(), Entity.RemovalReason.DISCARDED);
		fixes.clear();
		volants.clear();
	}

	static void enlever(ClientLevel l, Entity e) { fixes.remove(e.getId()); l.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED); }

	/** Un bloc disparaît : les cadres accrochés dessus tombent dans l'inventaire visuel. */
	static void blocCasse(LocalPlayer j, ClientLevel l, BlockPos p) {
		for (Entity e : liste()) if (e instanceof ItemFrame c && c.getPos().relative(c.getDirection().getOpposite()).equals(p)) ramasser(j, l, c);
	}

	/** Décor tel qu'il est maintenant, remis dans l'orientation du fichier. */
	static List<Schemas.Entite> enregistrer(ClientLevel l, Rotation inverse) {
		List<Schemas.Entite> r = new ArrayList<>();
		for (Entity e : fixes.values()) {
			CompoundTag t = nbt(l, e);
			Vec3 p = net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.transform(e.position(), net.minecraft.world.level.block.Mirror.NONE, inverse, BlockPos.ZERO);
			Entity droit = creer(l, p, t, inverse);
			if (droit != null) r.add(new Schemas.Entite(p, nbt(l, droit)));
		}
		return r;
	}

	private static CompoundTag nbt(ClientLevel l, Entity e) {
		TagValueOutput o = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, l.registryAccess());
		e.save(o);
		return o.buildResult();
	}

	// ───────── Clics ─────────

	private static void son(ClientLevel l, Entity e, SoundEvent s, float v) { l.playLocalSound(e.getX(), e.getY(), e.getZ(), s, SoundSource.BLOCKS, v, .9f + l.random.nextFloat() * .2f, false); }

	private static final EquipmentSlot[] TENUE = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
	/** Case d'inventaire de chaque pièce d'armure. */
	static int caseArmure(EquipmentSlot s) { return switch (s) { case HEAD -> 39; case CHEST -> 38; case LEGS -> 37; case FEET -> 36; default -> 40; }; }

	/** Clic droit : on échange son armure avec le présentoir, on remplit ou on tourne un cadre. */
	public static void utiliser(LocalPlayer j, Entity e) {
		ClientLevel l = Minecraft.getInstance().level;
		var inv = j.getInventory();
		if (e instanceof ArmorStand a) {
			boolean fait = false;
			for (EquipmentSlot s : TENUE) {
				int i = caseArmure(s);
				ItemStack sur = Fantomes.voir(i, inv.getItem(i)), la = a.getItemBySlot(s);
				if (la.isEmpty() && !Fantomes.a(i)) continue;
				Fantomes.mettre(inv, i, la.copy());
				a.setItemSlot(s, sur.copy());
				fait = true;
			}
			if (fait) { son(l, a, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1); }
		} else if (e instanceof ItemFrame c) {
			int i = inv.getSelectedSlot();
			ItemStack main = Apparences.montrer(Fantomes.voir(i, inv.getItem(i)));
			if (c.getItem().isEmpty()) {
				if (main.isEmpty()) return;
				c.setItem(main.copyWithCount(1), false);
				Fantomes.enlever(inv, i, 1);
				son(l, c, SoundEvents.ITEM_FRAME_ADD_ITEM, 1);
			} else { c.setRotation(c.getRotation() + 1); son(l, c, SoundEvents.ITEM_FRAME_ROTATE_ITEM, 1); }
		}
	}

	/** Clic gauche : l'objet du cadre tombe, puis le cadre ; un présentoir se casse au deuxième coup rapproché. */
	public static void frapper(LocalPlayer j, Entity e) {
		ClientLevel l = Minecraft.getInstance().level;
		if (e instanceof ItemFrame c) { ramasser(j, l, c); return; }
		if (!(e instanceof ArmorStand a)) return;
		coups = touche == e && horloge - dernierCoup < 12 ? coups + 1 : 1;
		touche = e;
		dernierCoup = horloge;
		if (coups < 2) { a.setSilent(false); a.handleEntityEvent((byte) 32); a.setSilent(true); return; }
		son(l, a, SoundEvents.ARMOR_STAND_BREAK, 1);
		for (EquipmentSlot s : TENUE) if (!a.getItemBySlot(s).isEmpty()) Fantomes.ranger(j.getInventory(), a.getItemBySlot(s).copy());
		Fantomes.ranger(j.getInventory(), new ItemStack(net.minecraft.world.item.Items.ARMOR_STAND));
		enlever(l, a);
	}

	private static void ramasser(LocalPlayer j, ClientLevel l, ItemFrame c) {
		if (!c.getItem().isEmpty()) {
			Fantomes.ranger(j.getInventory(), c.getItem().copy());
			c.setItem(ItemStack.EMPTY, false);
			son(l, c, SoundEvents.ITEM_FRAME_REMOVE_ITEM, 1);
			return;
		}
		Fantomes.ranger(j.getInventory(), new ItemStack(c.getType() == EntityType.GLOW_ITEM_FRAME ? net.minecraft.world.item.Items.GLOW_ITEM_FRAME : net.minecraft.world.item.Items.ITEM_FRAME));
		son(l, c, SoundEvents.ITEM_FRAME_BREAK, 1);
		enlever(l, c);
	}

	// ───────── Objets éjectés ─────────

	/** Un objet jaillit de {@code depart} puis file vers le joueur ; {@code effet} s'exécute quand il le ramasse. */
	static void lancer(ClientLevel l, Vec3 depart, Vec3 elan, ItemStack p, int duree, Runnable effet) {
		ItemEntity e = new ItemEntity(l, depart.x, depart.y, depart.z, p.copy());
		e.setId(suivant--);
		e.setDeltaMovement(elan);
		e.setNeverPickUp();
		l.addEntity(e);
		volants.add(new Vol(e, horloge + duree, effet));
	}

	static void tick(ClientLevel l, LocalPlayer j) {
		horloge++;
		for (Iterator<Vol> i = volants.iterator(); i.hasNext(); ) {
			Vol v = i.next();
			if (horloge < v.arrivee && !v.objet.isRemoved()) continue;
			i.remove();
			Minecraft mc = Minecraft.getInstance();
			var etat = mc.getEntityRenderDispatcher().extractEntity(v.objet, 1);
			mc.particleEngine.add(new ItemPickupParticle(l, etat, j, v.objet.getDeltaMovement()));
			l.playLocalSound(j.getX(), j.getY(), j.getZ(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, .2f, (l.random.nextFloat() - l.random.nextFloat()) * 1.4f + 2, false);
			l.removeEntity(v.objet.getId(), Entity.RemovalReason.DISCARDED);
			v.effet.run();
		}
	}
}

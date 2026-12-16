package fr.antoine.trollmenu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.network.protocol.game.ClientboundHurtAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundClearTitlesPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Exécution des trolls côté serveur. Aucun troll ne tue ni ne casse durablement le monde. */
public final class Trolls {
	private Trolls() {}

	private static final String[] MESSAGES = {
			"Derrière toi…", "Ton coffre a l'air plus léger, non ?", "Quelqu'un t'observe.",
			"Il y a un creeper dans ta maison.", "Tes diamants ont disparu… ou pas.",
			"Herobrine a rejoint la partie", "Ne regarde pas en haut.", "Tu as oublié d'éteindre le four !"
	};

	/** @return null si tout va bien, sinon un message d'erreur pour l'opérateur. */
	public static String run(String id, ServerPlayer p) {
		UUID u = p.getUUID();
		ServerLevel level = p.level();
		MinecraftServer server = level.getServer();
		RandomSource rnd = p.getRandom();

		switch (id) {
			// ───── Mouvement ─────
			case "fusee" -> {
				push(p, new Vec3(0, 2.6, 0));
				sound(p, SoundEvents.FIREWORK_ROCKET_LAUNCH, p.position(), 1f, 1f);
				TrollMenu.SCHEDULER.later(u, 18, () -> effect(server, u, MobEffects.SLOW_FALLING, 60, 0));
				landSafely(server, u);
			}
			case "demi_tour" -> rotate(p, p.getYRot() + 180f, p.getXRot());
			case "tete_folle" -> TrollMenu.SCHEDULER.repeat(u, 2, 40, () -> withPlayer(server, u, t ->
					rotate(t, t.getYRot() + (t.getRandom().nextFloat() - 0.5f) * 140f,
							(t.getRandom().nextFloat() - 0.5f) * 150f)));
			case "tp_surprise" -> {
				if (level.dimensionType().hasCeiling()) return "Téléport surprise impossible dans le Nether.";
				BlockPos dest = randomSafeSpot(level, p.blockPosition(), rnd);
				if (dest == null) return "Aucun endroit sûr trouvé autour de " + p.getGameProfile().name() + ".";
				p.teleportTo(level, dest.getX() + 0.5, dest.getY(), dest.getZ() + 0.5, Set.of(), p.getYRot(), p.getXRot(), true);
				sound(p, SoundEvents.ENDERMAN_TELEPORT, p.position(), 1f, 1f);
			}
			case "statue" -> {
				Vec3 pos = p.position();
				TrollMenu.SCHEDULER.repeat(u, 1, 100, () -> withPlayer(server, u, t -> {
					if (t.level() == level && t.position().distanceToSqr(pos) > 0.0004)
						t.teleportTo(level, pos.x, pos.y, pos.z, EnumSet.of(Relative.Y_ROT, Relative.X_ROT), 0f, 0f, true);
				}));
				sound(p, SoundEvents.GLASS_PLACE, p.position(), 1f, 0.6f);
			}
			case "levitation" -> {
				p.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 70, 1));
				TrollMenu.SCHEDULER.later(u, 70, () -> effect(server, u, MobEffects.SLOW_FALLING, 60, 0));
				landSafely(server, u);
			}
			case "pogo" -> {
				TrollMenu.SCHEDULER.repeat(u, 14, 6, () -> withPlayer(server, u, t -> {
					Vec3 m = t.getDeltaMovement();
					push(t, new Vec3(m.x, 0.62, m.z));
					sound(t, SoundEvents.SLIME_JUMP, t.position(), 0.8f, 1.2f);
				}));
				landSafely(server, u);
			}
			// ───── Effets ─────
			case "noir" -> {
				p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 160, 0));
				p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 160, 0));
			}
			case "mal_de_mer" -> p.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 240, 0));
			case "escargot" -> p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 300, 3));
			case "fringale" -> {
				p.getFoodData().setFoodLevel(Math.min(p.getFoodData().getFoodLevel(), 4));
				p.getFoodData().setSaturation(0f);
				sound(p, SoundEvents.PLAYER_BURP, p.position(), 1f, 0.6f);
			}
			case "pieds_feu" -> p.igniteForSeconds(2f);
			case "projecteur" -> p.addEffect(new MobEffectInstance(MobEffects.GLOWING, 600, 0));
			// ───── Frissons ─────
			case "faux_creeper" -> {
				Vec3 behind = p.position().subtract(p.getLookAngle().multiply(1.5, 0, 1.5));
				sound(p, SoundEvents.CREEPER_PRIMED, behind, 1.2f, 0.5f);
			}
			case "fausse_tnt" -> {
				PrimedTnt tnt = new PrimedTnt(level, p.getX(), p.getY(), p.getZ(), null);
				tnt.setFuse(80);
				level.addFreshEntity(tnt);
				sound(p, SoundEvents.TNT_PRIMED, p.position(), 1f, 1f);
				// Retirée 6 ticks avant l'explosion, quoi qu'il arrive.
				TrollMenu.SCHEDULER.cleanup(u, 74, () -> { if (!tnt.isRemoved()) tnt.discard(); });
			}
			case "eclair" -> {
				LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
				if (bolt == null) return "Impossible de créer l'éclair.";
				bolt.setVisualOnly(true);
				bolt.snapTo(p.position());
				level.addFreshEntity(bolt);
			}
			case "cri_ghast" -> sound(p, SoundEvents.GHAST_HURT, p.position().add(p.getLookAngle().scale(-2)), 1.5f, 1f);
			case "enderman" -> {
				sound(p, SoundEvents.ENDERMAN_STARE, p.position(), 1.5f, 1f);
				p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0));
			}
			case "faux_degats" -> {
				p.connection.send(new ClientboundHurtAnimationPacket(p));
				sound(p, SoundEvents.PLAYER_HURT, p.position(), 1f, 1f);
			}
			// ───── Blocs & mobs ─────
			case "cage" -> {
				BlockPos base = p.blockPosition();
				p.teleportTo(level, base.getX() + 0.5, p.getY(), base.getZ() + 0.5, EnumSet.of(Relative.Y_ROT, Relative.X_ROT), 0f, 0f, true);
				List<BlockPos> placed = new ArrayList<>();
				for (int x = -1; x <= 1; x++)
					for (int y = -1; y <= 2; y++)
						for (int z = -1; z <= 1; z++) {
							boolean shell = Math.abs(x) == 1 || Math.abs(z) == 1 || y == -1 || y == 2;
							if (shell) placeTemp(level, base.offset(x, y, z), Blocks.GLASS, placed);
						}
				sound(p, SoundEvents.GLASS_PLACE, p.position(), 1f, 1f);
				TrollMenu.SCHEDULER.cleanup(u, 200, () -> restore(level, placed, Blocks.GLASS));
			}
			case "toile" -> {
				List<BlockPos> placed = new ArrayList<>();
				placeTemp(level, p.blockPosition(), Blocks.COBWEB, placed);
				placeTemp(level, p.blockPosition().above(), Blocks.COBWEB, placed);
				if (placed.isEmpty()) return "Pas de place pour la toile autour de " + p.getGameProfile().name() + ".";
				TrollMenu.SCHEDULER.cleanup(u, 160, () -> restore(level, placed, Blocks.COBWEB));
			}
			case "poulets" -> {
				List<Entity> mobs = spawnAround(level, p, EntityTypes.CHICKEN, 15, 3.0, rnd, e -> {});
				TrollMenu.SCHEDULER.cleanup(u, 400, () -> discardAll(mobs));
			}
			case "moutons" -> {
				List<Entity> mobs = spawnAround(level, p, EntityTypes.SHEEP, 8, 2.5, rnd, e -> {
					e.setCustomName(Component.literal("jeb_"));
					if (e instanceof Sheep s) s.setColor(DyeColor.values()[rnd.nextInt(DyeColor.values().length)]);
				});
				TrollMenu.SCHEDULER.cleanup(u, 400, () -> discardAll(mobs));
			}
			case "citrouille" -> {
				ItemStack old = p.getItemBySlot(EquipmentSlot.HEAD);
				if (old.is(Items.CARVED_PUMPKIN)) return p.getGameProfile().name() + " a déjà une citrouille sur la tête.";
				ItemStack saved = old.copy();
				p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.CARVED_PUMPKIN));
				sound(p, SoundEvents.ARMOR_EQUIP_GENERIC.value(), p.position(), 1f, 1f);
				TrollMenu.SCHEDULER.cleanup(u, 400, () -> withPlayer(server, u, t -> {
					if (t.getItemBySlot(EquipmentSlot.HEAD).is(Items.CARVED_PUMPKIN)) {
						t.setItemSlot(EquipmentSlot.HEAD, saved);
					} else if (!saved.isEmpty() && !t.getInventory().add(saved)) {
						t.drop(saved, false, net.minecraft.util.Prediction.SERVER_ONLY);
					}
				}));
			}
			// ───── Écran & inventaire ─────
			case "mains_glissantes" -> {
				if (p.getMainHandItem().isEmpty()) return p.getGameProfile().name() + " n'a rien en main.";
				p.drop(true);
			}
			case "melange" -> {
				List<ItemStack> bar = new ArrayList<>();
				for (int i = 0; i < 9; i++) bar.add(p.getInventory().getItem(i));
				Collections.shuffle(bar, new java.util.Random(rnd.nextLong()));
				for (int i = 0; i < 9; i++) p.getInventory().setItem(i, bar.get(i));
				p.inventoryMenu.broadcastChanges();
			}
			case "faux_ban" -> {
				title(p, Component.literal("Tu es banni !").withStyle(s -> s.withColor(0xFF3030).withBold(true)),
						Component.literal("Raison : trop nul à Minecraft"), 10, 70, 10);
				sound(p, SoundEvents.ANVIL_LAND, p.position(), 1f, 0.8f);
				TrollMenu.SCHEDULER.later(u, 55, () -> withPlayer(server, u, t ->
						t.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("… ou pas :P").withStyle(s -> s.withColor(0x55FF55))))));
			}
			case "message" -> {
				String msg = MESSAGES[rnd.nextInt(MESSAGES.length)];
				title(p, Component.literal(" "), Component.literal(msg).withStyle(s -> s.withColor(0xFFD84D)), 10, 60, 20);
				sound(p, SoundEvents.AMBIENT_CAVE.value(), p.position(), 1f, 1f);
			}
			case "demo" -> p.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.DEMO_EVENT, ClientboundGameEventPacket.DEMO_PARAM_INTRO));
			case "generique" -> p.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.WIN_GAME, 1f));
			default -> { return "Troll pas encore disponible."; }
		}
		return null;
	}

	/** Bouton « Tout arrêter » : effets retirés, blocs/mobs/casque remis tout de suite. */
	public static void stopAll(ServerPlayer p) {
		TrollMenu.SCHEDULER.stop(p.getUUID());
		for (Holder<MobEffect> e : TROLL_EFFECTS) p.removeEffect(e);
		if (!p.onGround()) {
			p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0));
			landSafely(p.level().getServer(), p.getUUID());
		}
		p.clearFire();
		p.connection.send(new ClientboundClearTitlesPacket(true));
	}

	/** Effets posés par les trolls (retirés par « Tout arrêter », sans toucher aux potions du joueur). */
	private static final List<Holder<MobEffect>> TROLL_EFFECTS = List.of(MobEffects.BLINDNESS, MobEffects.DARKNESS,
			MobEffects.NAUSEA, MobEffects.SLOWNESS, MobEffects.LEVITATION, MobEffects.GLOWING);

	/**
	 * Garde-fou : tant que le joueur n'a pas retouché le sol (max 60 s), il ne subit aucun dégât de chute
	 * et garde la chute lente. Placé en « nettoyage » pour survivre à « Tout arrêter ».
	 */
	private static void landSafely(MinecraftServer server, UUID u) {
		boolean[] landed = {false};
		for (int i = 1; i <= 240; i++) {
			int delay = i * 5;
			TrollMenu.SCHEDULER.later(u, delay, () -> withPlayer(server, u, t -> {
				if (landed[0]) return;
				if (t.onGround() || t.isInWater()) { if (delay > 20) landed[0] = true; t.resetFallDistance(); return; }
				t.resetFallDistance();
				if (t.getDeltaMovement().y < 0 && !t.hasEffect(MobEffects.SLOW_FALLING))
					t.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0));
			}));
		}
	}

	// ───── Outils ─────

	private interface PlayerAction { void accept(ServerPlayer p); }

	private static void withPlayer(MinecraftServer server, UUID u, PlayerAction action) {
		ServerPlayer p = server.getPlayerList().getPlayer(u);
		if (p != null && p.isAlive()) action.accept(p);
	}

	private static void effect(MinecraftServer server, UUID u, Holder<MobEffect> effect, int ticks, int amp) {
		withPlayer(server, u, p -> p.addEffect(new MobEffectInstance(effect, ticks, amp)));
	}

	private static void push(ServerPlayer p, Vec3 motion) {
		p.setDeltaMovement(motion);
		p.connection.send(new ClientboundSetEntityMotionPacket(p));
	}

	private static void rotate(ServerPlayer p, float yaw, float pitch) {
		p.teleportTo(p.level(), 0, 0, 0, EnumSet.of(Relative.X, Relative.Y, Relative.Z), yaw, Math.max(-90f, Math.min(90f, pitch)), true);
	}

	/** Son joué uniquement pour la cible. */
	private static void sound(ServerPlayer p, SoundEvent s, Vec3 at, float vol, float pitch) {
		p.connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(s), SoundSource.HOSTILE,
				at.x, at.y, at.z, vol, pitch, p.getRandom().nextLong()));
	}

	private static void title(ServerPlayer p, Component title, Component subtitle, int in, int stay, int out) {
		p.connection.send(new ClientboundSetTitlesAnimationPacket(in, stay, out));
		p.connection.send(new ClientboundSetSubtitleTextPacket(subtitle));
		p.connection.send(new ClientboundSetTitleTextPacket(title));
	}

	private static void placeTemp(ServerLevel level, BlockPos pos, Block block, List<BlockPos> placed) {
		if (level.getBlockState(pos).isAir()) {
			level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
			placed.add(pos.immutable());
		}
	}

	private static void restore(ServerLevel level, List<BlockPos> placed, Block block) {
		BlockState air = Blocks.AIR.defaultBlockState();
		for (BlockPos pos : placed) if (level.getBlockState(pos).is(block)) level.setBlock(pos, air, Block.UPDATE_ALL);
	}

	private interface EntitySetup { void apply(Entity e); }

	private static List<Entity> spawnAround(ServerLevel level, ServerPlayer p, EntityType<? extends Entity> type, int count,
											double radius, RandomSource rnd, EntitySetup setup) {
		List<Entity> list = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			Entity e = type.create(level, EntitySpawnReason.TRIGGERED);
			if (e == null) continue;
			double a = rnd.nextDouble() * Math.PI * 2, r = 1.2 + rnd.nextDouble() * radius;
			e.snapTo(p.getX() + Math.cos(a) * r, p.getY() + 0.2, p.getZ() + Math.sin(a) * r, rnd.nextFloat() * 360f, 0f);
			if (e instanceof Mob m) m.setPersistenceRequired();
			setup.apply(e);
			level.addFreshEntity(e);
			list.add(e);
		}
		return list;
	}

	private static void discardAll(List<Entity> list) {
		for (Entity e : list) if (!e.isRemoved()) e.discard();
	}

	private static BlockPos randomSafeSpot(ServerLevel level, BlockPos from, RandomSource rnd) {
		for (int i = 0; i < 16; i++) {
			int x = from.getX() + rnd.nextInt(61) - 30, z = from.getZ() + rnd.nextInt(61) - 30;
			if (Math.abs(x - from.getX()) < 8 && Math.abs(z - from.getZ()) < 8) continue;
			if (!level.hasChunkAt(new BlockPos(x, from.getY(), z))) continue;
			int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
			BlockPos feet = new BlockPos(x, y, z);
			BlockState below = level.getBlockState(feet.below());
			if (y <= level.getMinY() + 1) continue;
			if (!below.getFluidState().isEmpty() || below.is(Blocks.MAGMA_BLOCK) || below.is(Blocks.CACTUS)) continue;
			if (!level.getBlockState(feet).isAir() || !level.getBlockState(feet.above()).isAir()) continue;
			return feet;
		}
		return null;
	}
}

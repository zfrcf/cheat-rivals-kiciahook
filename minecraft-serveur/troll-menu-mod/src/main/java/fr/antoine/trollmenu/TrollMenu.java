package fr.antoine.trollmenu;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class TrollMenu implements ModInitializer {
	public static final String MOD_ID = "trollmenu";
	public static final Logger LOGGER = LoggerFactory.getLogger("Menu Troll");
	public static final Scheduler SCHEDULER = new Scheduler();

	private static final Map<UUID, Long> COOLDOWN = new HashMap<>();
	private static final long COOLDOWN_MS = 400;

	@Override
	public void onInitialize() {
		PayloadTypeRegistry.serverboundPlay().register(TrollNet.Request.TYPE, TrollNet.Request.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(TrollNet.Feedback.TYPE, TrollNet.Feedback.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(TrollNet.Request.TYPE, (payload, context) -> {
			ServerPlayer source = context.player();
			context.server().execute(() -> handle(source, payload));
		});

		ServerTickEvents.END_SERVER_TICK.register(server -> SCHEDULER.tick());
		// Un joueur qui part : on remet tout en ordre (blocs, casque, mobs) avant la sauvegarde.
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> SCHEDULER.stop(handler.getPlayer().getUUID()));
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> SCHEDULER.stopAll());

		LOGGER.info("Menu Troll prêt ({} trolls).", TrollCatalog.ALL.size());
	}

	public static boolean isOperator(ServerPlayer p) {
		return p.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
	}

	/** Les joueurs Bedrock (Geyser/Floodgate) ont un UUID dont la moitié haute vaut 0. */
	public static boolean isBedrock(UUID uuid) {
		return uuid.getMostSignificantBits() == 0L;
	}

	private static void handle(ServerPlayer source, TrollNet.Request req) {
		if (!isOperator(source)) {
			reply(source, "Réservé aux opérateurs du serveur.", false);
			return;
		}
		long now = System.currentTimeMillis();
		Long last = COOLDOWN.get(source.getUUID());
		if (last != null && now - last < COOLDOWN_MS) return;
		COOLDOWN.put(source.getUUID(), now);

		ServerPlayer target = source.level().getServer().getPlayerList().getPlayer(req.target());
		if (target == null) {
			reply(source, "Ce joueur n'est plus connecté.", false);
			return;
		}
		String name = target.getGameProfile().name();

		if (TrollCatalog.STOP_ID.equals(req.trollId())) {
			Trolls.stopAll(target);
			reply(source, "Tous les trolls sur " + name + " sont arrêtés.", true);
			LOGGER.info("{} a arrêté les trolls sur {}", source.getGameProfile().name(), name);
			return;
		}

		TrollCatalog.Entry entry = TrollCatalog.get(req.trollId());
		if (entry == null) {
			reply(source, "Troll inconnu.", false);
			return;
		}
		if (entry.javaOnly() && isBedrock(target.getUUID())) {
			reply(source, entry.name() + " ne marche pas sur Bedrock (Switch).", false);
			return;
		}
		String error = Trolls.run(entry.id(), target);
		if (error != null) {
			reply(source, error, false);
		} else {
			reply(source, entry.name() + " → " + name, true);
			LOGGER.info("{} a lancé « {} » sur {}", source.getGameProfile().name(), entry.name(), name);
		}
	}

	private static void reply(ServerPlayer p, String msg, boolean ok) {
		if (ServerPlayNetworking.canSend(p, TrollNet.Feedback.TYPE)) {
			ServerPlayNetworking.send(p, new TrollNet.Feedback(msg, ok));
		}
	}
}

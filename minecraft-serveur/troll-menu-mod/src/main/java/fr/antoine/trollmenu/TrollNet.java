package fr.antoine.trollmenu;

import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.UUID;

/** Paquets échangés entre le client (menu F10) et le serveur. */
public final class TrollNet {
	private TrollNet() {}

	/** Client → serveur : « applique ce troll à ce joueur ». */
	public record Request(String trollId, UUID target) implements CustomPacketPayload {
		public static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath(TrollMenu.MOD_ID, "request"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.composite(
				ByteBufCodecs.STRING_UTF8, Request::trollId,
				UUIDUtil.STREAM_CODEC, Request::target,
				Request::new);

		@Override
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	/** Serveur → client : retour affiché en bas du menu. */
	public record Feedback(String message, boolean ok) implements CustomPacketPayload {
		public static final Type<Feedback> TYPE = new Type<>(Identifier.fromNamespaceAndPath(TrollMenu.MOD_ID, "feedback"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Feedback> CODEC = StreamCodec.composite(
				ByteBufCodecs.STRING_UTF8, Feedback::message,
				ByteBufCodecs.BOOL, Feedback::ok,
				Feedback::new);

		@Override
		public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}
}

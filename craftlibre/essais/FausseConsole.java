import io.netty.bootstrap.Bootstrap;
import io.netty.buffer.*;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import java.net.*;
import java.util.concurrent.*;
import org.cloudburstmc.netty.channel.nethernet.NetherNetChannelFactory;
import org.cloudburstmc.netty.channel.nethernet.config.NetherChannelOption;
import org.cloudburstmc.netty.channel.nethernet.signaling.NetherNetDiscoverySignaling;

/** Se comporte comme une console qui choisit une partie du réseau local : recherche, WebRTC, premier paquet Bedrock. */
public class FausseConsole {
    public static void main(String[] a) throws Exception {
        InetAddress hote = InetAddress.getByName(a[0]);
        int protocole = Integer.parseInt(a[1]);
        NioEventLoopGroup g = new NioEventLoopGroup(2);
        CompletableFuture<byte[]> reponse = new CompletableFuture<>();
        long t = System.nanoTime();
        ChannelFuture f = new Bootstrap().group(g)
            .channelFactory(NetherNetChannelFactory.client(new NetherNetDiscoverySignaling(777, new InetSocketAddress("0.0.0.0", 0))))
            .option(NetherChannelOption.NETHER_CLIENT_HANDSHAKE_TIMEOUT_MS, 8000)
            .option(NetherChannelOption.NETHER_CLIENT_MAX_HANDSHAKE_ATTEMPTS, 2)
            .handler(new ChannelInboundHandlerAdapter() {
                @Override public void channelRead(ChannelHandlerContext c, Object m) {
                    if (m instanceof ByteBuf b) { byte[] d = ByteBufUtil.getBytes(b); b.release(); reponse.complete(d); }
                }
            }).connect(new InetSocketAddress(hote, 7551));
        if (!f.await(25, TimeUnit.SECONDS) || !f.isSuccess()) { System.out.println("ECHEC connexion : " + f.cause()); System.exit(1); }
        System.out.println("WebRTC ouvert en " + (System.nanoTime() - t) / 1_000_000 + " ms");
        // Demande de réglages réseau (paquet 193) : longueur, en-tête, version du protocole.
        ByteBuf p = Unpooled.buffer().writeByte(6).writeByte(0xC1).writeByte(1).writeInt(protocole);
        f.channel().writeAndFlush(p);
        byte[] r = reponse.get(15, TimeUnit.SECONDS);
        int id = (r[1] & 0x7f) | (r[2] & 0x7f) << 7;
        System.out.println((id == 143 ? "OK" : "ECHEC") + " paquet Bedrock reçu : " + id + " (" + r.length + " octets)");
        System.exit(id == 143 ? 0 : 1);
    }
}

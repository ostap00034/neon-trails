package edu.lab18;

import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslContextBuilder;
import org.springframework.core.io.ResourceLoader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.*;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import io.netty.handler.codec.LineBasedFrameDecoder;
import io.netty.handler.codec.string.StringDecoder;
import io.netty.handler.codec.string.StringEncoder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

@Component
class NettyGameServer implements SmartLifecycle {
    private static final Logger log = LoggerFactory.getLogger(NettyGameServer.class);
    private final String host;
    private final int port;
    private final GameSessions sessions;

    private final SslContext tls;
    private EventLoopGroup acceptors;
    private EventLoopGroup network;
    private EventLoopGroup gameLoop;
    private Channel server;

    NettyGameServer(@Value("${game.tcp.host}") String host,
                    @Value("${game.tcp.port}") int port, GameSessions sessions,
                    @Value("${server.address}") String address,
                    @Value("${server.ssl.enabled:false}") boolean encrypted,
                    @Value("${server.ssl.certificate:}") String cert,
                    @Value("${server.ssl.certificate-private-key:}") String key,
                    ResourceLoader resources) throws java.io.IOException {
        if (!encrypted && (!Transport.local(host) || !Transport.local(address)))
            throw new IllegalArgumentException("Remote listeners require TLS. Use the online profile.");
        if (encrypted) {
            try (var chain = resources.getResource(cert).getInputStream();
                 var secret = resources.getResource(key).getInputStream()) {
                tls = SslContextBuilder.forServer(chain, secret).protocols("TLSv1.3", "TLSv1.2").build();
            }
        } else tls = null;
        this.host = host;
        this.port = port;
        this.sessions = sessions;
    }

    @Override
    public void start() {
        acceptors = new NioEventLoopGroup(1);
        network = new NioEventLoopGroup(2);
        gameLoop = new DefaultEventLoopGroup(1);
        try {
            ChannelFuture binding = new ServerBootstrap().group(acceptors, network)
                .channel(NioServerSocketChannel.class)
                .option(ChannelOption.SO_BACKLOG, 128)
                .childOption(ChannelOption.TCP_NODELAY, true)
                .childOption(ChannelOption.SO_KEEPALIVE, true)
                .childHandler(new ChannelInitializer<SocketChannel>() {
                    @Override
                    protected void initChannel(SocketChannel channel) {
                        if (tls != null) channel.pipeline().addLast(tls.newHandler(channel.alloc()));
                        channel.pipeline()
                            .addLast(new LineBasedFrameDecoder(2048), new StringDecoder(StandardCharsets.UTF_8),
                                new StringEncoder(StandardCharsets.UTF_8))
                            .addLast(gameLoop, "game", new Commands(sessions));
                    }
                }).bind(host, port).awaitUninterruptibly();
            if (!binding.isSuccess()) {
                throw new IllegalStateException("Cannot bind Netty to " + host + ":" + port, binding.cause());
            }
            server = binding.channel();
            gameLoop.scheduleAtFixedRate(sessions::tick, 0, 50, TimeUnit.MILLISECONDS);
            log.info("Netty TCP listening at {}", server.localAddress());
        } catch (RuntimeException error) {
            stop();
            throw error;
        }
    }

    @Override
    public boolean isRunning() {
        return server != null && server.isActive();
    }

    @Override
    public void stop() {
        if (server != null) server.close().syncUninterruptibly();
        shutdown(acceptors);
        shutdown(network);
        shutdown(gameLoop);
    }

    private static void shutdown(EventLoopGroup group) {
        if (group != null) group.shutdownGracefully(0, 2, TimeUnit.SECONDS).syncUninterruptibly();
    }

    private static final class Commands extends SimpleChannelInboundHandler<String> {
        private final GameSessions sessions;
        private long window = System.nanoTime();
        private int frames;

        Commands(GameSessions sessions) {
            this.sessions = sessions;
        }

        @Override
        public void channelActive(ChannelHandlerContext context) {
            context.executor().schedule(() -> {
                if (!sessions.isAuthenticated(context.channel())) context.close();
            }, 10, TimeUnit.SECONDS);
        }

        @Override
        protected void channelRead0(ChannelHandlerContext context, String frame) {
            long now = System.nanoTime();
            if (now - window >= 1_000_000_000L) { window = now; frames = 0; }
            if (++frames > 90) { context.close(); return; }
            sessions.onMessage(context.channel(), frame);
        }

        @Override
        public void channelInactive(ChannelHandlerContext context) {
            sessions.disconnected(context.channel());
        }

        @Override
        public void exceptionCaught(ChannelHandlerContext context, Throwable error) {
            log.debug("Closing TCP connection", error);
            context.close();
        }
    }
}

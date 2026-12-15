package edu.lab18;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import com.fasterxml.jackson.databind.ObjectMapper;

import static edu.lab18.GameProtocol.*;

final class GameClientConnection implements AutoCloseable {
    private final String host;
    private final int port;
    private final String token;
    private final ObjectMapper json;
    private final Consumer<Event> listener;
    private final Runnable disconnected;
    private final Socket socket = new Socket();
    final LinkStats stats = new LinkStats();
    private final ScheduledExecutorService sender = Executors.newSingleThreadScheduledExecutor();
    static long now() { return TimeUnit.NANOSECONDS.toMillis(System.nanoTime()); }
    private volatile BufferedWriter writer;

    GameClientConnection(String host, int port, String token, ObjectMapper json,
                         Consumer<Event> listener, Runnable disconnected) {
        this.host = host;
        this.port = port;
        this.token = token;
        this.json = json;
        this.listener = listener;
        this.disconnected = disconnected;
    }

    void open() {
        var reader = new Thread(this::read, "game-client-tcp");
        reader.setDaemon(true);
        reader.start();
    }

    private void read() {
        try {
            socket.connect(new InetSocketAddress(host, port), 2500);
            socket.setTcpNoDelay(true);
            var stream = Transport.secure(socket, host, port);
            writer = new BufferedWriter(new OutputStreamWriter(stream.getOutputStream(), StandardCharsets.UTF_8));
            var input = new BufferedReader(new InputStreamReader(stream.getInputStream(), StandardCharsets.UTF_8));
            write(new Command("auth", token, null));
            sender.scheduleWithFixedDelay(() -> {
                int id = stats.start(now());
                if (id == 0) return;
                try { write(new Command("ping", null, id)); }
                catch (IOException error) { close(); }
            }, 0, 2, TimeUnit.SECONDS);
            String frame;
            while ((frame = input.readLine()) != null) {
                long arrival = now();
                var event = json.readValue(frame, Event.class);
                if ("pong".equals(event.type())) {
                    stats.pong(event.message(), arrival);
                    continue;
                }
                stats.frame("state".equals(event.type()), arrival);
                listener.accept(event);
            }
        } catch (IOException | java.util.concurrent.RejectedExecutionException ignored) {
            // The window shows the connection state and schedules a retry.
        } finally {
            close();
            disconnected.run();
        }
    }

    void send(Command command) {
        if (writer == null || sender.isShutdown()) return;
        try {
            sender.execute(() -> {
                try {
                    write(command);
                } catch (IOException error) {
                    close();
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException ignored) {
            // A disconnect won the race with a click.
        }
    }

    private synchronized void write(Command command) throws IOException {
        writer.write(json.writeValueAsString(command));
        writer.newLine();
        writer.flush();
    }

    @Override
    public void close() {
        sender.shutdownNow();
        try {
            socket.close();
        } catch (IOException ignored) {
            // The socket is already unusable.
        }
    }
}

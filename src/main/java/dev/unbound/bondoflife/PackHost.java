package dev.unbound.bondoflife;

import com.sun.net.httpserver.HttpServer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class PackHost {
    static final String FILE = "BondOfLife-pack.zip";

    private final JavaPlugin plugin;
    private HttpServer server;
    private ExecutorService pool;
    private byte[] data;
    private byte[] sha1;
    private int port;

    PackHost(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    boolean start() {
        if (!plugin.getConfig().getBoolean("resource-pack.host.enabled", true)) return false;

        try (InputStream in = plugin.getResource("pack/" + FILE)) {
            if (in == null) {
                plugin.getLogger().warning("The resource pack is missing from the plugin jar.");
                return false;
            }
            data = in.readAllBytes();
            sha1 = MessageDigest.getInstance("SHA-1").digest(data);
        } catch (IOException | NoSuchAlgorithmException e) {
            plugin.getLogger().warning("Could not read the bundled resource pack: " + e.getMessage());
            return false;
        }

        port = plugin.getConfig().getInt("resource-pack.host.port", 8123);
        String bind = plugin.getConfig().getString("resource-pack.host.bind", "0.0.0.0");
        try {
            server = HttpServer.create(new InetSocketAddress(bind, port), 0);
            pool = Executors.newFixedThreadPool(2, r -> {
                Thread t = new Thread(r, "BondOfLife-PackHost");
                t.setDaemon(true);
                return t;
            });
            server.setExecutor(pool);
            server.createContext("/" + FILE, ex -> {
                try (ex) {
                    String method = ex.getRequestMethod();
                    if (!"GET".equals(method) && !"HEAD".equals(method)) {
                        ex.sendResponseHeaders(405, -1);
                        return;
                    }
                    ex.getResponseHeaders().set("Content-Type", "application/zip");
                    if ("HEAD".equals(method)) {
                        ex.getResponseHeaders().set("Content-Length", String.valueOf(data.length));
                        ex.sendResponseHeaders(200, -1);
                        return;
                    }
                    ex.sendResponseHeaders(200, data.length);
                    try (OutputStream os = ex.getResponseBody()) {
                        os.write(data);
                    }
                } catch (IOException ignored) {
                }
            });
            server.start();
        } catch (IOException e) {
            plugin.getLogger().warning("Could not start the resource pack server on " + bind + ":" + port + ": "
                    + e.getMessage());
            if (pool != null) pool.shutdownNow();
            server = null;
            return false;
        }
        plugin.getLogger().info("Serving the resource pack on port " + port
                + ". Make sure this port is open to players.");
        return true;
    }

    void stop() {
        if (server != null) server.stop(0);
        if (pool != null) pool.shutdownNow();
        server = null;
    }

    int port() {
        return port;
    }

    byte[] sha1() {
        return sha1;
    }

    String url(Player p) {
        String host = plugin.getConfig().getString("resource-pack.host.public-address", "");
        if (host == null || host.isBlank()) {
            InetSocketAddress vh = p.getVirtualHost();
            host = vh != null ? vh.getHostString() : null;
        }
        if (host == null || host.isBlank()) host = Bukkit.getIp();
        if (host == null || host.isBlank()) host = "localhost";
        host = host.trim();
        if (host.indexOf(':') >= 0 && !host.startsWith("[")) host = "[" + host + "]";
        return "http://" + host + ":" + port + "/" + FILE;
    }
}

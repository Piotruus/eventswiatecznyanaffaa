package pl.firestar.event;

import com.sun.net.httpserver.HttpServer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.UUID;
import java.util.concurrent.Executors;

/** Samodzielne przygotowanie, hostowanie i wysyłanie resource packa graczom. */
public final class PackHost implements Listener {
    private static final UUID PACK_ID = UUID.nameUUIDFromBytes("firestar-event-pack".getBytes());
    private final FireStarEvent plugin;
    private HttpServer http;
    private byte[] hash;
    private String url;

    public PackHost(FireStarEvent plugin) { this.plugin = plugin; }

    public boolean ready() { return url != null; }

    public void start() {
        var cfg = plugin.getConfig();
        if (!cfg.getBoolean("resourcepack.wlaczone", true) || !cfg.getBoolean("resourcepack.wysylaj", false)) return;
        try {
            File out = new File(plugin.getDataFolder(), "FireStarEvent-ResourcePack.zip");
            plugin.getDataFolder().mkdirs();
            plugin.saveResource("firestar-pack.zip", true);
            File src = new File(plugin.getDataFolder(), "firestar-pack.zip");
            Files.move(src.toPath(), out.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            byte[] data = Files.readAllBytes(out.toPath());
            hash = MessageDigest.getInstance("SHA-1").digest(data);
            String custom = cfg.getString("resourcepack.url", "");
            if (!custom.isBlank()) { url = custom; hash = null; return; }
            String host = cfg.getString("resourcepack.adres", "");
            if (host.isBlank()) host = plugin.getServer().getIp();
            if (host == null || host.isBlank()) {
                plugin.getLogger().warning("Ustaw resourcepack.adres w config.yml (publiczny adres serwera), aby gracze mogli pobrać paczkę.");
                return;
            }
            int port = cfg.getInt("resourcepack.port", 8123);
            http = HttpServer.create(new InetSocketAddress(port), 0);
            http.createContext("/firestar.zip", ex -> {
                ex.getResponseHeaders().add("Content-Type", "application/zip");
                ex.sendResponseHeaders(200, data.length);
                try (OutputStream os = ex.getResponseBody()) { os.write(data); }
            });
            http.setExecutor(Executors.newFixedThreadPool(2));
            http.start();
            url = "http://" + host + ":" + port + "/firestar.zip";
            plugin.getLogger().info("Paczka zasobów dostępna pod: " + url);
        } catch (Exception e) {
            plugin.getLogger().warning("Nie udało się uruchomić hostingu paczki: " + e.getMessage());
        }
    }
    public void stop() { if (http != null) { http.stop(0); http = null; } }

    public void send(Player p) {
        if (!ready()) return;
        String prompt = org.bukkit.ChatColor.translateAlternateColorCodes('&', plugin.getConfig().getString("resourcepack.komunikat", ""));
        p.addResourcePack(PACK_ID, url, hash, prompt, plugin.getConfig().getBoolean("resourcepack.wymus", true));
    }

    @EventHandler public void onJoin(PlayerJoinEvent e) {
        long d = plugin.getConfig().getLong("resourcepack.opoznienie-ticki", 40);
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> { if (e.getPlayer().isOnline()) send(e.getPlayer()); }, d);
    }
}

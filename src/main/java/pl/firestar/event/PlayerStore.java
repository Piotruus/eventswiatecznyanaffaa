package pl.firestar.event;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Zapis postępów graczy: poziomy ulepszeń i saldo (tryb WIRTUALNY). */
public final class PlayerStore {
    public static final class Data { public int pierniki; public final Map<String, Integer> levels = new HashMap<>(); }

    private final FireStarEvent plugin;
    private final File file;
    private final Map<UUID, Data> map = new HashMap<>();
    private boolean dirty;

    public PlayerStore(FireStarEvent plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "gracze.yml");
        load();
    }
    private void load() {
        map.clear();
        if (!file.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection s = y.getConfigurationSection("gracze");
        if (s == null) return;
        for (String k : s.getKeys(false)) {
            try {
                Data d = new Data();
                d.pierniki = s.getInt(k + ".pierniki");
                ConfigurationSection u = s.getConfigurationSection(k + ".ulepszenia");
                if (u != null) for (String id : u.getKeys(false)) d.levels.put(id, u.getInt(id));
                map.put(UUID.fromString(k), d);
            } catch (IllegalArgumentException ignored) {}
        }
    }
    public Data get(UUID id) { return map.computeIfAbsent(id, k -> new Data()); }
    public int level(UUID id, String upg) { return get(id).levels.getOrDefault(upg, 0); }
    public void setLevel(UUID id, String upg, int lvl) { get(id).levels.put(upg, lvl); dirty = true; }
    public int balance(UUID id) { return get(id).pierniki; }
    public void setBalance(UUID id, int v) { get(id).pierniki = Math.max(0, v); dirty = true; }
    public void markDirty() { dirty = true; }

    public void save() {
        if (!dirty) return;
        YamlConfiguration y = new YamlConfiguration();
        for (var e : map.entrySet()) {
            String b = "gracze." + e.getKey();
            y.set(b + ".pierniki", e.getValue().pierniki);
            for (var l : e.getValue().levels.entrySet()) y.set(b + ".ulepszenia." + l.getKey(), l.getValue());
        }
        try { y.save(file); dirty = false; } catch (IOException ex) { plugin.getLogger().warning("Nie udało się zapisać gracze.yml: " + ex.getMessage()); }
    }
}

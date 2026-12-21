package pl.firestar.event;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.*;

/** Nagrody skrzynek – w całości konfigurowane w panelu admina, zapisywane w nagrody.yml. */
public final class LootTable {
    public static final class Reward {
        public ItemStack item; public double chance = 10; public int min = 1, max = 1;
        public ItemStack roll() {
            ItemStack r = item.clone();
            int n = min + (max > min ? new Random().nextInt(max - min + 1) : 0);
            r.setAmount(Math.max(1, Math.min(n, r.getMaxStackSize() * 8)));
            return r;
        }
    }

    private final FireStarEvent plugin;
    private final File file;
    private final Map<ChestType, List<Reward>> rewards = new EnumMap<>(ChestType.class);
    private final Set<Runnable> listeners = new HashSet<>();

    public LootTable(FireStarEvent plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "nagrody.yml");
        for (ChestType t : ChestType.values()) rewards.put(t, new ArrayList<>());
        load();
    }
    private void load() {
        if (!file.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        for (ChestType t : ChestType.values()) {
            List<Reward> l = rewards.get(t); l.clear();
            ConfigurationSection s = y.getConfigurationSection(t.id);
            if (s == null) continue;
            for (String k : s.getKeys(false)) {
                ItemStack it = s.getItemStack(k + ".item");
                if (it == null) continue;
                Reward r = new Reward();
                r.item = it; r.chance = s.getDouble(k + ".szansa", 10); r.min = s.getInt(k + ".min", 1); r.max = s.getInt(k + ".max", 1);
                l.add(r);
            }
        }
    }
    public void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (ChestType t : ChestType.values()) {
            int i = 0;
            for (Reward r : rewards.get(t)) {
                String b = t.id + "." + (i++);
                y.set(b + ".item", r.item); y.set(b + ".szansa", r.chance); y.set(b + ".min", r.min); y.set(b + ".max", r.max);
            }
        }
        try { y.save(file); } catch (IOException e) { plugin.getLogger().warning("Nie udało się zapisać nagrody.yml: " + e.getMessage()); }
    }
    public List<Reward> list(ChestType t) { return rewards.get(t); }
    public double total(ChestType t) { double s = 0; for (Reward r : rewards.get(t)) s += Math.max(0, r.chance); return s; }
    public double share(ChestType t, Reward r) { double tot = total(t); return tot <= 0 ? 0 : Math.max(0, r.chance) / tot * 100.0; }

    public Reward pick(ChestType t) {
        List<Reward> l = rewards.get(t); double tot = total(t);
        if (l.isEmpty() || tot <= 0) return null;
        double x = new Random().nextDouble() * tot;
        for (Reward r : l) { x -= Math.max(0, r.chance); if (x <= 0) return r; }
        return l.get(l.size() - 1);
    }
    public void add(ChestType t, ItemStack item, int amount) {
        Reward r = new Reward(); r.item = item.clone(); r.item.setAmount(1); r.min = r.max = Math.max(1, amount);
        rewards.get(t).add(r); changed();
    }
    public void remove(ChestType t, int idx) { if (idx >= 0 && idx < rewards.get(t).size()) { rewards.get(t).remove(idx); changed(); } }

    /** Wywoływane po każdej zmianie – zapisuje i odświeża otwarte podglądy. */
    public void changed() { save(); for (Runnable r : new ArrayList<>(listeners)) r.run(); }
    public void listen(Runnable r) { listeners.add(r); }
    public void unlisten(Runnable r) { listeners.remove(r); }
}

package pl.firestar.event;

import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.EquipmentSlotGroup;

import java.util.List;

/** Ulepszenia eventowe – działają wyłącznie na świecie eventowym, poziomy są zapisywane. */
public final class Upgrades implements Listener {
    public static final List<String> IDS = List.of("szybkosc", "drop");
    private final FireStarEvent plugin;
    private final NamespacedKey speedKey;

    public Upgrades(FireStarEvent plugin) {
        this.plugin = plugin;
        this.speedKey = new NamespacedKey(plugin, "ulepszenie_szybkosc");
    }

    public String name(String id) { return plugin.getConfig().getString("ulepszenia." + id + ".nazwa", id); }
    public List<String> desc(String id) { return plugin.getConfig().getStringList("ulepszenia." + id + ".opis"); }
    public List<Integer> costs(String id) { return plugin.getConfig().getIntegerList("ulepszenia." + id + ".koszty"); }
    public List<Double> bonuses(String id) { return plugin.getConfig().getDoubleList("ulepszenia." + id + ".bonusy"); }
    public int maxLevel(String id) { return costs(id).size(); }
    public String icon(String id) { return id.equals("szybkosc") ? "ico_speed" : "ico_drop"; }

    public double bonus(String id, int level) {
        List<Double> b = bonuses(id);
        if (level <= 0 || b.isEmpty()) return 0;
        return b.get(Math.min(level, b.size()) - 1);
    }
    public int cost(String id, int nextLevel) {
        List<Integer> c = costs(id);
        if (nextLevel < 1 || nextLevel > c.size()) return 0;
        return c.get(nextLevel - 1);
    }
    public int level(Player p, String id) { return plugin.store.level(p.getUniqueId(), id); }

    /** @return true gdy zakupiono. */
    public boolean buy(Player p, String id) {
        int lvl = level(p, id);
        if (lvl >= maxLevel(id)) { plugin.msg(p, "ulepszenie-max"); return false; }
        int cost = cost(id, lvl + 1);
        int have = plugin.currency.balance(p);
        if (have < cost) { plugin.msg(p, "nie-stac", "koszt", cost, "masz", have); return false; }
        plugin.currency.take(p, cost);
        plugin.store.setLevel(p.getUniqueId(), id, lvl + 1);
        plugin.store.save();
        refresh(p);
        plugin.msg(p, "ulepszenie-kupione", "nazwa", Txt.rep(name(id)), "poziom", lvl + 1);
        if (!plugin.inEventWorld(p)) plugin.msg(p, "ulepszenie-swiat", "swiat", plugin.worldName());
        return true;
    }

    /** Mnożnik dropu Pierników – tylko na świecie eventowym. */
    public double dropMultiplier(Player p) {
        if (!plugin.inEventWorld(p)) return 1.0;
        return 1.0 + bonus("drop", level(p, "drop")) / 100.0;
    }

    /** Włącza/wyłącza bonus prędkości zależnie od świata gracza. */
    public void refresh(Player p) {
        AttributeInstance a = p.getAttribute(Attribute.MOVEMENT_SPEED);
        if (a == null) return;
        for (AttributeModifier m : List.copyOf(a.getModifiers())) if (speedKey.equals(m.getKey())) a.removeModifier(m);
        if (!plugin.inEventWorld(p)) return;
        double b = bonus("szybkosc", level(p, "szybkosc"));
        if (b > 0) a.addModifier(new AttributeModifier(speedKey, b / 100.0, AttributeModifier.Operation.MULTIPLY_SCALAR_1, EquipmentSlotGroup.ANY));
    }
    public void refreshAll() { for (Player p : plugin.getServer().getOnlinePlayers()) refresh(p); }
    public void removeAll() {
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            AttributeInstance a = p.getAttribute(Attribute.MOVEMENT_SPEED);
            if (a != null) for (AttributeModifier m : List.copyOf(a.getModifiers())) if (speedKey.equals(m.getKey())) a.removeModifier(m);
        }
    }

    @EventHandler public void onJoin(PlayerJoinEvent e) { refresh(e.getPlayer()); }
    @EventHandler public void onWorld(PlayerChangedWorldEvent e) { refresh(e.getPlayer()); }
    @EventHandler public void onQuit(PlayerQuitEvent e) {
        AttributeInstance a = e.getPlayer().getAttribute(Attribute.MOVEMENT_SPEED);
        if (a != null) for (AttributeModifier m : List.copyOf(a.getModifiers())) if (speedKey.equals(m.getKey())) a.removeModifier(m);
    }
    @EventHandler public void onRespawn(PlayerRespawnEvent e) {
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> refresh(e.getPlayer()), 2L);
    }
}

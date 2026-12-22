package pl.firestar.event;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.Random;

/** FIRESTAR.PL – Event świąteczny. */
public final class FireStarEvent extends JavaPlugin {
    public static FireStarEvent inst;

    public Items items;
    public PlayerStore store;
    public Currency currency;
    public LootTable loot;
    public Upgrades upgrades;
    public ChestManager chests;
    public MobManager mobs;
    public PackHost pack;
    public ElfNpc elves;

    private boolean running;
    private boolean lpPresent;
    private File stateFile;
    private final Random rnd = new Random();

    @Override public void onEnable() {
        inst = this;
        saveDefaultConfig();
        reloadConfig();
        getConfig().options().copyDefaults(true);
        saveConfig();
        reloadConfig();

        stateFile = new File(getDataFolder(), "stan.yml");
        running = stateFile.exists() && YamlConfiguration.loadConfiguration(stateFile).getBoolean("event-dziala", false);
        lpPresent = getServer().getPluginManager().getPlugin("LuckPerms") != null;

        items = new Items(this);
        store = new PlayerStore(this);
        currency = new Currency(this);
        loot = new LootTable(this);
        upgrades = new Upgrades(this);
        chests = new ChestManager(this);
        mobs = new MobManager(this);
        elves = new ElfNpc(this);
        pack = new PackHost(this);

        var pm = getServer().getPluginManager();
        pm.registerEvents(upgrades, this);
        pm.registerEvents(chests, this);
        pm.registerEvents(mobs, this);
        pm.registerEvents(elves, this);
        pm.registerEvents(pack, this);
        pm.registerEvents(new SnowListener(this), this);
        pm.registerEvents(new Menus.Listener(), this);

        EventCommand cmd = new EventCommand(this);
        var c = getCommand("event");
        if (c != null) { c.setExecutor(cmd); c.setTabCompleter(cmd); }

        pack.start();
        chests.start();
        mobs.start();
        elves.start();
        upgrades.refreshAll();
        getServer().getScheduler().runTaskTimer(this, store::save, 1200L, 1200L);
        getLogger().info("FireStarEvent włączony. Event " + (running ? "TRWA" : "zatrzymany") + ".");
    }

    @Override public void onDisable() {
        if (chests != null) { chests.flushAll(); chests.removeEntities(); }
        if (mobs != null) mobs.removeAll();
        if (elves != null) elves.removeEntities();
        if (upgrades != null) upgrades.removeAll();
        if (pack != null) pack.stop();
        if (store != null) store.save();
    }

    public void reloadAll() {
        reloadConfig();
        getConfig().options().copyDefaults(true);
        saveConfig();
        reloadConfig();
        chests.refreshAll();
        mobs.respawnAll();
        elves.removeEntities();
        upgrades.refreshAll();
    }

    /** Korekta obrotu modeli w ItemDisplay (klient obraca je o 180 stopni). */
    public org.joml.Quaternionf modelFix() {
        return new org.joml.Quaternionf().rotationY((float) Math.toRadians(getConfig().getDouble("obrot-modeli", 180)));
    }

    // ---------- stan eventu ----------
    public boolean running() { return running; }
    public void setRunning(boolean v) {
        running = v;
        YamlConfiguration y = new YamlConfiguration();
        y.set("event-dziala", v);
        try { y.save(stateFile); } catch (IOException e) { getLogger().warning("Nie można zapisać stan.yml"); }
        if (v) mobs.respawnAll(); else mobs.removeAll();
        World w = eventWorld();
        if (w != null) for (Player p : w.getPlayers()) msg(p, v ? "event-start" : "event-stop");
    }

    // ---------- świat / ranga ----------
    public String worldName() { return getConfig().getString("swiat", "eventswiateczny"); }
    public World eventWorld() { return Bukkit.getWorld(worldName()); }
    public boolean inEventWorld(Entity e) { return e.getWorld().getName().equalsIgnoreCase(worldName()); }

    public boolean isSanta(Player p) {
        String g = getConfig().getString("ranga-santa.grupa", "santa");
        if (lpPresent) {
            try { return LuckPermsHook.inGroup(p, g); } catch (Throwable ignored) {}
        }
        return p.hasPermission("group." + g);
    }
    public double snowMultiplier(Player p) {
        return isSanta(p) ? Math.max(1.0, getConfig().getDouble("ranga-santa.mnoznik-sniezek", 3.0)) : 1.0;
    }
    public int rollWithMultiplier(int base, double mult) {
        double v = base * mult; int n = (int) v;
        if (rnd.nextDouble() < v - n) n++;
        return n;
    }

    // ---------- wiadomości ----------
    public String raw(String key, Object... kv) {
        return Txt.rep(getConfig().getString("wiadomosci." + key, key), kv);
    }
    public Component m(String key, Object... kv) {
        return Txt.c(getConfig().getString("wiadomosci.prefix", "") + raw(key, kv));
    }
    public void msg(CommandSender s, String key, Object... kv) { s.sendMessage(m(key, kv)); }
    public void broadcastWorld(Component c) {
        World w = eventWorld();
        if (w != null) for (Player p : w.getPlayers()) p.sendMessage(c);
    }
}

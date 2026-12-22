package pl.firestar.event;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.util.*;

/** Skrzynki-prezenty na mapie: LPM/PPM = podgląd, Shift+PPM = otwarcie z animacją. */
public final class ChestManager implements Listener {
    public static final class Placed {
        public final int id; public final ChestType type; public final boolean preview; public final Location loc;
        public List<String> holo;
        ItemDisplay body; Interaction hit; TextDisplay text; boolean busy;
        Placed(int id, ChestType type, boolean preview, Location loc) { this.id = id; this.type = type; this.preview = preview; this.loc = loc; }
    }

    private final FireStarEvent plugin;
    private final File file;
    private final NamespacedKey KEY;
    private final List<Placed> chests = new ArrayList<>();
    private final Set<Entity> temp = new HashSet<>();
    private final Map<UUID, Runnable> pending = new HashMap<>();
    private final Map<UUID, Long> cooldown = new HashMap<>();
    private final Random rnd = new Random();

    public ChestManager(FireStarEvent plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "skrzynki.yml");
        this.KEY = new NamespacedKey(plugin, "fs_chest");
    }

    public void start() {
        load();
        Bukkit.getScheduler().runTaskTimer(plugin, this::ensure, 20L, 60L);
    }
    private void load() {
        chests.clear();
        if (!file.exists()) return;
        ConfigurationSection s = YamlConfiguration.loadConfiguration(file).getConfigurationSection("skrzynki");
        if (s == null) return;
        for (String k : s.getKeys(false)) {
            ChestType t = ChestType.byId(s.getString(k + ".typ", ""));
            Location l = s.getLocation(k + ".miejsce");
            if (t == null || l == null) continue;
            Placed p = new Placed(Integer.parseInt(k), t, s.getBoolean(k + ".podglad"), l);
            if (s.isList(k + ".hologram")) p.holo = new ArrayList<>(s.getStringList(k + ".hologram"));
            chests.add(p);
        }
    }
    private void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (Placed p : chests) {
            String b = "skrzynki." + p.id;
            y.set(b + ".typ", p.type.id); y.set(b + ".podglad", p.preview); y.set(b + ".miejsce", p.loc);
            if (p.holo != null) y.set(b + ".hologram", p.holo);
        }
        try { y.save(file); } catch (IOException e) { plugin.getLogger().warning("Nie można zapisać skrzynki.yml"); }
    }

    public List<Placed> all() { return chests; }
    public Placed byId(int id) { for (Placed p : chests) if (p.id == id) return p; return null; }

    public Placed place(ChestType type, boolean preview, Location loc) {
        int id = chests.stream().mapToInt(p -> p.id).max().orElse(0) + 1;
        Placed p = new Placed(id, type, preview, loc);
        chests.add(p); save(); spawn(p);
        return p;
    }
    public void delete(Placed p) { despawn(p); chests.remove(p); save(); }

    public Placed nearest(Location l, boolean preview, double radius) {
        Placed best = null; double bd = radius * radius;
        for (Placed p : chests) {
            if (p.preview != preview || p.loc.getWorld() != l.getWorld()) continue;
            double d = p.loc.distanceSquared(l);
            if (d <= bd) { bd = d; best = p; }
        }
        return best;
    }

    // ---------- hologramy ----------
    public List<String> holoLines(Placed p) {
        if (p.holo != null) return p.holo;
        return plugin.getConfig().getStringList(p.type.path(p.preview ? "holo-podglad" : "holo"));
    }
    public void setHoloLine(Placed p, int line, String value) {
        List<String> l = new ArrayList<>(holoLines(p));
        while (l.size() < line) l.add("");
        l.set(line - 1, value);
        p.holo = l; save(); updateText(p);
    }
    public void resetHolo(Placed p) { p.holo = null; save(); updateText(p); }
    private void updateText(Placed p) {
        if (p.text == null || !p.text.isValid()) return;
        String s = Txt.rep(String.join("\n", holoLines(p)), "koszt", p.type.cost(plugin));
        if (plugin.getConfig().getBoolean("hologram-male-litery", true)) s = Txt.small(s);
        p.text.text(Txt.c(s));
    }

    // ---------- byty ----------
    private boolean loaded(Location l) { return l.getWorld() != null && l.getWorld().isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4); }
    private void ensure() {
        for (Placed p : chests)
            if (!p.busy && loaded(p.loc) && (p.hit == null || !p.hit.isValid() || !p.body.isValid())) spawn(p);
    }
    /** Obrót wokół środka podstawy prezentu. */
    private Transformation pose(float s, float roll, float lift, float grow) {
        Quaternionf r = new Quaternionf().rotationZ((float) Math.toRadians(roll));
        float g = s * grow;
        Vector3f t = r.transform(new Vector3f(0, .5f * g, 0)).add(0, lift, 0);
        return new Transformation(t, r, new Vector3f(g, g, g), plugin.modelFix());
    }
    private void spawn(Placed p) {
        despawn(p);
        if (!loaded(p.loc)) return;
        float s = (float) p.type.scale(plugin);
        Location at = p.loc.clone(); at.setPitch(0);
        p.body = at.getWorld().spawn(at, ItemDisplay.class, d -> {
            d.setItemStack(plugin.items.present(p.type, false));
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setPersistent(false);
            d.setTransformation(pose(s, 0, 0, 1));
        });
        p.hit = at.getWorld().spawn(at, Interaction.class, i -> {
            i.setInteractionWidth(s * 1.05f);
            i.setInteractionHeight(s * 1.1f);
            i.setResponsive(true);
            i.setPersistent(false);
            i.getPersistentDataContainer().set(KEY, PersistentDataType.INTEGER, p.id);
        });
        p.text = at.getWorld().spawn(at.clone().add(0, s + 0.35, 0), TextDisplay.class, t -> {
            t.setPersistent(false);
            t.setBillboard(Display.Billboard.CENTER);
            t.setShadowed(true);
            t.setLineWidth(400);
            t.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
        });
        updateText(p);
    }
    private void despawn(Placed p) {
        for (Entity e : new Entity[]{p.body, p.hit, p.text}) if (e != null) e.remove();
        p.body = null; p.hit = null; p.text = null;
    }
    public void removeEntities() {
        chests.forEach(this::despawn);
        temp.forEach(Entity::remove); temp.clear();
    }
    public void refreshAll() { for (Placed p : chests) if (!p.busy && loaded(p.loc)) spawn(p); }
    public void flushAll() { for (Runnable r : new ArrayList<>(pending.values())) r.run(); pending.clear(); }

    // ---------- kliknięcia ----------
    private Placed clicked(Entity e) {
        Integer id = e.getPersistentDataContainer().get(KEY, PersistentDataType.INTEGER);
        return id == null ? null : byId(id);
    }
    private boolean spam(Player p) {
        long now = System.currentTimeMillis();
        if (now - cooldown.getOrDefault(p.getUniqueId(), 0L) < 500) return true;
        cooldown.put(p.getUniqueId(), now);
        return false;
    }
    private void preview(Player p, Placed c) {
        p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.2f);
        new Menus.Preview(plugin, p, c.type).open();
    }

    /** PPM: podgląd, a ze Shiftem otwarcie (nie dotyczy skrzynek podglądowych). */
    @EventHandler public void onRight(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Placed c = clicked(e.getRightClicked());
        if (c == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (spam(p)) return;
        if (!p.hasPermission("firestar.event.uzywaj")) { plugin.msg(p, "brak-uprawnien"); return; }
        if (p.isSneaking() && !c.preview) open(p, c); else preview(p, c);
    }
    /** LPM: zawsze podgląd. */
    @EventHandler public void onLeft(PrePlayerAttackEntityEvent e) {
        Placed c = clicked(e.getAttacked());
        if (c == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (spam(p)) return;
        if (!p.hasPermission("firestar.event.uzywaj")) { plugin.msg(p, "brak-uprawnien"); return; }
        preview(p, c);
    }
    @EventHandler public void onQuit(PlayerQuitEvent e) {
        Runnable r = pending.remove(e.getPlayer().getUniqueId());
        if (r != null) r.run();
        cooldown.remove(e.getPlayer().getUniqueId());
    }

    // ---------- otwieranie ----------
    private void open(Player p, Placed c) {
        if (c.busy || pending.containsKey(p.getUniqueId())) { plugin.msg(p, "skrzynia-zajeta"); return; }
        if (c.body == null || !c.body.isValid()) return;
        if (plugin.loot.total(c.type) <= 0) { plugin.msg(p, "skrzynka-pusta"); return; }
        if (!plugin.items.take(p.getInventory(), c.type.itemId, 1)) {
            plugin.msg(p, "skrzynia-wymagana", "nazwa", c.type.name(plugin));
            p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 1f, 1f);
            return;
        }
        LootTable.Reward won = plugin.loot.pick(c.type);
        ItemStack prize = won.roll();
        double share = plugin.loot.share(c.type, won);
        List<ItemStack> reel = new ArrayList<>();
        for (LootTable.Reward r : plugin.loot.list(c.type)) reel.add(r.item.clone());
        Component what = Component.text(prize.getAmount() + "x ").append(
                prize.hasItemMeta() && prize.getItemMeta().hasDisplayName()
                        ? prize.getItemMeta().displayName() : Component.translatable(prize.getType().translationKey()));
        boolean[] given = {false};
        Runnable give = () -> {
            if (given[0]) return;
            given[0] = true;
            plugin.items.give(p, prize.clone());
            p.sendMessage(plugin.m("nagroda").replaceText(b -> b.matchLiteral("{nagroda}").replacement(what)));
            if (share <= plugin.getConfig().getDouble("ogloszenia.prog-rzadkiej-nagrody", 5))
                plugin.broadcastWorld(plugin.m("nagroda-rzadka", "gracz", p.getName(), "skrzynka", c.type.name(plugin))
                        .replaceText(b -> b.matchLiteral("{nagroda}").replacement(what)));
        };
        pending.put(p.getUniqueId(), give);
        c.busy = true;
        animate(p.getUniqueId(), c, reel, prize, what, give);
    }

    /** 0–50: prezent drży, nad nim losują się nagrody; 50: wybuch i otwarcie; 120: zamknięcie. */
    private void animate(UUID player, Placed c, List<ItemStack> reel, ItemStack prize, Component what, Runnable give) {
        World w = c.loc.getWorld();
        float s = (float) c.type.scale(plugin);
        ItemDisplay icon = w.spawn(c.loc.clone().add(0, s + 1.2, 0), ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.setBillboard(Display.Billboard.VERTICAL);
            d.setTransformation(iconPose(.55f));
        });
        temp.add(icon);
        if (c.text != null) c.text.text(Component.empty());
        new BukkitRunnable() {
            int t = 0, nextSwap = 0;
            TextDisplay name;
            @Override public void run() {
                boolean removed = !chests.contains(c);
                if (removed || t >= 120) {
                    give.run();
                    pending.remove(player, give);
                    icon.remove(); temp.remove(icon);
                    if (name != null) { name.remove(); temp.remove(name); }
                    c.busy = false;
                    if (!removed) {
                        w.playSound(c.loc, Sound.BLOCK_CHEST_CLOSE, 1f, 1.1f);
                        spawn(c);
                    }
                    cancel();
                    return;
                }
                ItemDisplay body = c.body;
                if (t < 50) {
                    float k = t / 50f;
                    if (t % 2 == 0 && body != null && body.isValid()) {
                        body.setInterpolationDelay(0);
                        body.setInterpolationDuration(2);
                        body.setTransformation(pose(s, ((t / 2) % 2 == 0 ? 1 : -1) * 12f * k, k * .25f, 1f + .08f * k));
                    }
                    if (t >= nextSwap && !reel.isEmpty()) {
                        icon.setItemStack(reel.get(rnd.nextInt(reel.size())));
                        w.playSound(c.loc, Sound.BLOCK_NOTE_BLOCK_PLING, .7f, .7f + k * 1.2f);
                        nextSwap = t + 2 + t / 12;
                    }
                    double a = t * .5;
                    for (int i = 0; i < 2; i++)
                        w.spawnParticle(Particle.SNOWFLAKE, c.loc.clone().add(Math.cos(a + i * Math.PI) * s * .8, k * s * 1.4, Math.sin(a + i * Math.PI) * s * .8), 2, 0, 0, 0, 0);
                } else if (t == 50) {
                    if (body != null && body.isValid()) {
                        body.setItemStack(plugin.items.present(c.type, true));
                        body.setInterpolationDelay(0);
                        body.setInterpolationDuration(4);
                        body.setTransformation(pose(s, 0, 0, 1.1f));
                    }
                    Location top = c.loc.clone().add(0, s, 0);
                    w.spawnParticle(Particle.FIREWORK, top, 80, .3, .3, .3, .18);
                    w.spawnParticle(Particle.TOTEM_OF_UNDYING, top, 40, .3, .2, .3, .35);
                    w.playSound(c.loc, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 1f, 1f);
                    w.playSound(c.loc, Sound.UI_TOAST_CHALLENGE_COMPLETE, .8f, 1.2f);
                    icon.setItemStack(prize);
                    icon.setInterpolationDelay(0);
                    icon.setInterpolationDuration(10);
                    icon.setTransformation(iconPose(1f));
                    name = w.spawn(c.loc.clone().add(0, s + 1.9, 0), TextDisplay.class, d -> {
                        d.setPersistent(false);
                        d.setBillboard(Display.Billboard.CENTER);
                        d.setShadowed(true);
                        d.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
                        d.text(Txt.c(Txt.small("&6&l★ Wygrana ★")).append(Component.newline()).append(what));
                    });
                    temp.add(name);
                    give.run();
                } else if (t % 5 == 0) {
                    w.spawnParticle(Particle.END_ROD, c.loc.clone().add(0, s * 1.2, 0), 6, .35, .25, .35, .03);
                }
                t++;
            }
        }.runTaskTimer(plugin, 0L, 1L);
    }
    private Transformation iconPose(float size) {
        return new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(size, size, size), new Quaternionf());
    }
}

package pl.firestar.event;

import org.bukkit.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.util.*;

/** Skrzynki na mapie: otwierane i podglądowe, z hologramami i animacją wieka. */
public final class ChestManager implements Listener {
    public static final class Placed {
        public final int id; public final ChestType type; public final boolean preview; public final Location loc;
        public List<String> holo;
        ItemDisplay body, lid; Interaction hit; TextDisplay text; int opening;
        Placed(int id, ChestType type, boolean preview, Location loc) { this.id = id; this.type = type; this.preview = preview; this.loc = loc; }
    }

    private final FireStarEvent plugin;
    private final File file;
    private final NamespacedKey KEY;
    private final List<Placed> chests = new ArrayList<>();
    private final Set<Entity> temp = new HashSet<>();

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

    public List<String> holoLines(Placed p) {
        if (p.holo != null) return p.holo;
        return plugin.getConfig().getStringList(p.type.path(p.preview ? "hologram-podglad" : "hologram"));
    }
    public void setHoloLine(Placed p, int line, String value) {
        List<String> l = new ArrayList<>(holoLines(p));
        while (l.size() < line) l.add("");
        l.set(line - 1, value);
        p.holo = l; save(); updateText(p);
    }
    public void resetHolo(Placed p) { p.holo = null; save(); updateText(p); }
    private void updateText(Placed p) {
        if (p.text != null && p.text.isValid())
            p.text.text(Txt.c(Txt.rep(String.join("\n", holoLines(p)), "koszt", p.type.cost(plugin))));
    }

    private boolean loaded(Location l) { return l.getWorld() != null && l.getWorld().isChunkLoaded(l.getBlockX() >> 4, l.getBlockZ() >> 4); }
    private void ensure() {
        for (Placed p : chests)
            if (loaded(p.loc) && (p.hit == null || !p.hit.isValid() || !p.body.isValid() || !p.lid.isValid())) spawn(p);
    }

    /** Obrót wieka wokół tylnego zawiasu (piksele modelu 8,11,2). */
    private Transformation lidTransform(float s, float degrees) {
        Quaternionf r = new Quaternionf().rotationX((float) Math.toRadians(degrees));
        Vector3f pivot = new Vector3f(0, 11 / 16f, -6 / 16f);
        Vector3f t = r.transform(new Vector3f(0, .5f, 0).sub(pivot)).add(pivot).mul(s);
        return new Transformation(t, r, new Vector3f(s, s, s), plugin.modelFix());
    }
    private ItemDisplay display(Location at, String model, Transformation tr) {
        ItemStack it = plugin.items.make(model, null, null, null);
        return at.getWorld().spawn(at, ItemDisplay.class, d -> {
            d.setItemStack(it);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
            d.setPersistent(false);
            d.setTransformation(tr);
        });
    }
    private void spawn(Placed p) {
        despawn(p);
        if (!loaded(p.loc)) return;
        float s = (float) p.type.scale(plugin);
        Location at = p.loc.clone(); at.setPitch(0);
        p.body = display(at, p.type.model + "_body", new Transformation(new Vector3f(0, .5f * s, 0), new Quaternionf(), new Vector3f(s, s, s), plugin.modelFix()));
        p.lid = display(at, p.type.model + "_lid", lidTransform(s, 0));
        p.hit = at.getWorld().spawn(at, Interaction.class, i -> {
            i.setInteractionWidth(s * 1.05f);
            i.setInteractionHeight(s * 1.05f);
            i.setResponsive(true);
            i.setPersistent(false);
            i.getPersistentDataContainer().set(KEY, PersistentDataType.INTEGER, p.id);
        });
        p.text = at.getWorld().spawn(at.clone().add(0, s * 1.3 + 0.2, 0), TextDisplay.class, t -> {
            t.setPersistent(false);
            t.setBillboard(Display.Billboard.CENTER);
            t.setShadowed(true);
            t.setBackgroundColor(Color.fromARGB(60, 0, 0, 0));
        });
        updateText(p);
    }
    private void despawn(Placed p) {
        for (Entity e : new Entity[]{p.body, p.lid, p.hit, p.text}) if (e != null) e.remove();
        p.body = null; p.lid = null; p.hit = null; p.text = null;
    }
    public void removeEntities() {
        chests.forEach(this::despawn);
        temp.forEach(Entity::remove); temp.clear();
    }
    public void refreshAll() { for (Placed p : chests) if (loaded(p.loc)) spawn(p); }

    // ---------- animacja ----------
    private void moveLid(Placed p, float degrees) {
        if (p.lid == null || !p.lid.isValid()) return;
        p.lid.setInterpolationDelay(0);
        p.lid.setInterpolationDuration(10);
        p.lid.setTransformation(lidTransform((float) p.type.scale(plugin), degrees));
    }
    public void openLid(Placed p) {
        p.opening++;
        moveLid(p, -105);
        p.loc.getWorld().playSound(p.loc, Sound.BLOCK_CHEST_OPEN, 1f, 1f);
        p.loc.getWorld().spawnParticle(Particle.END_ROD, p.loc.clone().add(0, 1, 0), 25, .3, .2, .3, .05);
    }
    /** Nagroda unosi się nad skrzynką, potem wieko się zamyka. */
    public void showPrize(Placed p, ItemStack prize) {
        if (loaded(p.loc)) {
            ItemDisplay d = p.loc.getWorld().spawn(p.loc.clone().add(0, .9, 0), ItemDisplay.class, x -> {
                x.setItemStack(prize);
                x.setPersistent(false);
                x.setBillboard(Display.Billboard.VERTICAL);
                x.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(.3f, .3f, .3f), new Quaternionf()));
            });
            temp.add(d);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!d.isValid()) return;
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(20);
                d.setTransformation(new Transformation(new Vector3f(0, 1.1f, 0), new Quaternionf(), new Vector3f(.8f, .8f, .8f), new Quaternionf()));
            }, 2L);
            p.loc.getWorld().spawnParticle(Particle.FIREWORK, p.loc.clone().add(0, 1.5, 0), 40, .3, .3, .3, .1);
            Bukkit.getScheduler().runTaskLater(plugin, () -> { d.remove(); temp.remove(d); }, 60L);
        }
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (--p.opening <= 0) {
                p.opening = 0; moveLid(p, 0);
                p.loc.getWorld().playSound(p.loc, Sound.BLOCK_CHEST_CLOSE, 1f, 1f);
            }
        }, 60L);
    }

    @EventHandler public void onClick(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Integer id = e.getRightClicked().getPersistentDataContainer().get(KEY, PersistentDataType.INTEGER);
        if (id == null) return;
        e.setCancelled(true);
        Placed c = byId(id);
        Player p = e.getPlayer();
        if (c == null) return;
        if (!p.hasPermission("firestar.event.uzywaj")) { plugin.msg(p, "brak-uprawnien"); return; }
        p.playSound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 1f, 1.2f);
        if (c.preview) new Menus.Preview(plugin, p, c.type, null).open();
        else new Menus.Chest(plugin, p, c).open();
    }
}

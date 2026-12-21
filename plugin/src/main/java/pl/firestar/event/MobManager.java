package pl.firestar.event;

import com.google.gson.Gson;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityCombustEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Customowe moby eventowe: niewidzialny mob (hitbox + AI) + animowany model z Display Entities. */
public final class MobManager implements Listener {
    // --- definicje z rigs.json ---
    static final class PartDef { String model; float[] pivot; String anim; float amp; float phase; }
    static final class RigDef { float height; List<PartDef> parts; }
    static final class Rigs { RigDef elf, reindeer, snowman; }

    public static final class SpawnPoint {
        public final int id; public final String mob; public final Location loc;
        UUID entity; long respawnAt;
        SpawnPoint(int id, String mob, Location loc) { this.id = id; this.mob = mob; this.loc = loc; }
    }
    private static final class Active {
        LivingEntity mob; SpawnPoint sp; RigDef def; float scale;
        final List<ItemDisplay> parts = new ArrayList<>(); final List<Float> last = new ArrayList<>();
        TextDisplay label; String lastLabel = ""; Location prev; double walk; float power;
    }

    private final FireStarEvent plugin;
    private final NamespacedKey KEY;
    private final File file;
    private final List<SpawnPoint> points = new ArrayList<>();
    private final Map<UUID, Active> active = new HashMap<>();
    private Rigs rigs;
    private int tick;
    private final Random rnd = new Random();

    public MobManager(FireStarEvent plugin) {
        this.plugin = plugin;
        this.KEY = new NamespacedKey(plugin, "fs_mob");
        this.file = new File(plugin.getDataFolder(), "spawny.yml");
    }

    public void start() {
        try (Reader r = new InputStreamReader(Objects.requireNonNull(plugin.getResource("rigs.json")), StandardCharsets.UTF_8)) {
            rigs = new Gson().fromJson(r, Rigs.class);
        } catch (Exception e) { throw new IllegalStateException("Brak rigs.json w pluginie", e); }
        load();
        Bukkit.getScheduler().runTaskTimer(plugin, this::spawnTick, 40L, 40L);
        Bukkit.getScheduler().runTaskTimer(plugin, this::animTick, 2L, 2L);
    }

    // ---------- konfiguracja ----------
    public List<String> types() {
        ConfigurationSection s = plugin.getConfig().getConfigurationSection("moby");
        return s == null ? List.of() : new ArrayList<>(s.getKeys(false));
    }
    private String path(String mob, String k) { return "moby." + mob + "." + k; }
    public String name(String mob) { return plugin.getConfig().getString(path(mob, "nazwa"), mob); }
    public String modelKey(String mob) { return plugin.getConfig().getString(path(mob, "model"), "elf"); }
    private RigDef rig(String mob) {
        return switch (modelKey(mob)) { case "reindeer" -> rigs.reindeer; case "snowman" -> rigs.snowman; default -> rigs.elf; };
    }

    // ---------- punkty spawnu ----------
    public List<SpawnPoint> points() { return points; }
    private void load() {
        points.clear();
        if (!file.exists()) return;
        ConfigurationSection s = YamlConfiguration.loadConfiguration(file).getConfigurationSection("punkty");
        if (s == null) return;
        for (String k : s.getKeys(false)) {
            Location l = s.getLocation(k + ".miejsce");
            String mob = s.getString(k + ".mob");
            if (l != null && mob != null) points.add(new SpawnPoint(Integer.parseInt(k), mob, l));
        }
    }
    private void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (SpawnPoint p : points) { y.set("punkty." + p.id + ".mob", p.mob); y.set("punkty." + p.id + ".miejsce", p.loc); }
        try { y.save(file); } catch (IOException e) { plugin.getLogger().warning("Nie można zapisać spawny.yml"); }
    }
    public SpawnPoint addPoint(String mob, Location l) {
        int id = points.stream().mapToInt(p -> p.id).max().orElse(0) + 1;
        SpawnPoint p = new SpawnPoint(id, mob, l.clone());
        points.add(p); save();
        return p;
    }
    public boolean removePoint(int id) {
        for (SpawnPoint p : points) if (p.id == id) {
            if (p.entity != null && active.containsKey(p.entity)) destroy(active.remove(p.entity), true);
            points.remove(p); save(); return true;
        }
        return false;
    }

    // ---------- spawn ----------
    private void spawnTick() {
        if (!plugin.running()) return;
        long now = System.currentTimeMillis();
        for (SpawnPoint p : points) {
            if (p.entity != null && active.containsKey(p.entity)) continue;
            if (now < p.respawnAt || !types().contains(p.mob)) continue;
            World w = p.loc.getWorld();
            if (w == null || !w.isChunkLoaded(p.loc.getBlockX() >> 4, p.loc.getBlockZ() >> 4)) continue;
            spawn(p);
        }
    }
    private void attr(LivingEntity m, Attribute a, double v) {
        AttributeInstance i = m.getAttribute(a);
        if (i != null) i.setBaseValue(v);
    }
    private void spawn(SpawnPoint p) {
        var cfg = plugin.getConfig();
        EntityType type;
        try { type = EntityType.valueOf(cfg.getString(path(p.mob, "baza"), "ZOMBIE").toUpperCase()); }
        catch (IllegalArgumentException e) { type = EntityType.ZOMBIE; }
        Entity ent = p.loc.getWorld().spawnEntity(p.loc, type);
        if (!(ent instanceof LivingEntity m)) { ent.remove(); return; }
        m.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, p.mob);
        m.setInvisible(true);
        m.setSilent(true);
        m.setPersistent(false);
        m.setRemoveWhenFarAway(false);
        m.setCanPickupItems(false);
        if (m.getEquipment() != null) m.getEquipment().clear();
        if (m instanceof Ageable a) a.setAdult();
        if (m instanceof Zombie z) z.setShouldBurnInDay(false);
        if (m.getVehicle() != null) m.getVehicle().remove();
        double hp = Math.max(1, Math.min(2048, cfg.getDouble(path(p.mob, "hp"), 20)));
        attr(m, Attribute.MAX_HEALTH, hp);
        m.setHealth(hp);
        attr(m, Attribute.ATTACK_DAMAGE, cfg.getDouble(path(p.mob, "obrazenia"), 3));
        attr(m, Attribute.MOVEMENT_SPEED, cfg.getDouble(path(p.mob, "predkosc"), 0.25));
        attr(m, Attribute.SCALE, cfg.getDouble(path(p.mob, "skala-hitboxa"), 1.0));

        Active a = new Active();
        a.mob = m; a.sp = p; a.def = rig(p.mob);
        a.scale = (float) cfg.getDouble(path(p.mob, "skala-modelu"), 1.0);
        a.prev = m.getLocation();
        Location at = flat(m.getLocation());
        for (PartDef d : a.def.parts) {
            ItemStack stack = plugin.items.make(d.model, null, null, null);
            ItemDisplay disp = m.getWorld().spawn(at, ItemDisplay.class, x -> {
                x.setItemStack(stack);
                x.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                x.setPersistent(false);
                x.setTeleportDuration(2);
                x.setTransformation(transform(d, 0, a.scale, 0));
            });
            a.parts.add(disp); a.last.add(0f);
        }
        a.label = m.getWorld().spawn(labelLoc(a), TextDisplay.class, t -> {
            t.setPersistent(false);
            t.setBillboard(Display.Billboard.CENTER);
            t.setShadowed(true);
            t.setBackgroundColor(Color.fromARGB(70, 0, 0, 0));
            t.setTeleportDuration(2);
        });
        updateLabel(a);
        p.entity = m.getUniqueId();
        active.put(m.getUniqueId(), a);
    }
    private static Location flat(Location l) { Location c = l.clone(); c.setPitch(0); return c; }
    private Location labelLoc(Active a) { return a.mob.getLocation().add(0, a.def.height / 16.0 * a.scale + 0.15, 0); }

    /** Obrót części wokół punktu zawieszenia (pivot w pikselach modelu; stopy = y 0). */
    private Transformation transform(PartDef d, float angle, float s, float lift) {
        Quaternionf r = new Quaternionf();
        float rad = (float) Math.toRadians(angle);
        if ("armz".equals(d.anim) || "wobble".equals(d.anim)) r.rotationZ(rad); else r.rotationX(rad);
        Vector3f p = new Vector3f((d.pivot[0] - 8) / 16f, d.pivot[1] / 16f, (d.pivot[2] - 8) / 16f);
        Vector3f t = r.transform(new Vector3f(0, .5f, 0).sub(p)).add(p).mul(s).add(0, lift, 0);
        return new Transformation(t, r, new Vector3f(s, s, s), plugin.modelFix());
    }

    private void animTick() {
        tick++;
        Iterator<Active> it = active.values().iterator();
        while (it.hasNext()) {
            Active a = it.next();
            LivingEntity m = a.mob;
            if (!m.isValid() || m.isDead()) { destroy(a, false); a.sp.entity = null; it.remove(); continue; }
            Location now = m.getLocation();
            double dist = now.getWorld() == a.prev.getWorld() ? Math.hypot(now.getX() - a.prev.getX(), now.getZ() - a.prev.getZ()) : 0;
            a.prev = now;
            a.walk += Math.min(dist, 0.6) * 7;
            a.power += ((float) Math.min(1, dist * 8) - a.power) * 0.4f;
            boolean attacking = m instanceof Mob mob && mob.getTarget() != null && mob.getTarget().getWorld() == m.getWorld()
                    && mob.getTarget().getLocation().distanceSquared(now) < 6.25;
            Location at = flat(now);
            for (int i = 0; i < a.parts.size(); i++) {
                PartDef d = a.def.parts.get(i);
                ItemDisplay disp = a.parts.get(i);
                if (!disp.isValid()) continue;
                disp.teleport(at);
                float ang = 0, lift = 0;
                float swing = (float) Math.sin(a.walk) * a.power;
                switch (d.anim) {
                    case "legx" -> ang = swing * d.amp * d.phase;
                    case "armx" -> ang = attacking ? -70 + (float) Math.sin(tick * 0.8) * 20 : -swing * d.amp * d.phase;
                    case "armz" -> ang = (float) Math.sin(tick * (attacking ? 0.9 : 0.2)) * d.amp * d.phase * (attacking || a.power > .1f ? 1f : .35f);
                    case "wobble" -> ang = swing * d.amp;
                    case "bob" -> lift = Math.abs(swing) * 0.05f;
                    default -> {}
                }
                float key = ang + lift * 1000;
                if (Math.abs(key - a.last.get(i)) > 0.6f) {
                    a.last.set(i, key);
                    disp.setInterpolationDelay(0);
                    disp.setInterpolationDuration(2);
                    disp.setTransformation(transform(d, ang, a.scale, lift));
                }
            }
            if (a.label.isValid()) a.label.teleport(labelLoc(a));
            if (tick % 3 == 0) updateLabel(a);
        }
    }

    private void updateLabel(Active a) {
        AttributeInstance mh = a.mob.getAttribute(Attribute.MAX_HEALTH);
        double max = mh == null ? 20 : mh.getValue(), hp = Math.max(0, a.mob.getHealth());
        String text = String.join("\n", plugin.getConfig().getStringList("naglowek-moba"));
        text = Txt.rep(text, "nazwa", name(a.sp.mob), "hp", (long) Math.ceil(hp), "maxhp", (long) Math.ceil(max), "pasek", Txt.bar(hp / max, 12));
        if (!text.equals(a.lastLabel)) { a.lastLabel = text; a.label.text(Txt.c(text)); }
    }

    private void destroy(Active a, boolean removeMob) {
        if (a == null) return;
        a.parts.forEach(Entity::remove);
        if (a.label != null) a.label.remove();
        if (removeMob && a.mob.isValid()) a.mob.remove();
    }
    public void removeAll() {
        for (Active a : active.values()) { destroy(a, true); a.sp.entity = null; }
        active.clear();
    }
    public void respawnAll() {
        removeAll();
        for (SpawnPoint p : points) p.respawnAt = 0;
    }

    // ---------- zdarzenia ----------
    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        Active a = active.get(e.getEntity().getUniqueId());
        if (a == null) return;
        Sound s = switch (modelKey(a.sp.mob)) {
            case "reindeer" -> Sound.ENTITY_HORSE_HURT; case "snowman" -> Sound.ENTITY_SNOW_GOLEM_HURT; default -> Sound.ENTITY_VILLAGER_HURT; };
        e.getEntity().getWorld().playSound(e.getEntity().getLocation(), s, .8f, 1.3f);
        Bukkit.getScheduler().runTask(plugin, () -> { if (a.mob.isValid() && a.label.isValid()) updateLabel(a); });
    }

    @EventHandler public void onCombust(EntityCombustEvent e) {
        if (active.containsKey(e.getEntity().getUniqueId())) e.setCancelled(true);
    }

    @EventHandler public void onDeath(EntityDeathEvent e) {
        String mob = e.getEntity().getPersistentDataContainer().get(KEY, PersistentDataType.STRING);
        if (mob == null) return;
        e.getDrops().clear();
        e.setDroppedExp(0);
        Active a = active.remove(e.getEntity().getUniqueId());
        if (a != null) {
            destroy(a, false);
            a.sp.entity = null;
            a.sp.respawnAt = System.currentTimeMillis() + plugin.getConfig().getLong(path(mob, "respawn"), 30) * 1000L;
        }
        Location l = e.getEntity().getLocation().add(0, 1, 0);
        l.getWorld().spawnParticle(Particle.SNOWFLAKE, l, 30, .4, .6, .4, .05);
        Player killer = e.getEntity().getKiller();
        if (killer == null) return;
        int pierniki = plugin.rollWithMultiplier(range(path(mob, "drop-pierniki")), plugin.upgrades.dropMultiplier(killer));
        if (pierniki > 0) {
            plugin.currency.give(killer, pierniki);
            killer.sendActionBar(Txt.c(plugin.raw("pierniki-zdobyte", "ilosc", pierniki)));
            killer.playSound(killer.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, .7f, 1.4f);
        }
        int snow = plugin.rollWithMultiplier(range(path(mob, "drop-sniezki")), plugin.snowMultiplier(killer));
        if (snow > 0) l.getWorld().dropItemNaturally(l, new ItemStack(Material.SNOWBALL, snow));
    }
    private int range(String path) {
        int min = Math.max(0, plugin.getConfig().getInt(path + ".min", 0));
        int max = Math.max(min, plugin.getConfig().getInt(path + ".max", min));
        return min + rnd.nextInt(max - min + 1);
    }
}

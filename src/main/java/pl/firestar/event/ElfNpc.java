package pl.firestar.event;

import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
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

/** Stojący elf od wymiany: obraca się za graczem, po kliknięciu otwiera GUI wymiany. */
public final class ElfNpc implements Listener {
    private static final String[] PARTS = {"elf_body", "elf_head", "elf_arm_a", "elf_arm_b", "elf_leg_a", "elf_leg_b"};
    private static final class Elf {
        final Location home; final List<ItemDisplay> parts = new ArrayList<>(); Interaction hit; TextDisplay text; float yaw;
        Elf(Location home) { this.home = home; this.yaw = home.getYaw(); }
    }
    private final FireStarEvent plugin;
    private final File file;
    private final NamespacedKey KEY;
    private final List<Elf> elves = new ArrayList<>();

    public ElfNpc(FireStarEvent plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "elfy.yml");
        this.KEY = new NamespacedKey(plugin, "fs_elf");
    }
    public void start() {
        if (file.exists()) {
            ConfigurationSection s = YamlConfiguration.loadConfiguration(file).getConfigurationSection("elfy");
            if (s != null) for (String k : s.getKeys(false)) {
                Location l = s.getLocation(k);
                if (l != null) elves.add(new Elf(l));
            }
        }
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 2L);
    }
    private void save() {
        YamlConfiguration y = new YamlConfiguration();
        for (int i = 0; i < elves.size(); i++) y.set("elfy." + i, elves.get(i).home);
        try { y.save(file); } catch (IOException e) { plugin.getLogger().warning("Nie można zapisać elfy.yml"); }
    }
    public void add(Location l) {
        Location c = l.clone(); c.setPitch(0);
        elves.add(new Elf(c)); save();
    }
    public boolean removeNearest(Location l) {
        Elf best = null; double bd = 36;
        for (Elf e : elves) if (e.home.getWorld() == l.getWorld() && e.home.distanceSquared(l) <= bd) { best = e; bd = e.home.distanceSquared(l); }
        if (best == null) return false;
        despawn(best); elves.remove(best); save();
        return true;
    }
    private void spawn(Elf e) {
        despawn(e);
        float s = (float) plugin.getConfig().getDouble("elf-wymiana.skala", 1.0);
        Location at = e.home.clone(); at.setYaw(e.yaw);
        for (String model : PARTS) {
            ItemStack it = plugin.items.make(model, null, null, null);
            e.parts.add(at.getWorld().spawn(at, ItemDisplay.class, d -> {
                d.setItemStack(it);
                d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                d.setPersistent(false);
                d.setTeleportDuration(3);
                d.setTransformation(new Transformation(new Vector3f(0, .5f * s, 0), new Quaternionf(), new Vector3f(s, s, s), plugin.modelFix()));
            }));
        }
        e.hit = at.getWorld().spawn(at, Interaction.class, i -> {
            i.setInteractionWidth(.9f * s);
            i.setInteractionHeight(1.8f * s);
            i.setResponsive(true);
            i.setPersistent(false);
            i.getPersistentDataContainer().set(KEY, PersistentDataType.BYTE, (byte) 1);
        });
        e.text = at.getWorld().spawn(at.clone().add(0, 1.95 * s, 0), TextDisplay.class, t -> {
            t.setPersistent(false);
            t.setBillboard(Display.Billboard.CENTER);
            t.setShadowed(true);
            t.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
            String text = String.join("\n", plugin.getConfig().getStringList("elf-wymiana.hologram"));
            if (plugin.getConfig().getBoolean("hologram-male-litery", true)) text = Txt.small(text);
            t.text(Txt.c(text));
        });
    }
    private void despawn(Elf e) {
        e.parts.forEach(Entity::remove); e.parts.clear();
        if (e.hit != null) e.hit.remove();
        if (e.text != null) e.text.remove();
        e.hit = null; e.text = null;
    }
    public void removeEntities() { elves.forEach(this::despawn); }

    private void tick() {
        double range = plugin.getConfig().getDouble("elf-wymiana.zasieg", 12);
        for (Elf e : elves) {
            World w = e.home.getWorld();
            if (w == null || !w.isChunkLoaded(e.home.getBlockX() >> 4, e.home.getBlockZ() >> 4)) continue;
            if (e.hit == null || !e.hit.isValid() || e.parts.isEmpty() || !e.parts.get(0).isValid()) spawn(e);
            Player near = null; double bd = range * range;
            for (Player p : w.getPlayers()) {
                double d = p.getLocation().distanceSquared(e.home);
                if (d < bd && p.getGameMode() != GameMode.SPECTATOR) { bd = d; near = p; }
            }
            if (near == null) continue;
            float target = (float) Math.toDegrees(Math.atan2(-(near.getLocation().getX() - e.home.getX()), near.getLocation().getZ() - e.home.getZ()));
            float diff = ((target - e.yaw) % 360 + 540) % 360 - 180;
            if (Math.abs(diff) < 2) continue;
            e.yaw += Math.max(-18, Math.min(18, diff));
            Location at = e.home.clone(); at.setYaw(e.yaw);
            e.parts.forEach(d -> d.teleport(at));
        }
    }

    private void use(Player p) {
        if (!p.hasPermission("firestar.event.uzywaj")) { plugin.msg(p, "brak-uprawnien"); return; }
        p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_TRADE, 1f, 1.4f);
        new Menus.Exchange(plugin, p).open();
    }
    private boolean isElf(Entity e) { return e.getPersistentDataContainer().has(KEY, PersistentDataType.BYTE); }
    @EventHandler public void onRight(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND || !isElf(e.getRightClicked())) return;
        e.setCancelled(true);
        use(e.getPlayer());
    }
    @EventHandler public void onLeft(PrePlayerAttackEntityEvent e) {
        if (!isElf(e.getAttacked())) return;
        e.setCancelled(true);
        use(e.getPlayer());
    }
}

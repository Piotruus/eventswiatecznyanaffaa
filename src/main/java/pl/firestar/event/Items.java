package pl.firestar.event;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;

/** Fabryka customowych przedmiotów (modele z resource packa przez item_model). */
public final class Items {
    private final FireStarEvent plugin;
    public final NamespacedKey KEY;

    public Items(FireStarEvent plugin) {
        this.plugin = plugin;
        this.KEY = new NamespacedKey(plugin, "fs_item");
    }

    public ItemStack make(String model, Component name, List<Component> lore, String id) {
        ItemStack it = new ItemStack(Material.PAPER);
        ItemMeta m = it.getItemMeta();
        NamespacedKey nk = NamespacedKey.fromString("firestar:" + model);
        if (nk != null) m.setItemModel(nk);
        if (name != null) m.displayName(name);
        if (lore != null && !lore.isEmpty()) m.lore(lore);
        if (id != null) m.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, id);
        it.setItemMeta(m);
        return it;
    }
    public ItemStack icon(String model, String name, List<Component> lore) {
        return make(model, Txt.c(name), lore, null);
    }
    public ItemStack icon(String model, String name, Component... lore) {
        return make(model, Txt.c(name), List.of(lore), null);
    }

    public ItemStack piernik(int amount) {
        var cfg = plugin.getConfig();
        ItemStack it = make("pierniczek", Txt.c(cfg.getString("waluta.nazwa", "&6&lPiernik")),
                Txt.list(cfg.getStringList("waluta.opis")), "piernik");
        it.setAmount(Math.max(1, amount));
        return it;
    }
    /** Prezent z resource packa (PAPER + CustomModelData). */
    @SuppressWarnings("deprecation")
    public ItemStack present(ChestType t, boolean open) {
        ItemStack it = new ItemStack(Material.PAPER);
        ItemMeta m = it.getItemMeta();
        m.setCustomModelData(t.cmd(plugin, open));
        it.setItemMeta(m);
        return it;
    }
    public ItemStack chestItem(ChestType t, int amount) {
        ItemStack it = present(t, false);
        ItemMeta m = it.getItemMeta();
        m.displayName(Txt.c(Txt.small(t.name(plugin))));
        List<String> lore = new java.util.ArrayList<>(t.desc(plugin));
        lore.add("");
        lore.add("&eShift + PPM &8» &fna postawionej skrzyni, aby otworzyć");
        m.lore(Txt.list(lore));
        m.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, t.itemId);
        it.setItemMeta(m);
        it.setAmount(Math.max(1, amount));
        return it;
    }

    public String idOf(ItemStack s) {
        if (s == null || !s.hasItemMeta()) return null;
        return s.getItemMeta().getPersistentDataContainer().get(KEY, PersistentDataType.STRING);
    }
    public boolean is(ItemStack s, String id) { return id.equals(idOf(s)); }

    public int count(Inventory inv, String id) {
        int n = 0;
        for (ItemStack s : inv.getStorageContents()) if (s != null && is(s, id)) n += s.getAmount();
        return n;
    }
    public boolean take(Inventory inv, String id, int n) {
        if (count(inv, id) < n) return false;
        ItemStack[] c = inv.getStorageContents();
        for (int i = 0; i < c.length && n > 0; i++) {
            ItemStack s = c[i];
            if (s == null || !is(s, id)) continue;
            int t = Math.min(n, s.getAmount());
            n -= t;
            if (t >= s.getAmount()) c[i] = null; else s.setAmount(s.getAmount() - t);
        }
        inv.setStorageContents(c);
        return true;
    }
    public void give(org.bukkit.entity.Player p, ItemStack it) {
        var left = p.getInventory().addItem(it);
        for (ItemStack l : left.values()) p.getWorld().dropItemNaturally(p.getLocation(), l);
    }
}

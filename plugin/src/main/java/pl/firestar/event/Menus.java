package pl.firestar.event;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

/** Wszystkie GUI eventu. */
public final class Menus {
    private Menus() {}
    private static final Key FONT = Key.key("firestar", "gui");
    private static Map<String, String> glyphs;
    /** Nagrody w trakcie animacji – wydawane także przy wyjściu gracza / restarcie. */
    private static final Map<UUID, List<Runnable>> pending = new HashMap<>();

    static Component title(FireStarEvent pl, String bg, String text) {
        if (glyphs == null) {
            try (var r = new InputStreamReader(Objects.requireNonNull(pl.getResource("gui-glyphs.json")), StandardCharsets.UTF_8)) {
                glyphs = new Gson().fromJson(r, new TypeToken<Map<String, String>>() {}.getType());
            } catch (Exception e) { glyphs = new HashMap<>(); }
        }
        if (!pl.getConfig().getBoolean("resourcepack.wlaczone", true)) return Txt.c(text);
        String g = glyphs.getOrDefault(bg, "");
        // -8 px do krawędzi, tło (177 px), powrót -169 px do pozycji tytułu
        return Component.text()
                .append(Component.text("\uF808" + g + "\uF880\uF820\uF808\uF801").font(FONT).color(NamedTextColor.WHITE))
                .append(Txt.c(text)).build();
    }

    public static void flush(UUID id) {
        List<Runnable> l = pending.remove(id);
        if (l != null) l.forEach(Runnable::run);
    }
    public static void flushAll() { for (UUID id : new ArrayList<>(pending.keySet())) flush(id); }

    public static final class Listener implements org.bukkit.event.Listener {
        @EventHandler public void click(InventoryClickEvent e) {
            if (!(e.getView().getTopInventory().getHolder() instanceof Menu m)) return;
            e.setCancelled(true);
            if (e.getClick() == ClickType.DOUBLE_CLICK) return;
            if (e.getClickedInventory() == e.getView().getTopInventory()) m.click(e.getSlot(), e.getClick());
        }
        @EventHandler public void drag(InventoryDragEvent e) {
            if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true);
        }
        @EventHandler public void close(InventoryCloseEvent e) {
            if (e.getInventory().getHolder() instanceof Menu m) m.closed();
        }
        @EventHandler public void quit(PlayerQuitEvent e) { flush(e.getPlayer().getUniqueId()); }
    }

    public abstract static class Menu implements InventoryHolder {
        protected final FireStarEvent pl; protected final Player p; protected final Inventory inv;
        Menu(FireStarEvent pl, Player p, int rows, String theme, String title) {
            this.pl = pl; this.p = p;
            this.inv = Bukkit.createInventory(this, rows * 9, title(pl, theme + "_" + rows, title));
        }
        @Override public Inventory getInventory() { return inv; }
        abstract void render();
        abstract void click(int slot, ClickType t);
        void closed() {}
        public void open() { render(); p.openInventory(inv); }
        boolean viewing() { return p.isOnline() && p.getOpenInventory().getTopInventory().getHolder() == this; }
        void go(Menu m) { Bukkit.getScheduler().runTask(pl, m::open); }
        void sound() { p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, .6f, 1.2f); }
        void set(int slot, String model, String name, String... lore) {
            inv.setItem(slot, pl.items.icon(model, name, Txt.list(List.of(lore))));
        }
        String g(String k) { return pl.getConfig().getString("gui." + k, k); }
    }

    static ItemStack withLore(ItemStack src, String... extra) {
        ItemStack it = src.clone();
        ItemMeta m = it.getItemMeta();
        List<Component> lore = m.lore() == null ? new ArrayList<>() : new ArrayList<>(m.lore());
        for (String s : extra) lore.add(Txt.c(s));
        m.lore(lore);
        it.setItemMeta(m);
        return it;
    }

    // ==================== SKRZYNKA ====================
    public static final class Chest extends Menu {
        private final ChestManager.Placed chest;
        private final ChestType type;
        private boolean rolling;

        Chest(FireStarEvent pl, Player p, ChestManager.Placed chest) {
            super(pl, p, 3, chest.type.bg, pl.getConfig().getString("gui.tytul-" + chest.type.id, chest.type.id));
            this.chest = chest; this.type = chest.type;
        }
        private String costText() {
            return type == ChestType.CANDY ? "&e" + type.cost(pl) + " Pierników" : "&d" + type.cost(pl) + "x Skrzynka Słodyczy";
        }
        private int owned() {
            return type == ChestType.CANDY ? pl.currency.balance(p) : pl.items.count(p.getInventory(), ChestType.CANDY.itemId);
        }
        @Override void render() {
            inv.clear();
            set(4, "pierniczek", "&6&lTwój portfel", "&7Pierniki: &e" + pl.currency.balance(p),
                    "&7Skrzynki Słodyczy: &d" + pl.items.count(p.getInventory(), ChestType.CANDY.itemId));
            inv.setItem(13, withLore(pl.items.chestItem(type, 1), "", "&7Cena: " + costText(), "&7Masz: &f" + owned()));
            set(11, "ico_open", g("przycisk-otworz"), "&7Koszt: " + costText(), "&7Masz: &f" + owned(), "", "&a▶ Kliknij, aby otworzyć");
            set(15, "ico_preview", g("przycisk-podglad"), "&7Zobacz nagrody i szanse.");
            if (type == ChestType.CANDY)
                set(20, "chest_candy_full", g("przycisk-kup-przedmiot"), "&7Cena: &e" + type.cost(pl) + " Pierników",
                        "&7Potrzebne do Skrzyni Mikołaja.", "", "&aLPM &7– 1 sztuka", "&aShift + LPM &7– 10 sztuk");
            set(22, "ico_close", g("przycisk-zamknij"));
            set(0, "ico_snow", " "); set(8, "ico_snow", " "); set(18, "ico_snow", " "); set(26, "ico_snow", " ");
        }
        @Override void click(int slot, ClickType t) {
            if (rolling) return;
            if (slot == 11) roll();
            else if (slot == 15) { sound(); go(new Preview(pl, p, type, chest)); }
            else if (slot == 22) p.closeInventory();
            else if (slot == 20 && type == ChestType.CANDY) {
                int n = t.isShiftClick() ? 10 : 1;
                int price = type.cost(pl) * n;
                int have = pl.currency.balance(p);
                if (have < price) { pl.msg(p, "nie-stac", "koszt", price, "masz", have); return; }
                pl.currency.take(p, price);
                pl.items.give(p, pl.items.chestItem(ChestType.CANDY, n));
                sound(); render();
            }
        }
        private void roll() {
            if (pl.loot.total(type) <= 0) { pl.msg(p, "skrzynka-pusta"); return; }
            int cost = type.cost(pl), have = owned();
            if (have < cost) {
                pl.msg(p, type == ChestType.CANDY ? "nie-stac" : "nie-stac-skrzynek", "koszt", cost, "masz", have);
                return;
            }
            if (type == ChestType.CANDY) pl.currency.take(p, cost);
            else pl.items.take(p.getInventory(), ChestType.CANDY.itemId, cost);
            LootTable.Reward won = pl.loot.pick(type);
            ItemStack prize = won.roll();
            double share = pl.loot.share(type, won);
            rolling = true;
            pl.chests.openLid(chest);

            List<ItemStack> seq = new ArrayList<>();
            for (int i = 0; i < 44; i++) seq.add(pl.loot.pick(type).item.clone());
            seq.set(39, prize.clone()); // końcowe okno 35..43, środek = 39

            boolean[] done = {false};
            Runnable give = () -> {
                if (done[0]) return;
                done[0] = true;
                pl.items.give(p, prize.clone());
                Component name = prize.hasItemMeta() && prize.getItemMeta().hasDisplayName()
                        ? prize.getItemMeta().displayName() : Component.translatable(prize.getType().translationKey());
                Component what = Component.text(prize.getAmount() + "x ").append(name);
                p.sendMessage(pl.m("nagroda").replaceText(b -> b.matchLiteral("{nagroda}").replacement(what)));
                if (share <= pl.getConfig().getDouble("ogloszenia.prog-rzadkiej-nagrody", 5)) {
                    pl.broadcastWorld(pl.m("nagroda-rzadka", "gracz", p.getName(), "skrzynka", type.name(pl))
                            .replaceText(b -> b.matchLiteral("{nagroda}").replacement(what)));
                }
                pl.chests.showPrize(chest, prize.clone());
            };
            pending.computeIfAbsent(p.getUniqueId(), k -> new ArrayList<>()).add(give);
            step(seq, 0, give);
        }
        private void step(List<ItemStack> seq, int t, Runnable give) {
            if (viewing()) {
                inv.clear();
                for (int i = 0; i < 9; i++) inv.setItem(9 + i, seq.get(t + i));
                set(4, "ico_snow", "&e▼"); set(22, "ico_snow", "&e▲");
                p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, .5f, .8f + t / 40f);
            }
            if (t >= 35) {
                give.run();
                List<Runnable> l = pending.get(p.getUniqueId());
                if (l != null) l.remove(give);
                if (viewing()) p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, .7f, 1.2f);
                Bukkit.getScheduler().runTaskLater(pl, () -> { rolling = false; if (viewing()) render(); }, 40L);
                return;
            }
            long delay = t < 20 ? 2 : t < 27 ? 3 : t < 31 ? 4 : t < 34 ? 6 : 9;
            Bukkit.getScheduler().runTaskLater(pl, () -> step(seq, t + 1, give), delay);
        }
    }

    // ==================== PODGLĄD ====================
    public static final class Preview extends Menu {
        private final ChestType type; private final ChestManager.Placed back; private int page;
        private final Runnable refresh = this::render;

        Preview(FireStarEvent pl, Player p, ChestType type, ChestManager.Placed back) {
            super(pl, p, 6, type.bg, pl.getConfig().getString("gui.tytul-podglad", "") + type.name(pl));
            this.type = type; this.back = back;
        }
        @Override public void open() { pl.loot.listen(refresh); super.open(); }
        @Override void closed() { pl.loot.unlisten(refresh); }
        @Override void render() {
            inv.clear();
            List<LootTable.Reward> l = pl.loot.list(type);
            int pages = Math.max(1, (l.size() + 44) / 45);
            page = Math.max(0, Math.min(page, pages - 1));
            for (int i = 0; i < 45 && page * 45 + i < l.size(); i++) {
                LootTable.Reward r = l.get(page * 45 + i);
                ItemStack it = withLore(r.item, "", "&7Szansa: &e" + Txt.pct(pl.loot.share(type, r)),
                        "&7Ilość: &f" + (r.min == r.max ? "" + r.min : r.min + "–" + r.max));
                it.setAmount(Math.max(1, Math.min(r.max, it.getMaxStackSize())));
                inv.setItem(i, it);
            }
            if (back != null) set(45, "ico_back", g("przycisk-wstecz"));
            if (page > 0) set(47, "ico_back", "&ePoprzednia strona");
            set(49, type.model + "_full", type.name(pl), "&7Nagród: &f" + l.size(), "&7Strona &f" + (page + 1) + "/" + pages);
            if (page < pages - 1) set(51, "ico_next", "&eNastępna strona");
            set(53, "ico_close", g("przycisk-zamknij"));
        }
        @Override void click(int slot, ClickType t) {
            if (slot == 45 && back != null) go(new Chest(pl, p, back));
            else if (slot == 47 && page > 0) { page--; sound(); render(); }
            else if (slot == 51 && inv.getItem(51) != null) { page++; sound(); render(); }
            else if (slot == 53) p.closeInventory();
        }
    }

    // ==================== ULEPSZENIA ====================
    public static final class Upgrade extends Menu {
        Upgrade(FireStarEvent pl, Player p) { super(pl, p, 3, "bg_green", pl.getConfig().getString("gui.tytul-ulepszenia", "")); }
        @Override void render() {
            inv.clear();
            set(4, "pierniczek", "&6&lTwoje Pierniki", "&e" + pl.currency.balance(p));
            int slot = 11;
            for (String id : Upgrades.IDS) {
                int lvl = pl.upgrades.level(p, id), max = pl.upgrades.maxLevel(id);
                List<String> lore = new ArrayList<>(pl.upgrades.desc(id));
                lore.add("");
                lore.add("&7Poziom: &f" + lvl + "&7/&f" + max);
                lore.add("&7Aktualny bonus: &a+" + Txt.num(pl.upgrades.bonus(id, lvl)) + "%");
                if (lvl < max) {
                    lore.add("&7Po ulepszeniu: &a+" + Txt.num(pl.upgrades.bonus(id, lvl + 1)) + "%");
                    lore.add("&7Koszt: &e" + pl.upgrades.cost(id, lvl + 1) + " Pierników");
                    lore.add("");
                    lore.add("&a▶ Kliknij, aby ulepszyć");
                } else { lore.add(""); lore.add("&6★ Maksymalny poziom"); }
                lore.add("&8Działa tylko na świecie " + pl.worldName());
                set(slot, pl.upgrades.icon(id), pl.upgrades.name(id), lore.toArray(new String[0]));
                slot += 4;
            }
            set(22, "ico_close", g("przycisk-zamknij"));
        }
        @Override void click(int slot, ClickType t) {
            if (slot == 22) p.closeInventory();
            else if (slot == 11 || slot == 15) {
                if (pl.upgrades.buy(p, slot == 11 ? "szybkosc" : "drop")) p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.2f);
                render();
            }
        }
    }

    // ==================== PANEL ADMINA ====================
    abstract static class AdminBase extends Menu {
        AdminBase(FireStarEvent pl, Player p, int rows, String title) {
            super(pl, p, rows, "bg_green", pl.getConfig().getString("gui.tytul-admin", "") + " &7» &f" + title);
        }
        @Override void click(int slot, ClickType t) {
            if (!p.hasPermission("firestar.event.admin")) { p.closeInventory(); return; }
            adminClick(slot, t);
        }
        abstract void adminClick(int slot, ClickType t);
        void edit(String title, String path, double[] steps, double min, double max, boolean integer, Supplier<Menu> back) {
            go(new Number(pl, p, title, () -> pl.getConfig().getDouble(path), v -> {
                if (integer) pl.getConfig().set(path, (int) Math.round(v)); else pl.getConfig().set(path, v);
                pl.saveConfig();
            }, steps, min, max, back));
        }
    }

    public static final class Admin extends AdminBase {
        Admin(FireStarEvent pl, Player p) { super(pl, p, 6, "Menu"); }
        @Override void render() {
            inv.clear();
            set(10, "chest_candy_full", ChestType.CANDY.name(pl), "&7Nagrody, szanse i cena");
            set(12, "chest_santa_full", ChestType.SANTA.name(pl), "&7Nagrody, szanse i cena");
            set(14, "ico_mob_elf", "&a&lMoby", "&7Statystyki i drop");
            set(16, "ico_speed", "&b&lUlepszenia", "&7Ceny i bonusy");
            set(28, "ico_spawn", "&c&lMiejsca spawnu", "&7Lista: &f" + pl.mobs.points().size());
            set(30, "ico_player", "&e&lPierniki graczy");
            set(32, pl.running() ? "ico_stop" : "ico_start", pl.running() ? "&c&lZatrzymaj event" : "&a&lUruchom event",
                    "&7Status: " + (pl.running() ? "&aTRWA" : "&cZATRZYMANY"));
            set(34, "ico_reload", "&9&lPrzeładuj konfigurację");
            set(37, "chest_candy_full", "&dPostaw Skrzynkę Słodyczy", "&7Na bloku, na który patrzysz.", "&eShift &7– wersja podglądowa");
            set(39, "chest_santa_full", "&cPostaw Skrzynię Mikołaja", "&7Na bloku, na który patrzysz.", "&eShift &7– wersja podglądowa");
            set(41, "ico_minus", "&cUsuń najbliższą skrzynkę", "&7LPM – zwykła, &eShift &7– podglądowa");
            set(49, "ico_close", g("przycisk-zamknij"));
        }
        @Override void adminClick(int slot, ClickType t) {
            sound();
            switch (slot) {
                case 10 -> go(new Loot(pl, p, ChestType.CANDY));
                case 12 -> go(new Loot(pl, p, ChestType.SANTA));
                case 14 -> go(new Mobs(pl, p));
                case 16 -> go(new UpgradeList(pl, p));
                case 28 -> go(new Spawns(pl, p));
                case 30 -> go(new Players(pl, p));
                case 32 -> { pl.setRunning(!pl.running()); render(); }
                case 34 -> { pl.reloadAll(); pl.msg(p, "przeladowano"); render(); }
                case 37, 39 -> { p.closeInventory(); EventCommand.placeChest(pl, p, slot == 37 ? ChestType.CANDY : ChestType.SANTA, t.isShiftClick()); }
                case 41 -> { p.closeInventory(); EventCommand.removeChest(pl, p, t.isShiftClick()); }
                case 49 -> p.closeInventory();
                default -> {}
            }
        }
    }

    static final class Loot extends AdminBase {
        private final ChestType type; private int page;
        Loot(FireStarEvent pl, Player p, ChestType type) { super(pl, p, 6, "Nagrody"); this.type = type; }
        @Override void render() {
            inv.clear();
            List<LootTable.Reward> l = pl.loot.list(type);
            page = Math.max(0, Math.min(page, Math.max(0, (l.size() - 1) / 36)));
            set(0, "ico_back", g("przycisk-wstecz"));
            set(4, "ico_coins", "&6Cena otwarcia: &e" + type.cost(pl), "&7Kliknij, aby zmienić");
            set(8, "ico_plus", "&a&lDodaj nagrodę", "&7Dodaje przedmiot, który", "&7trzymasz w głównej ręce.");
            for (int i = 0; i < 36 && page * 36 + i < l.size(); i++) {
                LootTable.Reward r = l.get(page * 36 + i);
                inv.setItem(9 + i, withLore(r.item, "", "&7Waga: &e" + Txt.num(r.chance) + " &8(" + Txt.pct(pl.loot.share(type, r)) + ")",
                        "&7Ilość: &f" + r.min + "–" + r.max, "&a▶ Kliknij, aby edytować"));
            }
            if (page > 0) set(47, "ico_back", "&ePoprzednia strona");
            if ((page + 1) * 36 < l.size()) set(51, "ico_next", "&eNastępna strona");
        }
        @Override void adminClick(int slot, ClickType t) {
            if (slot == 0) go(new Admin(pl, p));
            else if (slot == 4) edit("Cena", type.path("cena"), new double[]{1, 10, 100}, 0, 1_000_000, true, () -> { pl.chests.refreshAll(); return new Loot(pl, p, type); });
            else if (slot == 8) {
                ItemStack hand = p.getInventory().getItemInMainHand();
                if (hand.getType() == Material.AIR) return;
                pl.loot.add(type, hand, hand.getAmount()); sound(); render();
            } else if (slot == 47 && page > 0) { page--; render(); }
            else if (slot == 51 && inv.getItem(51) != null) { page++; render(); }
            else if (slot >= 9 && slot < 45) {
                int idx = page * 36 + slot - 9;
                if (idx < pl.loot.list(type).size()) go(new RewardEdit(pl, p, type, pl.loot.list(type).get(idx)));
            }
        }
    }

    static final class RewardEdit extends AdminBase {
        private final ChestType type; private final LootTable.Reward r;
        RewardEdit(FireStarEvent pl, Player p, ChestType type, LootTable.Reward r) { super(pl, p, 3, "Nagroda"); this.type = type; this.r = r; }
        @Override void render() {
            inv.clear();
            set(0, "ico_back", g("przycisk-wstecz"));
            inv.setItem(4, r.item.clone());
            set(8, "ico_close", "&c&lUsuń nagrodę");
            set(10, "ico_minus", "&cWaga -10"); set(11, "ico_minus", "&cWaga -1"); set(12, "ico_minus", "&cWaga -0,1");
            set(13, "ico_coins", "&eWaga: " + Txt.num(r.chance), "&7Realna szansa: &f" + Txt.pct(pl.loot.share(type, r)));
            set(14, "ico_plus", "&aWaga +0,1"); set(15, "ico_plus", "&aWaga +1"); set(16, "ico_plus", "&aWaga +10");
            set(19, "ico_minus", "&cMin -1", "&7Shift: -10"); set(20, "ico_gift", "&fMinimalna ilość: &e" + r.min); set(21, "ico_plus", "&aMin +1", "&7Shift: +10");
            set(23, "ico_minus", "&cMax -1", "&7Shift: -10"); set(24, "ico_gift", "&fMaksymalna ilość: &e" + r.max); set(25, "ico_plus", "&aMax +1", "&7Shift: +10");
        }
        @Override void adminClick(int slot, ClickType t) {
            int k = t.isShiftClick() ? 10 : 1;
            switch (slot) {
                case 0 -> { go(new Loot(pl, p, type)); return; }
                case 8 -> { pl.loot.list(type).remove(r); pl.loot.changed(); go(new Loot(pl, p, type)); return; }
                case 10 -> r.chance -= 10; case 11 -> r.chance -= 1; case 12 -> r.chance -= .1;
                case 14 -> r.chance += .1; case 15 -> r.chance += 1; case 16 -> r.chance += 10;
                case 19 -> r.min -= k; case 21 -> { r.min += k; r.max = Math.max(r.max, r.min); }
                case 23 -> { r.max -= k; r.min = Math.min(r.min, r.max); } case 25 -> r.max += k;
                default -> { return; }
            }
            r.chance = Math.max(0, Math.round(r.chance * 10) / 10.0);
            r.min = Math.max(1, Math.min(2304, r.min));
            r.max = Math.max(r.min, Math.min(2304, r.max));
            pl.loot.changed(); sound(); render();
        }
    }

    static final class Number extends AdminBase {
        private final String label; private final DoubleSupplier get; private final Consumer<Double> setter;
        private final double[] steps; private final double min, max; private final Supplier<Menu> back;
        Number(FireStarEvent pl, Player p, String label, DoubleSupplier get, Consumer<Double> setter, double[] steps, double min, double max, Supplier<Menu> back) {
            super(pl, p, 3, label);
            this.label = label; this.get = get; this.setter = setter; this.steps = steps; this.min = min; this.max = max; this.back = back;
        }
        private static String f(double d) { return String.valueOf(Math.round(d * 1000) / 1000.0).replaceAll("\\.0$", ""); }
        @Override void render() {
            inv.clear();
            set(0, "ico_back", g("przycisk-wstecz"));
            set(13, "ico_settings", "&f" + label + ": &e" + f(get.getAsDouble()));
            for (int i = 0; i < 3; i++) {
                set(12 - i, "ico_minus", "&c-" + f(steps[i]));
                set(14 + i, "ico_plus", "&a+" + f(steps[i]));
            }
        }
        @Override void adminClick(int slot, ClickType t) {
            if (slot == 0) { go(back.get()); return; }
            double d = 0;
            if (slot >= 10 && slot <= 12) d = -steps[12 - slot];
            else if (slot >= 14 && slot <= 16) d = steps[slot - 14];
            if (d == 0) return;
            double v = Math.max(min, Math.min(max, Math.round((get.getAsDouble() + d) * 1000) / 1000.0));
            setter.accept(v); sound(); render();
        }
    }

    static final class Mobs extends AdminBase {
        Mobs(FireStarEvent pl, Player p) { super(pl, p, 3, "Moby"); }
        @Override void render() {
            inv.clear();
            set(0, "ico_back", g("przycisk-wstecz"));
            List<String> t = pl.mobs.types();
            for (int i = 0; i < t.size() && i < 7; i++) set(10 + i, "ico_mob_" + pl.mobs.modelKey(t.get(i)), pl.mobs.name(t.get(i)), "&a▶ Edytuj statystyki");
        }
        @Override void adminClick(int slot, ClickType t) {
            if (slot == 0) go(new Admin(pl, p));
            else if (slot >= 10 && slot - 10 < pl.mobs.types().size()) go(new Mob(pl, p, pl.mobs.types().get(slot - 10)));
        }
    }

    private record Stat(int slot, String icon, String label, String key, double[] steps, double min, double max, boolean integer) {}
    private static final List<Stat> STATS = List.of(
            new Stat(10, "ico_plus", "HP", "hp", new double[]{1, 10, 100}, 1, 2048, false),
            new Stat(11, "ico_close", "Obrażenia", "obrazenia", new double[]{0.5, 1, 5}, 0, 2048, false),
            new Stat(12, "ico_speed", "Prędkość", "predkosc", new double[]{0.01, 0.05, 0.1}, 0, 1, false),
            new Stat(13, "pierniczek", "Drop Pierników MIN", "drop-pierniki.min", new double[]{1, 5, 25}, 0, 10000, true),
            new Stat(14, "pierniczek", "Drop Pierników MAX", "drop-pierniki.max", new double[]{1, 5, 25}, 0, 10000, true),
            new Stat(15, "ico_reload", "Respawn (s)", "respawn", new double[]{1, 10, 60}, 1, 86400, true),
            new Stat(16, "ico_settings", "Skala modelu", "skala-modelu", new double[]{0.05, 0.1, 0.5}, 0.2, 4, false),
            new Stat(20, "ico_snow", "Drop śnieżek MIN", "drop-sniezki.min", new double[]{1, 5, 25}, 0, 1000, true),
            new Stat(21, "ico_snow", "Drop śnieżek MAX", "drop-sniezki.max", new double[]{1, 5, 25}, 0, 1000, true));

    static final class Mob extends AdminBase {
        private final String mob;
        Mob(FireStarEvent pl, Player p, String mob) { super(pl, p, 3, "Statystyki"); this.mob = mob; }
        @Override void render() {
            inv.clear();
            set(0, "ico_back", g("przycisk-wstecz"));
            set(4, "ico_mob_" + pl.mobs.modelKey(mob), pl.mobs.name(mob));
            for (Stat s : STATS) set(s.slot, s.icon, "&f" + s.label + ": &e" + pl.getConfig().getString("moby." + mob + "." + s.key));
            set(24, "ico_reload", "&aZastosuj teraz", "&7Respawnuje wszystkie moby", "&7z nowymi statystykami.");
        }
        @Override void adminClick(int slot, ClickType t) {
            if (slot == 0) { go(new Mobs(pl, p)); return; }
            if (slot == 24) { pl.mobs.respawnAll(); sound(); return; }
            for (Stat s : STATS) if (s.slot == slot)
                edit(s.label, "moby." + mob + "." + s.key, s.steps, s.min, s.max, s.integer, () -> new Mob(pl, p, mob));
        }
    }

    static final class UpgradeList extends AdminBase {
        UpgradeList(FireStarEvent pl, Player p) { super(pl, p, 3, "Ulepszenia"); }
        @Override void render() {
            inv.clear();
            set(0, "ico_back", g("przycisk-wstecz"));
            set(11, "ico_speed", pl.upgrades.name("szybkosc"));
            set(15, "ico_drop", pl.upgrades.name("drop"));
        }
        @Override void adminClick(int slot, ClickType t) {
            if (slot == 0) go(new Admin(pl, p));
            else if (slot == 11 || slot == 15) go(new UpgradeEdit(pl, p, slot == 11 ? "szybkosc" : "drop"));
        }
    }

    static final class UpgradeEdit extends AdminBase {
        private final String id;
        UpgradeEdit(FireStarEvent pl, Player p, String id) { super(pl, p, 6, "Poziomy"); this.id = id; }
        @Override void render() {
            inv.clear();
            set(45, "ico_back", g("przycisk-wstecz"));
            for (int i = 0; i < Math.min(9, pl.upgrades.maxLevel(id)); i++) {
                set(9 + i, "ico_coins", "&ePoziom " + (i + 1) + " – koszt: " + pl.upgrades.cost(id, i + 1));
                set(27 + i, pl.upgrades.icon(id), "&aPoziom " + (i + 1) + " – bonus: " + Txt.num(pl.upgrades.bonus(id, i + 1)) + "%");
            }
            set(48, "ico_plus", "&aDodaj poziom");
            set(50, "ico_minus", "&cUsuń ostatni poziom");
        }
        private void editEntry(String key, int i, double[] steps, boolean integer) {
            String path = "ulepszenia." + id + "." + key;
            go(new Number(pl, p, "Poziom " + (i + 1), () -> pl.getConfig().getDoubleList(path).get(i), v -> {
                List<Double> l = new ArrayList<>(pl.getConfig().getDoubleList(path));
                l.set(i, v);
                pl.getConfig().set(path, integer ? l.stream().map(d -> (int) Math.round(d)).toList() : l);
                pl.saveConfig(); pl.upgrades.refreshAll();
            }, steps, 0, 1_000_000, () -> new UpgradeEdit(pl, p, id)));
        }
        @Override void adminClick(int slot, ClickType t) {
            int max = pl.upgrades.maxLevel(id);
            if (slot == 45) go(new UpgradeList(pl, p));
            else if (slot >= 9 && slot < 9 + Math.min(9, max)) editEntry("koszty", slot - 9, new double[]{1, 50, 500}, true);
            else if (slot >= 27 && slot < 27 + Math.min(9, max)) editEntry("bonusy", slot - 27, new double[]{1, 5, 25}, false);
            else if ((slot == 48 && max < 9) || (slot == 50 && max > 1)) {
                List<Integer> c = new ArrayList<>(pl.upgrades.costs(id));
                List<Double> b = new ArrayList<>(pl.upgrades.bonuses(id));
                if (slot == 48) {
                    c.add(c.isEmpty() ? 100 : c.get(c.size() - 1) * 2);
                    b.add(b.isEmpty() ? 5.0 : b.get(b.size() - 1) + 5);
                } else { c.remove(c.size() - 1); if (!b.isEmpty()) b.remove(b.size() - 1); }
                pl.getConfig().set("ulepszenia." + id + ".koszty", c);
                pl.getConfig().set("ulepszenia." + id + ".bonusy", b);
                pl.saveConfig(); pl.upgrades.refreshAll(); sound(); render();
            }
        }
    }

    static final class Spawns extends AdminBase {
        private int page;
        Spawns(FireStarEvent pl, Player p) { super(pl, p, 6, "Spawny"); }
        @Override void render() {
            inv.clear();
            var l = pl.mobs.points();
            page = Math.max(0, Math.min(page, Math.max(0, (l.size() - 1) / 45)));
            for (int i = 0; i < 45 && page * 45 + i < l.size(); i++) {
                var s = l.get(page * 45 + i);
                set(i, "ico_mob_" + pl.mobs.modelKey(s.mob), "&f#" + s.id + " " + pl.mobs.name(s.mob),
                        "&7" + (s.loc.getWorld() == null ? "?" : s.loc.getWorld().getName()) + " " + s.loc.getBlockX() + ", " + s.loc.getBlockY() + ", " + s.loc.getBlockZ(),
                        "&aLPM &7– teleport", "&cShift + PPM &7– usuń");
            }
            set(45, "ico_back", g("przycisk-wstecz"));
            List<String> t = pl.mobs.types();
            for (int i = 0; i < t.size() && i < 4; i++) set(46 + i, "ico_spawn", "&aDodaj spawn: " + pl.mobs.name(t.get(i)), "&7W Twoim obecnym miejscu.");
            if (page > 0) set(51, "ico_back", "&ePoprzednia strona");
            if ((page + 1) * 45 < l.size()) set(52, "ico_next", "&eNastępna strona");
            set(53, "ico_close", g("przycisk-zamknij"));
        }
        @Override void adminClick(int slot, ClickType t) {
            List<String> types = pl.mobs.types();
            if (slot < 45) {
                int idx = page * 45 + slot;
                if (idx >= pl.mobs.points().size()) return;
                var s = pl.mobs.points().get(idx);
                if (t == ClickType.SHIFT_RIGHT) { pl.mobs.removePoint(s.id); render(); }
                else if (t == ClickType.LEFT && s.loc.getWorld() != null) p.teleport(s.loc);
            } else if (slot == 45) go(new Admin(pl, p));
            else if (slot >= 46 && slot < 46 + Math.min(4, types.size())) { pl.mobs.addPoint(types.get(slot - 46), p.getLocation()); sound(); render(); }
            else if (slot == 51 && page > 0) { page--; render(); }
            else if (slot == 52 && inv.getItem(52) != null) { page++; render(); }
            else if (slot == 53) p.closeInventory();
        }
    }

    static final class Players extends AdminBase {
        private final List<Player> list = new ArrayList<>();
        private int page;
        Players(FireStarEvent pl, Player p) { super(pl, p, 6, "Gracze"); }
        @Override void render() {
            inv.clear(); list.clear(); list.addAll(Bukkit.getOnlinePlayers());
            page = Math.max(0, Math.min(page, Math.max(0, (list.size() - 1) / 45)));
            for (int i = 0; i < 45 && page * 45 + i < list.size(); i++) {
                Player o = list.get(page * 45 + i);
                ItemStack head = new ItemStack(Material.PLAYER_HEAD);
                SkullMeta m = (SkullMeta) head.getItemMeta();
                m.setOwningPlayer(o);
                m.displayName(Txt.c("&e" + o.getName()));
                m.lore(Txt.list(List.of("&7Pierniki: &6" + pl.currency.balance(o), "&a▶ Kliknij, aby zmienić")));
                head.setItemMeta(m);
                inv.setItem(i, head);
            }
            set(45, "ico_back", g("przycisk-wstecz"));
            if (page > 0) set(47, "ico_back", "&ePoprzednia strona");
            if ((page + 1) * 45 < list.size()) set(51, "ico_next", "&eNastępna strona");
        }
        @Override void adminClick(int slot, ClickType t) {
            if (slot == 45) go(new Admin(pl, p));
            else if (slot == 47 && page > 0) { page--; render(); }
            else if (slot == 51 && inv.getItem(51) != null) { page++; render(); }
            else if (slot < 45 && page * 45 + slot < list.size()) {
                Player o = list.get(page * 45 + slot);
                if (!o.isOnline()) { render(); return; }
                go(new Number(pl, p, "Pierniki " + o.getName(), () -> pl.currency.balance(o), v -> {
                    if (o.isOnline()) { pl.currency.set(o, (int) Math.round(v)); pl.store.save(); }
                }, new double[]{1, 50, 500}, 0, 100000, () -> new Players(pl, p)));
            }
        }
    }
}

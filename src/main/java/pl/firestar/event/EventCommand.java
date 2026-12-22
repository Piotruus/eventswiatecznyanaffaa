package pl.firestar.event;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.*;

/** /event ... */
public final class EventCommand implements CommandExecutor, TabCompleter {
    private final FireStarEvent pl;
    public EventCommand(FireStarEvent pl) { this.pl = pl; }

    static void placeChest(FireStarEvent pl, Player p, ChestType t, boolean preview) {
        Block b = p.getTargetBlockExact(6);
        Location l = b != null ? b.getLocation().add(.5, 1, .5) : p.getLocation().getBlock().getLocation().add(.5, 0, .5);
        l.setYaw(Math.round((p.getLocation().getYaw() + 180) / 90f) * 90f);
        l.setPitch(0);
        var c = pl.chests.place(t, preview, l);
        pl.msg(p, preview ? "podglad-postawiony" : "skrzynka-postawiona", "id", c.id);
    }
    static void removeChest(FireStarEvent pl, Player p, boolean preview) {
        var c = pl.chests.nearest(p.getLocation(), preview, 8);
        var target = p.getTargetEntity(8);
        if (target != null) {
            var aimed = pl.chests.nearest(target.getLocation(), preview, 0.6);
            if (aimed != null) c = aimed;
        }
        if (c == null) { pl.msg(p, "skrzynka-brak"); return; }
        pl.chests.delete(c);
        pl.msg(p, preview ? "podglad-usuniety" : "skrzynka-usunieta", "id", c.id);
    }

    @Override public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        String sub = a.length == 0 ? "pomoc" : a[0].toLowerCase();
        if (sub.equals("ulepszenia") && a.length == 1) {
            if (!(s instanceof Player p)) { pl.msg(s, "tylko-gracz"); return true; }
            if (!p.hasPermission("firestar.event.ulepszenia")) { pl.msg(s, "brak-uprawnien"); return true; }
            new Menus.Upgrade(pl, p).open();
            return true;
        }
        if (sub.equals("wymiana")) {
            if (!(s instanceof Player p)) { pl.msg(s, "tylko-gracz"); return true; }
            if (!p.hasPermission("firestar.event.uzywaj")) { pl.msg(s, "brak-uprawnien"); return true; }
            new Menus.Exchange(pl, p).open();
            return true;
        }
        if (sub.equals("paczka") && s instanceof Player p) {
            if (pl.pack.ready()) { pl.pack.send(p); pl.msg(s, "paczka-wyslana"); } else pl.msg(s, "paczka-brak");
            return true;
        }
        if (!s.hasPermission("firestar.event.admin")) { pl.msg(s, "brak-uprawnien"); return true; }
        switch (sub) {
            case "start" -> {
                if (pl.running()) pl.msg(s, "event-juz");
                else if (pl.eventWorld() == null) pl.msg(s, "brak-swiata", "swiat", pl.worldName());
                else { pl.setRunning(true); pl.msg(s, "event-start"); }
            }
            case "stop" -> {
                if (!pl.running()) pl.msg(s, "event-nie");
                else { pl.setRunning(false); pl.msg(s, "event-stop"); }
            }
            case "reload" -> { pl.reloadAll(); pl.msg(s, "przeladowano"); }
            case "admin" -> { if (s instanceof Player p) new Menus.Admin(pl, p).open(); else pl.msg(s, "tylko-gracz"); }
            case "spawn" -> spawn(s, a);
            case "mob" -> mob(s, a);
            case "skrzynka" -> chest(s, a);
            case "elf" -> {
                if (!(s instanceof Player p)) pl.msg(s, "tylko-gracz");
                else if (a.length >= 2 && a[1].equalsIgnoreCase("postaw")) { pl.elves.add(p.getLocation()); pl.msg(s, "elf-postawiony"); }
                else if (a.length >= 2 && a[1].equalsIgnoreCase("usun")) pl.msg(s, pl.elves.removeNearest(p.getLocation()) ? "elf-usuniety" : "elf-brak");
                else use(s, "/event elf <postaw|usun>");
            }
            case "podglad" -> preview(s, a);
            case "pierniki" -> money(s, a);
            case "ulepszenia" -> {
                if (a.length == 3 && a[1].equalsIgnoreCase("reset")) {
                    Player t = Bukkit.getPlayerExact(a[2]);
                    if (t == null) { pl.msg(s, "gracz-brak"); return true; }
                    Upgrades.IDS.forEach(id -> pl.store.setLevel(t.getUniqueId(), id, 0));
                    pl.store.save(); pl.upgrades.refresh(t);
                    s.sendMessage(Txt.c("&aZresetowano ulepszenia gracza &f" + t.getName()));
                } else use(s, "/event ulepszenia [reset <gracz>]");
            }
            default -> help(s);
        }
        return true;
    }

    private void use(CommandSender s, String u) { pl.msg(s, "uzycie", "uzycie", u); }
    private int num(String x) { try { return Integer.parseInt(x); } catch (NumberFormatException e) { return -1; } }
    private boolean knownMob(CommandSender s, String m) {
        if (pl.mobs.types().contains(m)) return true;
        pl.msg(s, "mob-nieznany", "lista", String.join(", ", pl.mobs.types()));
        return false;
    }

    private void spawn(CommandSender s, String[] a) {
        if (a.length >= 3 && a[1].equalsIgnoreCase("dodaj")) {
            if (!(s instanceof Player p)) { pl.msg(s, "tylko-gracz"); return; }
            String m = a[2].toLowerCase();
            if (!knownMob(s, m)) return;
            var sp = pl.mobs.addPoint(m, p.getLocation());
            pl.msg(s, "spawn-dodany", "id", sp.id, "mob", m);
        } else if (a.length >= 3 && a[1].equalsIgnoreCase("usun")) {
            int id = num(a[2]);
            if (pl.mobs.removePoint(id)) pl.msg(s, "spawn-usuniety", "id", id); else pl.msg(s, "spawn-brak");
        } else if (a.length >= 2 && a[1].equalsIgnoreCase("lista")) {
            for (var sp : pl.mobs.points())
                s.sendMessage(Txt.c("&7#&f" + sp.id + " &e" + sp.mob + " &7" + sp.loc.getBlockX() + ", " + sp.loc.getBlockY() + ", " + sp.loc.getBlockZ()));
        } else use(s, "/event spawn <dodaj <mob>|usun <id>|lista>");
    }

    private static final List<String> MOB_KEYS = List.of("hp", "obrazenia", "predkosc", "respawn", "skala-modelu", "skala-hitboxa",
            "drop-pierniki.min", "drop-pierniki.max", "drop-sniezki.min", "drop-sniezki.max");

    private void mob(CommandSender s, String[] a) {
        if (a.length >= 2 && a[1].equalsIgnoreCase("lista")) {
            for (String m : pl.mobs.types()) s.sendMessage(Txt.c("&e" + m + " &7– " + pl.mobs.name(m)));
        } else if (a.length >= 3 && a[1].equalsIgnoreCase("info")) {
            String m = a[2].toLowerCase();
            if (!knownMob(s, m)) return;
            for (String k : MOB_KEYS) s.sendMessage(Txt.c("&7" + k + ": &f" + pl.getConfig().getString("moby." + m + "." + k)));
        } else if (a.length >= 5 && a[1].equalsIgnoreCase("ustaw")) {
            String m = a[2].toLowerCase(), k = a[3].toLowerCase();
            if (!knownMob(s, m)) return;
            if (!MOB_KEYS.contains(k)) { use(s, "klucze: " + String.join(", ", MOB_KEYS)); return; }
            double v;
            try { v = Double.parseDouble(a[4].replace(',', '.')); } catch (NumberFormatException e) { pl.msg(s, "zla-liczba"); return; }
            if (!(v >= 0) || v > 1_000_000) { pl.msg(s, "zla-liczba"); return; }
            if (k.startsWith("drop") || k.equals("respawn")) pl.getConfig().set("moby." + m + "." + k, (int) v);
            else pl.getConfig().set("moby." + m + "." + k, v);
            pl.saveConfig(); pl.mobs.respawnAll();
            s.sendMessage(Txt.c("&aZapisano."));
        } else if (a.length >= 2 && a[1].equalsIgnoreCase("respawn")) { pl.mobs.respawnAll(); s.sendMessage(Txt.c("&aZrespawnowano moby.")); }
        else use(s, "/event mob <lista|info <mob>|ustaw <mob> <klucz> <wartość>|respawn>");
    }

    private void chest(CommandSender s, String[] a) {
        String act = a.length >= 2 ? a[1].toLowerCase() : "";
        if (act.equals("dac") && a.length >= 3) {
            ChestType t = ChestType.byId(a[2]);
            Player target = a.length >= 4 ? Bukkit.getPlayerExact(a[3]) : (s instanceof Player p ? p : null);
            if (t == null) { use(s, "/event skrzynka dac <slodyczy|mikolaj> [gracz] [ilość]"); return; }
            if (target == null) { pl.msg(s, "gracz-brak"); return; }
            int n = a.length >= 5 ? Math.max(1, Math.min(2304, num(a[4]))) : 1;
            pl.items.give(target, pl.items.chestItem(t, n));
            return;
        }
        if (act.equals("lista")) {
            for (var c : pl.chests.all())
                s.sendMessage(Txt.c("&7#&f" + c.id + " &e" + c.type.id + (c.preview ? " &7(podgląd)" : "") + " &7" + c.loc.getBlockX() + ", " + c.loc.getBlockY() + ", " + c.loc.getBlockZ()));
            return;
        }
        if (act.equals("holo") && a.length >= 4) {
            var c = pl.chests.byId(num(a[2]));
            if (c == null) { pl.msg(s, "skrzynka-brak"); return; }
            if (a[3].equalsIgnoreCase("reset")) { pl.chests.resetHolo(c); return; }
            int line = num(a[3]);
            if (line < 1 || line > 10 || a.length < 5) { use(s, "/event skrzynka holo <id> <1-10|reset> <tekst>"); return; }
            pl.chests.setHoloLine(c, line, String.join(" ", Arrays.copyOfRange(a, 4, a.length)));
            pl.msg(s, "holo-zmienione", "linia", line, "id", c.id);
            return;
        }
        if (!(s instanceof Player p)) { pl.msg(s, "tylko-gracz"); return; }
        if (act.equals("postaw") && a.length >= 3 && ChestType.byId(a[2]) != null) placeChest(pl, p, ChestType.byId(a[2]), false);
        else if (act.equals("usun")) removeChest(pl, p, false);
        else use(s, "/event skrzynka <postaw <typ>|usun|lista|holo <id> <linia> <tekst>|dac <typ> [gracz] [ilość]>");
    }

    private void preview(CommandSender s, String[] a) {
        if (!(s instanceof Player p)) { pl.msg(s, "tylko-gracz"); return; }
        String act = a.length >= 2 ? a[1].toLowerCase() : "";
        if (act.equals("usun")) removeChest(pl, p, true);
        else if (ChestType.byId(act) != null) placeChest(pl, p, ChestType.byId(act), true);
        else use(s, "/event podglad <slodyczy|mikolaj|usun>");
    }

    private void money(CommandSender s, String[] a) {
        if (a.length < 3) { use(s, "/event pierniki <dac|zabierz|ustaw|stan> <gracz> [ilość]"); return; }
        Player t = Bukkit.getPlayerExact(a[2]);
        if (t == null) { pl.msg(s, "gracz-brak"); return; }
        String act = a[1].toLowerCase();
        if (act.equals("stan")) { pl.msg(s, "pierniki-stan", "gracz", t.getName(), "ilosc", pl.currency.balance(t)); return; }
        int n = a.length >= 4 ? num(a[3]) : -1;
        if (n < 0 || n > 100000) { pl.msg(s, "zla-liczba"); return; }
        switch (act) {
            case "dac" -> { pl.currency.give(t, n); pl.msg(s, "pierniki-dodano", "ilosc", n, "gracz", t.getName()); }
            case "zabierz" -> {
                int real = Math.min(n, pl.currency.balance(t));
                pl.currency.take(t, real); pl.msg(s, "pierniki-zabrano", "ilosc", real, "gracz", t.getName());
            }
            case "ustaw" -> { pl.currency.set(t, n); pl.msg(s, "pierniki-ustawiono", "ilosc", n, "gracz", t.getName()); }
            default -> use(s, "/event pierniki <dac|zabierz|ustaw|stan> <gracz> [ilość]");
        }
        pl.store.save();
    }

    private void help(CommandSender s) {
        for (String l : new String[]{
                "&c&lFIRESTAR.PL &f– komendy eventu:",
                "&e/event start|stop &7– uruchom / zatrzymaj",
                "&e/event admin &7– panel administracyjny",
                "&e/event reload &7– przeładuj konfigurację",
                "&e/event spawn dodaj|usun|lista &7– miejsca spawnu",
                "&e/event mob lista|info|ustaw|respawn &7– moby",
                "&e/event skrzynka postaw|usun|lista|holo|dac &7– skrzynki",
                "&e/event podglad slodyczy|mikolaj|usun &7– skrzynki podglądowe",
                "&e/event pierniki dac|zabierz|ustaw|stan &7– waluta",
                "&e/event ulepszenia &7– ulepszenia",
                "&e/event wymiana &7– wymiana Pierników na skrzynki",
                "&e/event elf postaw|usun &7– elf od wymiany",
                "&e/event paczka &7– pobierz ponownie resource pack"}) s.sendMessage(Txt.c(l));
    }

    @Override public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        boolean admin = s.hasPermission("firestar.event.admin");
        List<String> o = new ArrayList<>();
        if (a.length == 1) {
            o.addAll(List.of("wymiana", "ulepszenia", "paczka", "pomoc"));
            if (admin) o.addAll(List.of("start", "stop", "admin", "reload", "spawn", "mob", "skrzynka", "podglad", "pierniki", "elf"));
        } else if (admin && a.length == 2) {
            switch (a[0].toLowerCase()) {
                case "spawn" -> o.addAll(List.of("dodaj", "usun", "lista"));
                case "mob" -> o.addAll(List.of("lista", "info", "ustaw", "respawn"));
                case "skrzynka" -> o.addAll(List.of("postaw", "usun", "lista", "holo", "dac"));
                case "elf" -> o.addAll(List.of("postaw", "usun"));
                case "podglad" -> o.addAll(List.of("slodyczy", "mikolaj", "usun"));
                case "pierniki" -> o.addAll(List.of("dac", "zabierz", "ustaw", "stan"));
                default -> {}
            }
        } else if (admin && a.length == 3) {
            if (a[0].equalsIgnoreCase("spawn") || a[0].equalsIgnoreCase("mob")) o.addAll(pl.mobs.types());
            else if (a[0].equalsIgnoreCase("skrzynka")) o.addAll(List.of("slodyczy", "mikolaj"));
            else if (a[0].equalsIgnoreCase("pierniki")) return null;
        } else if (admin && a.length == 4 && a[0].equalsIgnoreCase("mob")) o.addAll(MOB_KEYS);
        String pre = a[a.length - 1].toLowerCase();
        o.removeIf(x -> !x.startsWith(pre));
        return o;
    }
}

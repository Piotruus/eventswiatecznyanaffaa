package pl.firestar.event;

import org.bukkit.entity.Player;

/** Waluta eventowa – Pierniki (przedmiot lub saldo wirtualne, wg config.yml). */
public final class Currency {
    private final FireStarEvent plugin;
    public Currency(FireStarEvent plugin) { this.plugin = plugin; }

    public boolean virtual() { return "WIRTUALNY".equalsIgnoreCase(plugin.getConfig().getString("waluta.tryb", "PRZEDMIOT")); }

    public int balance(Player p) {
        return virtual() ? plugin.store.balance(p.getUniqueId()) : plugin.items.count(p.getInventory(), "piernik");
    }
    public void give(Player p, int n) {
        if (n <= 0) return;
        if (virtual()) plugin.store.setBalance(p.getUniqueId(), plugin.store.balance(p.getUniqueId()) + n);
        else {
            int left = n;
            while (left > 0) { int a = Math.min(64, left); plugin.items.give(p, plugin.items.piernik(a)); left -= a; }
        }
    }
    public boolean take(Player p, int n) {
        if (n <= 0) return true;
        if (balance(p) < n) return false;
        if (virtual()) plugin.store.setBalance(p.getUniqueId(), plugin.store.balance(p.getUniqueId()) - n);
        else plugin.items.take(p.getInventory(), "piernik", n);
        return true;
    }
    public void set(Player p, int n) {
        n = Math.max(0, n);
        int cur = balance(p);
        if (n > cur) give(p, n - cur); else take(p, cur - n);
    }
}

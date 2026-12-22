package pl.firestar.event;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Random;

/** Drop śnieżek z mnożnikiem rangi SANTA (LuckPerms). */
public final class SnowListener implements Listener {
    private final FireStarEvent plugin;
    private final Random rnd = new Random();
    public SnowListener(FireStarEvent plugin) { this.plugin = plugin; }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        var cfg = plugin.getConfig();
        if (!cfg.getBoolean("sniezki.wlaczone", true)) return;
        Player p = e.getPlayer();
        if (!plugin.inEventWorld(p)) return;
        List<String> types = cfg.getStringList("sniezki.bloki");
        if (!types.contains(e.getBlock().getType().name())) return;
        int min = cfg.getInt("sniezki.min", 1), max = Math.max(min, cfg.getInt("sniezki.max", 3));
        int base = min + rnd.nextInt(max - min + 1);
        int amount = plugin.rollWithMultiplier(base, plugin.snowMultiplier(p));
        e.setDropItems(false);
        if (amount > 0) e.getBlock().getWorld().dropItemNaturally(e.getBlock().getLocation().add(.5, .5, .5), new ItemStack(Material.SNOWBALL, amount));
    }
}

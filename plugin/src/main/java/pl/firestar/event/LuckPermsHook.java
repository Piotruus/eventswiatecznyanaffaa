package pl.firestar.event;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;
import org.bukkit.entity.Player;

/** Integracja z LuckPerms – ładowana tylko gdy plugin jest obecny. */
final class LuckPermsHook {
    private LuckPermsHook() {}
    static boolean inGroup(Player p, String group) {
        LuckPerms lp = LuckPermsProvider.get();
        User u = lp.getPlayerAdapter(Player.class).getUser(p);
        return u.getCachedData().getPermissionData().checkPermission("group." + group.toLowerCase()).asBoolean();
    }
}

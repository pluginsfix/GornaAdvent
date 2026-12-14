package pluginsfix.gornaadvent.platform;

import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

public interface TaskScheduler {

    void runGlobal(Runnable task);

    void runForPlayer(Player player, Runnable task);

    void runAsync(Runnable task);

    void cancelAll();

    static TaskScheduler create(Plugin plugin) {
        return isFolia() ? new FoliaTaskScheduler(plugin) : new PaperTaskScheduler(plugin);
    }

    private static boolean isFolia() {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }
}

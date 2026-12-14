package pluginsfix.gornaadvent.listener;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import pluginsfix.gornaadvent.advent.AdventService;

public final class AdventSessionListener implements Listener {

    private final AdventService adventService;

    public AdventSessionListener(AdventService adventService) {
        this.adventService = adventService;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        adventService.loadPlayerOnJoin(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        adventService.handlePlayerQuit(event.getPlayer().getUniqueId());
    }
}

package pluginsfix.gornaadvent.command;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import pluginsfix.gornaadvent.advent.AdventService;
import pluginsfix.gornaadvent.domain.RewardPoolType;
import pluginsfix.gornaadvent.gui.AdventMenuNavigator;
import pluginsfix.gornaadvent.text.Messages;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class AdventCommand implements CommandExecutor, TabCompleter {

    private static final String PERM_USE = "gornaadvent.use";
    private static final String PERM_RELOAD = "gornaadvent.admin.reload";
    private static final String PERM_RESET = "gornaadvent.admin.reset";

    private final AdventService adventService;
    private final AdventMenuNavigator navigator;
    private final Runnable reloadAction;

    public AdventCommand(
            AdventService adventService,
            AdventMenuNavigator navigator,
            Runnable reloadAction) {
        this.adventService = adventService;
        this.navigator = navigator;
        this.reloadAction = reloadAction;
    }

    @Override
    public boolean onCommand(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String label,
            @NotNull String[] args) {
        Messages messages = adventService.messages();
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                messages.send(sender, "player-only");
                return true;
            }
            if (!player.hasPermission(PERM_USE)) {
                messages.send(player, "no-permission");
                return true;
            }
            navigator.openCalendar(player);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "rewards" -> {
                if (!(sender instanceof Player player)) {
                    messages.send(sender, "player-only");
                    return true;
                }
                if (!player.hasPermission(PERM_USE)) {
                    messages.send(player, "no-permission");
                    return true;
                }
                navigator.openRewardsPreview(player, RewardPoolType.NORMAL);
            }
            case "reload" -> {
                if (!sender.hasPermission(PERM_RELOAD)) {
                    messages.send(sender, "no-permission");
                    return true;
                }
                reloadAction.run();
                messages.send(sender, "reloaded");
            }
            case "reset" -> {
                if (!sender.hasPermission(PERM_RESET)) {
                    messages.send(sender, "no-permission");
                    return true;
                }
                handleReset(sender, args);
            }
            default -> messages.send(sender, "help");
        }
        return true;
    }

    private void handleReset(CommandSender sender, String[] args) {
        Messages messages = adventService.messages();
        if (args.length < 2) {
            messages.send(sender, "reset-usage");
            return;
        }
        String targetName = args[1];
        Player onlineTarget = Bukkit.getPlayerExact(targetName);
        if (onlineTarget != null) {
            adventService.resetPlayerProgress(onlineTarget.getUniqueId(), () ->
                    messages.send(sender, "player-reset-done", Map.of("player", onlineTarget.getName())));
            return;
        }
        OfflinePlayer cachedTarget = Bukkit.getOfflinePlayerIfCached(targetName);
        if (cachedTarget == null || (!cachedTarget.hasPlayedBefore() && !cachedTarget.isOnline())) {
            messages.send(sender, "player-not-found", Map.of("player", targetName));
            return;
        }
        String resolvedName = cachedTarget.getName() != null ? cachedTarget.getName() : targetName;
        adventService.resetPlayerProgress(cachedTarget.getUniqueId(), () ->
                messages.send(sender, "player-reset-done", Map.of("player", resolvedName)));
    }

    @Override
    public List<String> onTabComplete(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String alias,
            @NotNull String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            List<String> suggestions = new ArrayList<>();
            if (sender.hasPermission(PERM_USE)) {
                suggestions.add("rewards");
                suggestions.add("help");
            }
            if (sender.hasPermission(PERM_RELOAD)) {
                suggestions.add("reload");
            }
            if (sender.hasPermission(PERM_RESET)) {
                suggestions.add("reset");
            }
            return suggestions.stream()
                    .filter(s -> s.startsWith(prefix))
                    .toList();
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("reset") && sender.hasPermission(PERM_RESET)) {
            String prefix = args[1].toLowerCase(Locale.ROOT);
            return Bukkit.getOnlinePlayers().stream()
                    .map(Player::getName)
                    .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                    .toList();
        }
        return List.of();
    }
}

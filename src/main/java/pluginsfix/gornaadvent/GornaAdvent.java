package pluginsfix.gornaadvent;

import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import pluginsfix.gornaadvent.advent.AdventService;
import pluginsfix.gornaadvent.command.AdventCommand;
import pluginsfix.gornaadvent.config.AdventConfig;
import pluginsfix.gornaadvent.config.YamlSynchronizer;
import pluginsfix.gornaadvent.gui.AdventMenuNavigator;
import pluginsfix.gornaadvent.hook.PlaceholderApiHook;
import pluginsfix.gornaadvent.hook.VaultEconomyHook;
import pluginsfix.gornaadvent.listener.AdventMenuListener;
import pluginsfix.gornaadvent.listener.AdventSessionListener;
import pluginsfix.gornaadvent.platform.TaskScheduler;
import pluginsfix.gornaadvent.storage.SqlClaimsRepository;
import pluginsfix.gornaadvent.text.Messages;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Level;

public final class GornaAdvent extends JavaPlugin {

    private TaskScheduler scheduler;
    private SqlClaimsRepository repository;
    private AdventService adventService;
    private Messages messages;
    private PlaceholderApiHook placeholderHook;

    @Override
    public void onEnable() {
        ensureDataFolder();
        Path dataDir = getDataFolder().toPath();

        this.messages = Messages.load(dataDir.resolve("messages.yml"), getLogger());
        AdventConfig config = loadConfig(dataDir);

        this.scheduler = TaskScheduler.create(this);
        this.repository = SqlClaimsRepository.create(config.storage());
        VaultEconomyHook economyHook = new VaultEconomyHook(this);

        this.adventService = new AdventService(
                config,
                messages,
                repository,
                economyHook,
                scheduler,
                getLogger());
        AdventMenuNavigator navigator = new AdventMenuNavigator(adventService);

        AdventCommand commandExecutor = new AdventCommand(adventService, navigator, this::reloadPluginState);
        PluginCommand adventCmd = getCommand("advent");
        if (adventCmd != null) {
            adventCmd.setExecutor(commandExecutor);
            adventCmd.setTabCompleter(commandExecutor);
        }

        Bukkit.getPluginManager().registerEvents(new AdventMenuListener(adventService, navigator), this);
        Bukkit.getPluginManager().registerEvents(new AdventSessionListener(adventService), this);

        if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            this.placeholderHook = new PlaceholderApiHook(adventService, getPluginMeta().getVersion());
            this.placeholderHook.register();
        }
    }

    @Override
    public void onDisable() {
        AdventMenuNavigator.closeAllOpenMenus();
        if (placeholderHook != null) {
            placeholderHook.unregister();
            placeholderHook = null;
        }
        if (scheduler != null) {
            scheduler.cancelAll();
        }
        if (repository != null) {
            repository.close();
        }
    }

    private void reloadPluginState() {
        AdventMenuNavigator.closeAllOpenMenus();
        messages.reload();
        AdventConfig reloadedConfig = loadConfig(getDataFolder().toPath());
        adventService.reloadConfig(reloadedConfig);
    }

    private AdventConfig loadConfig(Path dataDir) {
        try (InputStream stream = getResource("config.yml")) {
            YamlConfiguration yaml = YamlSynchronizer.loadAndSync(
                    dataDir.resolve("config.yml"),
                    stream,
                    "config-version",
                    YamlSynchronizer.CURRENT_CONFIG_VERSION);
            return AdventConfig.parse(yaml, dataDir);
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "Failed to load config.yml", e);
            throw new IllegalStateException("Failed to load config.yml", e);
        }
    }

    private void ensureDataFolder() {
        try {
            Files.createDirectories(getDataFolder().toPath());
        } catch (Exception e) {
            throw new IllegalStateException("Unable to create plugin data folder", e);
        }
    }
}

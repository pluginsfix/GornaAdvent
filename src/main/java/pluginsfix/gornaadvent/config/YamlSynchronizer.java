package pluginsfix.gornaadvent.config;

import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class YamlSynchronizer {

    public static final int CURRENT_CONFIG_VERSION = 1;
    public static final int CURRENT_MESSAGES_VERSION = 1;

    private YamlSynchronizer() {
    }

    public static YamlConfiguration loadAndSync(
            Path targetFile, InputStream defaultStream, String versionKey, int currentVersion) {
        if (defaultStream == null) {
            throw new ConfigException("Missing bundled resource for " + targetFile.getFileName());
        }
        YamlConfiguration defaults = YamlConfiguration.loadConfiguration(
                new InputStreamReader(defaultStream, StandardCharsets.UTF_8));
        if (!Files.exists(targetFile)) {
            saveYaml(defaults, targetFile);
            return defaults;
        }
        YamlConfiguration current = YamlConfiguration.loadConfiguration(targetFile.toFile());
        int fileVersion = current.getInt(versionKey, 0);
        if (fileVersion > 0 && fileVersion < currentVersion) {
            backupOldFile(targetFile, fileVersion);
        }
        boolean modified = false;
        for (String key : defaults.getKeys(true)) {
            if (!defaults.isConfigurationSection(key) && !current.contains(key)) {
                current.set(key, defaults.get(key));
                modified = true;
            }
        }
        if (fileVersion != currentVersion) {
            current.set(versionKey, currentVersion);
            modified = true;
        }
        if (modified) {
            saveYaml(current, targetFile);
        }
        return current;
    }

    private static void backupOldFile(Path targetFile, int oldVersion) {
        Path backup = targetFile.resolveSibling(targetFile.getFileName() + ".v" + oldVersion + ".bak");
        try {
            Files.copy(targetFile, backup, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new ConfigException("Failed to create backup " + backup, e);
        }
    }

    private static void saveYaml(YamlConfiguration yaml, Path targetFile) {
        try {
            Path parent = targetFile.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            yaml.save(targetFile.toFile());
        } catch (IOException e) {
            throw new ConfigException("Failed to save YAML file " + targetFile, e);
        }
    }
}

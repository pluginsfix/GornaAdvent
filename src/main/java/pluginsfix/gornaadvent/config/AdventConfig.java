package pluginsfix.gornaadvent.config;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import pluginsfix.gornaadvent.domain.CalendarMode;
import pluginsfix.gornaadvent.domain.CalendarPolicy;
import pluginsfix.gornaadvent.domain.RewardEntry;
import pluginsfix.gornaadvent.domain.RewardPoolType;
import pluginsfix.gornaadvent.domain.RewardRarity;
import pluginsfix.gornaadvent.domain.WeightedRewardPool;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class AdventConfig {

    private final boolean debugLogging;
    private final StorageSettings storage;
    private final CalendarPolicy policy;
    private final boolean joinReminderEnabled;
    private final long clickDebounceMillis;
    private final Material fillerMaterial;
    private final Material accentFillerMaterial;
    private final Map<RewardPoolType, WeightedRewardPool> pools;

    private AdventConfig(
            boolean debugLogging,
            StorageSettings storage,
            CalendarPolicy policy,
            boolean joinReminderEnabled,
            long clickDebounceMillis,
            Material fillerMaterial,
            Material accentFillerMaterial,
            Map<RewardPoolType, WeightedRewardPool> pools) {
        this.debugLogging = debugLogging;
        this.storage = storage;
        this.policy = policy;
        this.joinReminderEnabled = joinReminderEnabled;
        this.clickDebounceMillis = clickDebounceMillis;
        this.fillerMaterial = fillerMaterial;
        this.accentFillerMaterial = accentFillerMaterial;
        this.pools = pools;
    }

    public static AdventConfig parse(YamlConfiguration yaml, Path dataFolder) {
        boolean debug = yaml.getBoolean("debug-logging", false);
        StorageSettings storageSettings = parseStorage(yaml, dataFolder);
        CalendarPolicy policy = parsePolicy(yaml);
        boolean joinReminder = yaml.getBoolean("calendar.join-reminder-enabled", true);
        long clickDebounce = Math.max(50L, yaml.getLong("calendar.click-debounce-millis", 200L));
        Material filler = resolveMaterial(
                yaml.getString("gui.filler-material"), Material.BLACK_STAINED_GLASS_PANE);
        Material accent = resolveMaterial(
                yaml.getString("gui.accent-filler-material"), Material.YELLOW_STAINED_GLASS_PANE);
        Map<RewardPoolType, WeightedRewardPool> pools = parsePools(yaml);
        return new AdventConfig(debug, storageSettings, policy, joinReminder, clickDebounce, filler, accent, pools);
    }

    private static StorageSettings parseStorage(YamlConfiguration yaml, Path dataFolder) {
        String rawType = yaml.getString("storage.type");
        StorageType type = rawType == null ? StorageType.SQLITE : parseEnum(StorageType.class, rawType, "storage.type");
        String sqliteName = yaml.getString("storage.sqlite-file");
        if (sqliteName == null || sqliteName.isBlank()) {
            throw new ConfigException("storage.sqlite-file must be set");
        }
        Path sqliteFile = dataFolder.resolve(sqliteName);
        String host = requireNonBlank(yaml.getString("storage.mysql.host"), "storage.mysql.host");
        int port = yaml.getInt("storage.mysql.port", 3306);
        String database = requireNonBlank(yaml.getString("storage.mysql.database"), "storage.mysql.database");
        String username = requireNonBlank(yaml.getString("storage.mysql.username"), "storage.mysql.username");
        String password = yaml.getString("storage.mysql.password");
        if (password == null) {
            password = "";
        }
        int poolSize = Math.max(1, yaml.getInt("storage.mysql.pool-size", 6));
        long timeout = Math.max(1000L, yaml.getLong("storage.mysql.connect-timeout-millis", 5000L));
        boolean useSsl = yaml.getBoolean("storage.mysql.use-ssl", false);
        return new StorageSettings(
                type,
                sqliteFile,
                new StorageSettings.MysqlSettings(host, port, database, username, password, poolSize, timeout, useSsl));
    }

    private static CalendarPolicy parsePolicy(YamlConfiguration yaml) {
        String rawMode = requireNonBlank(yaml.getString("calendar.mode"), "calendar.mode");
        CalendarMode mode = parseEnum(CalendarMode.class, rawMode, "calendar.mode");
        int totalDays = yaml.getInt("calendar.total-days", 30);
        String rawStart = requireNonBlank(yaml.getString("calendar.season-start-date"), "calendar.season-start-date");
        LocalDate startDate = LocalDate.parse(rawStart);
        String rawZone = requireNonBlank(yaml.getString("calendar.timezone"), "calendar.timezone");
        ZoneId zoneId = ZoneId.of(rawZone);
        boolean allowMissed = yaml.getBoolean("calendar.allow-missed-claim", false);
        Set<Integer> milestones = new HashSet<>(yaml.getIntegerList("calendar.milestone-days"));
        int finaleDay = yaml.getInt("calendar.finale-day", totalDays);
        return new CalendarPolicy(mode, totalDays, startDate, zoneId, allowMissed, milestones, finaleDay);
    }

    private static Map<RewardPoolType, WeightedRewardPool> parsePools(YamlConfiguration yaml) {
        Map<RewardPoolType, WeightedRewardPool> result = new EnumMap<>(RewardPoolType.class);
        for (RewardPoolType poolType : RewardPoolType.values()) {
            String sectionPath = "rewards." + poolType.name().toLowerCase(Locale.ROOT);
            ConfigurationSection section = yaml.getConfigurationSection(sectionPath);
            if (section == null) {
                throw new ConfigException("Missing reward pool section: " + sectionPath);
            }
            List<RewardEntry> entries = new ArrayList<>();
            for (String rewardId : section.getKeys(false)) {
                ConfigurationSection rewardSection = section.getConfigurationSection(rewardId);
                if (rewardSection == null) {
                    continue;
                }
                String icon = requireNonBlank(rewardSection.getString("icon"), sectionPath + "." + rewardId + ".icon");
                String rawRarity = requireNonBlank(
                        rewardSection.getString("rarity"), sectionPath + "." + rewardId + ".rarity");
                RewardRarity rarity = parseEnum(RewardRarity.class, rawRarity, sectionPath + "." + rewardId + ".rarity");
                int weight = rewardSection.getInt("weight", 1);
                BigDecimal money = BigDecimal.valueOf(Math.max(0.0, rewardSection.getDouble("money", 0.0)));
                boolean broadcast = rewardSection.getBoolean("broadcast", false);
                List<RewardEntry.ItemGrant> items = parseItems(rewardSection.getMapList("items"));
                List<String> commands = rewardSection.getStringList("commands");
                entries.add(new RewardEntry(rewardId, icon, rarity, weight, money, broadcast, items, commands));
            }
            result.put(poolType, new WeightedRewardPool(entries));
        }
        return Map.copyOf(result);
    }

    private static List<RewardEntry.ItemGrant> parseItems(List<Map<?, ?>> rawItems) {
        List<RewardEntry.ItemGrant> items = new ArrayList<>();
        for (Map<?, ?> map : rawItems) {
            Object matObj = map.get("material");
            if (matObj == null) {
                continue;
            }
            String materialName = matObj.toString();
            int amount = 1;
            Object amountObj = map.get("amount");
            if (amountObj instanceof Number num) {
                amount = num.intValue();
            }
            items.add(new RewardEntry.ItemGrant(materialName, Math.max(1, amount)));
        }
        return items;
    }

    private static Material resolveMaterial(String name, Material fallback) {
        if (name == null || name.isBlank()) {
            return fallback;
        }
        Material mat = Material.matchMaterial(name.trim());
        return mat == null || mat.isAir() ? fallback : mat;
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> enumType, String raw, String path) {
        try {
            return Enum.valueOf(enumType, raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ConfigException("Invalid value '" + raw + "' for " + path, e);
        }
    }

    private static String requireNonBlank(String value, String path) {
        if (value == null || value.isBlank()) {
            throw new ConfigException("Missing required config key: " + path);
        }
        return value.trim();
    }

    public boolean debugLogging() {
        return debugLogging;
    }

    public StorageSettings storage() {
        return storage;
    }

    public CalendarPolicy policy() {
        return policy;
    }

    public boolean joinReminderEnabled() {
        return joinReminderEnabled;
    }

    public long clickDebounceMillis() {
        return clickDebounceMillis;
    }

    public Material fillerMaterial() {
        return fillerMaterial;
    }

    public Material accentFillerMaterial() {
        return accentFillerMaterial;
    }

    public WeightedRewardPool pool(RewardPoolType type) {
        return pools.get(type);
    }
}

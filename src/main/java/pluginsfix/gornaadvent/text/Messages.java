package pluginsfix.gornaadvent.text;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import pluginsfix.gornaadvent.config.YamlSynchronizer;
import pluginsfix.gornaadvent.domain.RewardPoolType;
import pluginsfix.gornaadvent.domain.RewardRarity;
import pluginsfix.gornaadvent.gui.HeadIcon;

import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;

public final class Messages {

    private static final String ACTION_MESSAGE = "[message] ";
    private static final String ACTION_ACTIONBAR = "[actionbar] ";
    private static final String ACTION_SOUND = "[sound] ";

    private final Path messagesFile;
    private final Logger logger;
    private YamlConfiguration yaml;
    private DateTimeFormatter dateFormatter;

    private Messages(Path messagesFile, Logger logger) {
        this.messagesFile = messagesFile;
        this.logger = logger;
    }

    public static Messages load(Path messagesFile, Logger logger) {
        Messages messages = new Messages(messagesFile, logger);
        messages.reload();
        return messages;
    }

    public synchronized void reload() {
        try (InputStream stream = Messages.class.getClassLoader().getResourceAsStream("messages.yml")) {
            this.yaml = YamlSynchronizer.loadAndSync(
                    messagesFile, stream, "messages-version", YamlSynchronizer.CURRENT_MESSAGES_VERSION);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load messages.yml", e);
        }
        String pattern = rawString("format.date-pattern");
        this.dateFormatter = pattern.isEmpty()
                ? DateTimeFormatter.ISO_LOCAL_DATE_TIME
                : DateTimeFormatter.ofPattern(pattern);
    }

    public void send(CommandSender sender, String key) {
        send(sender, key, Map.of());
    }

    public void send(CommandSender sender, String key, Map<String, String> placeholders) {
        List<String> lines = rawList("messages." + key);
        for (String line : lines) {
            String resolved = applyPlaceholders(line, placeholders);
            dispatchActionLine(sender, resolved);
        }
    }

    public void broadcast(String key, Map<String, String> placeholders) {
        List<String> lines = rawList("messages." + key);
        for (String line : lines) {
            String resolved = applyPlaceholders(line, placeholders);
            for (Player player : Bukkit.getOnlinePlayers()) {
                dispatchActionLine(player, resolved);
            }
        }
    }

    public String rarityLabel(RewardRarity rarity) {
        return rawString("rarities." + rarity.name());
    }

    public String poolLabel(RewardPoolType poolType) {
        return rawString("gui.pools." + poolType.name());
    }

    public String rewardName(String rewardId) {
        String label = rawString("rewards-names." + rewardId);
        return label.isEmpty() ? rewardId : label;
    }

    public String readyNowLabel() {
        return rawString("format.ready-now");
    }

    public String allCompletedLabel() {
        return rawString("format.all-completed");
    }

    public Component guiTitle(String key, Map<String, String> placeholders) {
        return renderLine(rawString("gui.titles." + key), placeholders);
    }

    public ButtonTemplate button(String key) {
        return sectionTemplate("gui.buttons." + key);
    }

    public String rawGuiString(String path) {
        return rawString("gui." + path);
    }

    public List<String> rawGuiList(String path) {
        return rawList("gui." + path);
    }

    public Component renderLine(String template, Map<String, String> placeholders) {
        return TextStylist.render(applyPlaceholders(template, placeholders));
    }

    public List<Component> renderLore(List<String> templates, Map<String, String> placeholders) {
        List<Component> result = new ArrayList<>(templates.size());
        for (String line : templates) {
            result.add(renderLine(line, placeholders));
        }
        return result;
    }

    public String formatMoney(BigDecimal amount) {
        DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
        symbols.setGroupingSeparator(' ');
        DecimalFormat format = new DecimalFormat("#,##0.##", symbols);
        String formatted = format.format(amount);
        String template = rawString("format.currency");
        return template.isEmpty() ? formatted : template.replace("{amount}", formatted);
    }

    public String formatDuration(Duration duration) {
        long totalSeconds = Math.max(0L, duration.getSeconds());
        long days = totalSeconds / 86400L;
        long hours = (totalSeconds % 86400L) / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;
        if (days > 0) {
            return applyPlaceholders(rawString("format.time-days-hours"), Map.of(
                    "days", Long.toString(days),
                    "hours", Long.toString(hours)));
        }
        if (hours > 0) {
            return applyPlaceholders(rawString("format.time-hours-minutes"), Map.of(
                    "hours", Long.toString(hours),
                    "minutes", Long.toString(minutes)));
        }
        if (minutes > 0) {
            return applyPlaceholders(rawString("format.time-minutes-seconds"), Map.of(
                    "minutes", Long.toString(minutes),
                    "seconds", Long.toString(seconds)));
        }
        return applyPlaceholders(rawString("format.time-seconds"), Map.of(
                "seconds", Long.toString(seconds)));
    }

    public String formatTimestamp(Instant instant) {
        return dateFormatter.format(instant.atZone(ZoneId.systemDefault()));
    }

    public void playGuiSound(Player player, String key) {
        String soundName = rawString("gui.sounds." + key);
        if (soundName.isEmpty()) {
            return;
        }
        Sound sound = Registry.SOUNDS.match(soundName.trim());
        if (sound != null) {
            player.playSound(player.getLocation(), sound, 0.7f, 1.0f);
        }
    }

    private synchronized ButtonTemplate sectionTemplate(String path) {
        ConfigurationSection section = yaml.getConfigurationSection(path);
        if (section == null) {
            return new ButtonTemplate(new HeadIcon(Material.CHEST, ""), "", List.of());
        }
        String matName = section.getString("material");
        Material material = matName == null ? Material.PLAYER_HEAD : Material.matchMaterial(matName.trim());
        if (material == null || material.isAir()) {
            material = Material.CHEST;
        }
        String base64 = section.getString("head-base64");
        HeadIcon icon = new HeadIcon(material, base64 == null ? "" : base64);
        String name = section.getString("name");
        List<String> lore = section.getStringList("lore");
        return new ButtonTemplate(icon, name == null ? "" : name, lore);
    }

    private void dispatchActionLine(CommandSender sender, String line) {
        if (line.startsWith(ACTION_MESSAGE)) {
            sender.sendMessage(TextStylist.render(stripPrefix(line, ACTION_MESSAGE)));
            return;
        }
        if (line.startsWith(ACTION_ACTIONBAR)) {
            if (sender instanceof Player player) {
                player.sendActionBar(TextStylist.render(stripPrefix(line, ACTION_ACTIONBAR)));
            }
            return;
        }
        if (line.startsWith(ACTION_SOUND)) {
            if (sender instanceof Player player) {
                String soundName = stripPrefix(line, ACTION_SOUND).trim();
                Sound sound = Registry.SOUNDS.match(soundName);
                if (sound != null) {
                    player.playSound(player.getLocation(), sound, 1.0f, 1.0f);
                } else {
                    logger.warning("Unknown sound in messages.yml: " + soundName);
                }
            }
            return;
        }
        sender.sendMessage(TextStylist.render(line));
    }

    private String stripPrefix(String line, String prefix) {
        return line.substring(prefix.length());
    }

    private String applyPlaceholders(String text, Map<String, String> placeholders) {
        if (text == null || text.isEmpty() || placeholders.isEmpty()) {
            return text == null ? "" : text;
        }
        String result = text;
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            result = result.replace("{" + entry.getKey() + "}", entry.getValue());
        }
        return result;
    }

    private synchronized String rawString(String path) {
        String value = yaml.getString(path);
        return value == null ? "" : value;
    }

    private synchronized List<String> rawList(String path) {
        return List.copyOf(yaml.getStringList(path));
    }

    public record ButtonTemplate(HeadIcon icon, String name, List<String> lore) {
    }
}

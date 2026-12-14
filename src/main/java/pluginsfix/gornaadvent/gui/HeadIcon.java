package pluginsfix.gornaadvent.gui;

import com.destroystokyo.paper.profile.PlayerProfile;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.profile.PlayerTextures;

import java.net.MalformedURLException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record HeadIcon(Material material, String base64) {

    private static final int MAX_PROFILE_CACHE = 64;
    private static final Pattern HEX_HASH_PATTERN = Pattern.compile("^[0-9a-fA-F]{32,128}$");
    private static final Pattern TEXTURE_URL_PATTERN = Pattern.compile("\"url\"\\s*:\\s*\"([^\"]+)\"");
    private static final Map<String, PlayerProfile> PROFILE_CACHE = Collections.synchronizedMap(
            new LinkedHashMap<>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, PlayerProfile> eldest) {
                    return size() > MAX_PROFILE_CACHE;
                }
            });

    public boolean hasCustomTexture() {
        return material == Material.PLAYER_HEAD && base64 != null && !base64.isBlank();
    }

    public ItemStack build(Component displayName, List<Component> lore, boolean glow) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return stack;
        }
        if (hasCustomTexture() && meta instanceof SkullMeta skullMeta) {
            PlayerProfile profile = resolveProfile(base64);
            if (profile != null) {
                skullMeta.setPlayerProfile(profile);
            }
        }
        meta.displayName(displayName);
        meta.lore(lore);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
        if (glow) {
            meta.setEnchantmentGlintOverride(true);
        }
        stack.setItemMeta(meta);
        return stack;
    }

    static String normalizeTexture(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return "";
        }
        if (HEX_HASH_PATTERN.matcher(trimmed).matches()) {
            String json = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + trimmed + "\"}}}";
            return Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
        }
        return trimmed;
    }

    static String extractSkinUrl(String base64Value) {
        String normalized = normalizeTexture(base64Value);
        if (normalized.isEmpty()) {
            return "";
        }
        try {
            String decoded = new String(Base64.getDecoder().decode(normalized), StandardCharsets.UTF_8);
            Matcher matcher = TEXTURE_URL_PATTERN.matcher(decoded);
            if (matcher.find()) {
                return matcher.group(1);
            }
        } catch (IllegalArgumentException ignored) {
            if (normalized.startsWith("http://") || normalized.startsWith("https://")) {
                return normalized;
            }
        }
        return "";
    }

    private static PlayerProfile resolveProfile(String rawBase64) {
        String key = rawBase64.trim();
        return PROFILE_CACHE.computeIfAbsent(key, value -> {
            String skinUrl = extractSkinUrl(value);
            if (skinUrl.isEmpty()) {
                return null;
            }
            UUID uuid = UUID.nameUUIDFromBytes(skinUrl.getBytes(StandardCharsets.UTF_8));
            PlayerProfile profile = Bukkit.createProfile(uuid);
            PlayerTextures textures = profile.getTextures();
            try {
                textures.setSkin(URI.create(skinUrl).toURL());
                profile.setTextures(textures);
                return profile;
            } catch (MalformedURLException | IllegalArgumentException e) {
                return null;
            }
        });
    }
}

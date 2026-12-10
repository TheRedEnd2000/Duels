package de.theredend2000.duels.managers;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.util.ConfigMigrationHandler;
import de.theredend2000.duels.util.ConfigUpdater;
import de.theredend2000.duels.util.Text;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MessageManager {
    public static final String[] SUPPORTED_LANGUAGES = {"en", "de"};

    private final Main plugin;
    private FileConfiguration messages;
    private FileConfiguration fallback;
    private String prefix;
    private final Map<String, String> cache = new HashMap<>();
    private final Map<String, List<String>> listCache = new HashMap<>();

    public MessageManager(Main plugin) {
        this.plugin = plugin;
        load();
    }

    public void load() {
        for (String lang : SUPPORTED_LANGUAGES) {
            String resource = "messages/messages_" + lang + ".yml";
            File file = new File(plugin.getDataFolder(), resource);
            if (!file.exists()) {
                plugin.saveResource(resource, false);
            } else {
                ConfigUpdater.update(plugin, resource, file, ConfigMigrationHandler::migrateMessages);
            }
        }

        String lang = plugin.getConfig().getString("language", "en");
        File file = new File(plugin.getDataFolder(), "messages/messages_" + lang + ".yml");
        if (!file.exists()) {
            plugin.getLogger().warning("Language file messages_" + lang + ".yml not found, falling back to English.");
            file = new File(plugin.getDataFolder(), "messages/messages_en.yml");
        }
        messages = YamlConfiguration.loadConfiguration(file);

        InputStream in = plugin.getResource("messages/messages_en.yml");
        if (in != null) {
            fallback = YamlConfiguration.loadConfiguration(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
        }
        prefix = Text.color(raw("prefix", "&8[&9Duels&8] &7"));
        cache.clear();
        listCache.clear();
    }

    private String raw(String key, String def) {
        String value = messages.getString(key);
        if (value == null && fallback != null) {
            value = fallback.getString(key);
        }
        return value == null ? def : value;
    }

    public String getPrefix() {
        return prefix;
    }

    public String get(String key, String... placeholders) {
        String message = cache.get(key);
        if (message == null) {
            message = Text.color(raw(key, "&cMissing message: " + key).replace("%prefix%", prefix));
            cache.put(key, message);
        }
        return replace(message, placeholders);
    }

    public String plain(String key, String... placeholders) {
        return replace(Text.color(raw(key, "&cMissing: " + key).replace("%prefix%", "")), placeholders);
    }

    public List<String> getList(String key, String... placeholders) {
        List<String> list = listCache.get(key);
        if (list == null) {
            List<String> rawList = messages.isList(key) ? messages.getStringList(key)
                    : (fallback != null && fallback.isList(key) ? fallback.getStringList(key) : null);
            if (rawList == null) {
                String single = messages.getString(key, fallback != null ? fallback.getString(key) : null);
                rawList = single == null ? Collections.singletonList("&cMissing: " + key) : Collections.singletonList(single);
            }
            list = new ArrayList<>();
            for (String line : rawList) {
                list.add(Text.color(line.replace("%prefix%", prefix)));
            }
            listCache.put(key, list);
        }
        List<String> result = new ArrayList<>(list.size());
        for (String line : list) {
            result.add(replace(line, placeholders));
        }
        return result;
    }

    public boolean has(String key) {
        return messages.contains(key) || (fallback != null && fallback.contains(key));
    }

    public void send(CommandSender sender, String key, String... placeholders) {
        if (sender == null) return;
        String message = get(key, placeholders);
        if (message.isEmpty()) return;
        sender.sendMessage(message);
    }

    public void sendList(CommandSender sender, String key, String... placeholders) {
        if (sender == null) return;
        for (String line : getList(key, placeholders)) {
            sender.sendMessage(line);
        }
    }

    public static String replace(String message, String... placeholders) {
        if (placeholders == null || placeholders.length == 0 || message == null) return message;
        for (int i = 0; i + 1 < placeholders.length; i += 2) {
            String value = placeholders[i + 1];
            message = message.replace(placeholders[i], value == null ? "" : value);
        }
        return message;
    }
}

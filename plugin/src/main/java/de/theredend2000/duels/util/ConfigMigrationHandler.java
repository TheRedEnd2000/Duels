package de.theredend2000.duels.util;

import org.bukkit.configuration.file.FileConfiguration;

import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.function.Consumer;

public final class ConfigMigrationHandler {
    private static final VersionComparator VERSION_COMPARATOR = new VersionComparator();
    private static final NavigableMap<String, Consumer<FileConfiguration>> CONFIG_MIGRATIONS = new TreeMap<>(VERSION_COMPARATOR);
    private static final NavigableMap<String, Consumer<FileConfiguration>> MESSAGE_MIGRATIONS = new TreeMap<>(VERSION_COMPARATOR);

    static {
        CONFIG_MIGRATIONS.put("2", ConfigMigrationHandler::migrateFromLegacy);
        CONFIG_MIGRATIONS.put("3", config -> {
        });
        CONFIG_MIGRATIONS.put("4", config -> {
            if (config.getInt("stats.match-history-size", 28) == 28) config.set("stats.match-history-size", 280);
        });
        CONFIG_MIGRATIONS.put("5", config -> {
            if (config.getInt("match.ending.seconds", 5) == 5) config.set("match.ending.seconds", 15);
            if (config.getInt("match.ending.fireworks.amount", 3) == 3) config.set("match.ending.fireworks.amount", 4);
            config.set("match.ending.fireworks.power", null);
        });
        CONFIG_MIGRATIONS.put("6", config -> {
            config.set("match.ending.fireworks.waves", null);
            if (!config.isSet("match.ending.fireworks.interval")) config.set("match.ending.fireworks.interval", 15);
        });
        MESSAGE_MIGRATIONS.put("2", config -> {
            config.set("gui", null);
            config.set("help", null);
            config.set("rules", null);
            config.set("match.end", null);
        });
        MESSAGE_MIGRATIONS.put("3", config -> {
            config.set("gui", null);
            config.set("rules", null);
        });
        MESSAGE_MIGRATIONS.put("5", config -> {
            config.set("gui", null);
            config.set("rules", null);
            config.set("replay.items", null);
            config.set("replay.not-found", null);
            config.set("party.no-invite", null);
            config.set("party.info", null);
            config.set("arena.no-region", null);
            config.set("arena.setup", null);
            config.set("kit.list-entry", null);
        });
        MESSAGE_MIGRATIONS.put("6", config -> {
            config.set("gui.arena-editor", null);
            config.set("arena.no-spawns", null);
        });
    }

    private ConfigMigrationHandler() {
    }

    public static void migrateConfig(FileConfiguration config, String currentVersion, String newVersion) {
        apply(config, currentVersion, newVersion, CONFIG_MIGRATIONS);
    }

    public static void migrateMessages(FileConfiguration config, String currentVersion, String newVersion) {
        apply(config, currentVersion, newVersion, MESSAGE_MIGRATIONS);
    }

    private static void apply(FileConfiguration config, String currentVersion, String newVersion,
                              NavigableMap<String, Consumer<FileConfiguration>> migrations) {
        if (VERSION_COMPARATOR.compare(currentVersion, newVersion) >= 0 || migrations.isEmpty()) {
            return;
        }
        for (Map.Entry<String, Consumer<FileConfiguration>> entry : migrations.entrySet()) {
            String target = entry.getKey();
            if (VERSION_COMPARATOR.compare(target, currentVersion) > 0
                    && VERSION_COMPARATOR.compare(target, newVersion) <= 0) {
                entry.getValue().accept(config);
            }
        }
    }

    private static void migrateFromLegacy(FileConfiguration config) {
        move(config, "message-lang", "language");
        move(config, "check-for-updates", "update-checker.enabled");
        move(config, "game.waiting-time.seconds", "match.countdown.seconds");
        move(config, "game.waiting-time.title", "match.countdown.title");
        move(config, "game.waiting-time.message", "match.countdown.chat");
        move(config, "game.ending-time.seconds", "match.ending.seconds");
        move(config, "game.game-duration", "match.max-duration");
        move(config, "game.scoreboard", "scoreboard.enabled");
        move(config, "game.end-firework.enabled", "match.ending.fireworks.enabled");
        move(config, "game.end-firework.power", "match.ending.fireworks.power");
        move(config, "game.end-firework.count", "match.ending.fireworks.amount");
        move(config, "lists.banned-worlds", "restrictions.disabled-worlds");
        move(config, "lists.blacklisted-commands", "restrictions.commands.list");
        move(config, "stats.rating-default", "ranked.default-elo");
        move(config, "layout.send-actionbar-when-queue", "queue.action-bar");
        move(config, "messages.player-chat-message.enabled", "match.chat.isolate");

        String[] removed = {"game", "lists", "items", "layout", "permissions", "stats", "messages", "placeholders"};
        for (String key : removed) {
            config.set(key, null);
        }
    }

    private static void move(FileConfiguration config, String from, String to) {
        if (config.contains(from) && !config.isConfigurationSection(from)) {
            config.set(to, config.get(from));
        }
    }
}

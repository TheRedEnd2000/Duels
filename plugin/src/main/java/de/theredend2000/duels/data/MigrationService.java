package de.theredend2000.duels.data;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.data.model.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;

public class MigrationService {
    private final Main plugin;
    private boolean running;

    public MigrationService(Main plugin) {
        this.plugin = plugin;
    }

    public boolean isRunning() {
        return running;
    }

    public void migrate(final CommandSender sender, String targetType) {
        final String type = targetType.toUpperCase(Locale.ROOT);
        if (running) {
            plugin.getMessageManager().send(sender, "admin.migrate-running");
            return;
        }
        if (type.equals(plugin.getDataRepository().getType())) {
            plugin.getMessageManager().send(sender, "admin.migrate-same");
            return;
        }
        final DataRepository target = plugin.createRepository(type);
        if (target == null) {
            plugin.getMessageManager().send(sender, "admin.migrate-unknown", "%type%", targetType);
            return;
        }
        running = true;
        plugin.getPlayerDataManager().saveDirty();
        plugin.getMessageManager().send(sender, "admin.migrate-started", "%from%", plugin.getDataRepository().getType(), "%to%", type);
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            int count = 0;
            try {
                target.init();
                List<PlayerData> players = plugin.getDataRepository().getAllPlayers().get();
                List<CompletableFuture<Void>> futures = new ArrayList<>();
                for (PlayerData data : players) {
                    futures.add(target.savePlayer(data));
                    count++;
                }
                CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).get();
                target.shutdown();
                final int migrated = count;
                Bukkit.getScheduler().runTask(plugin, () -> {
                    try {
                        de.theredend2000.duels.util.ConfigFileEditor.setValue(
                                new java.io.File(plugin.getDataFolder(), "config.yml"), "storage.type", type);
                    } catch (java.io.IOException e) {
                        plugin.getLogger().log(Level.WARNING, "Could not write storage.type to config.yml", e);
                    }
                    running = false;
                    plugin.getMessageManager().send(sender, "admin.migrate-done", "%count%", String.valueOf(migrated), "%to%", type);
                });
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Storage migration failed", e);
                try {
                    target.shutdown();
                } catch (Exception ignored) {
                }
                Bukkit.getScheduler().runTask(plugin, () -> {
                    running = false;
                    plugin.getMessageManager().send(sender, "admin.migrate-failed", "%error%", String.valueOf(e.getMessage()));
                });
            }
        });
    }
}

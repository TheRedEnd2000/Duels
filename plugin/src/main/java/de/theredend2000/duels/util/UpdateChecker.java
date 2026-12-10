package de.theredend2000.duels.util;

import de.theredend2000.duels.Main;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class UpdateChecker {
    private final Main plugin;
    private volatile String latest;

    public UpdateChecker(Main plugin) {
        this.plugin = plugin;
    }

    public void check() {
        if (!plugin.getConfig().getBoolean("update-checker.enabled", true)) return;
        final int resource = 112009;
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                HttpURLConnection connection = (HttpURLConnection) new URL("https://api.spigotmc.org/legacy/update.php?resource=" + resource).openConnection();
                connection.setConnectTimeout(5000);
                connection.setReadTimeout(5000);
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                    String version = reader.readLine();
                    if (version != null && new VersionComparator().isGreaterThan(version.trim(), plugin.getDescription().getVersion())) {
                        latest = version.trim();
                        plugin.getLogger().info("A new version of Duels is available: " + latest
                                + " (current " + plugin.getDescription().getVersion() + ")");
                    }
                }
            } catch (Exception e) {
                plugin.getLogger().fine("Update check failed: " + e.getMessage());
            }
        });
    }

    public void notify(Player player) {
        if (latest == null) return;
        plugin.getMessageManager().send(player, "general.update-available",
                "%current%", plugin.getDescription().getVersion(), "%latest%", latest);
    }
}

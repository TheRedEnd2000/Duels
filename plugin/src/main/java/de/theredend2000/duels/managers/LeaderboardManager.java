package de.theredend2000.duels.managers;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.data.model.LeaderboardEntry;
import de.theredend2000.duels.data.model.StatType;
import de.theredend2000.duels.kit.Kit;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class LeaderboardManager {
    private final Main plugin;
    private final Map<String, List<LeaderboardEntry>> cache = new ConcurrentHashMap<>();
    private BukkitTask task;
    private long lastRefresh;

    public LeaderboardManager(Main plugin) {
        this.plugin = plugin;
    }

    public void start() {
        long seconds = Math.max(30, plugin.getConfig().getLong("leaderboards.refresh-seconds", 300));
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::refresh, 40L, seconds * 20L);
    }

    public void stop() {
        if (task != null) task.cancel();
    }

    public int getLimit() {
        return Math.max(1, Math.min(100, plugin.getConfig().getInt("leaderboards.size", 10)));
    }

    public void refresh() {
        int limit = getLimit();
        for (final StatType type : StatType.values()) {
            plugin.getDataRepository().getTop(type, limit).thenAccept(list -> cache.put("stat:" + type.name(), list));
        }
        for (Kit kit : plugin.getKitManager().getKits()) {
            if (!kit.isRanked()) continue;
            final String key = "kit:" + kit.getName().toLowerCase(Locale.ROOT);
            plugin.getDataRepository().getTopKitElo(kit.getName(), limit).thenAccept(list -> cache.put(key, list));
        }
        lastRefresh = System.currentTimeMillis();
    }

    public List<LeaderboardEntry> get(StatType type) {
        List<LeaderboardEntry> list = cache.get("stat:" + type.name());
        return list == null ? Collections.<LeaderboardEntry>emptyList() : list;
    }

    public List<LeaderboardEntry> getKit(String kit) {
        List<LeaderboardEntry> list = cache.get("kit:" + kit.toLowerCase(Locale.ROOT));
        return list == null ? Collections.<LeaderboardEntry>emptyList() : list;
    }

    public long getLastRefresh() {
        return lastRefresh;
    }
}

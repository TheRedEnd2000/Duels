package de.theredend2000.duels.managers;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.data.DataRepository;
import de.theredend2000.duels.data.model.PlayerData;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

public class PlayerDataManager {
    private final Main plugin;
    private DataRepository repository;
    private final Map<UUID, PlayerData> cache = new ConcurrentHashMap<>();
    private BukkitTask autosaveTask;

    public PlayerDataManager(Main plugin, DataRepository repository) {
        this.plugin = plugin;
        this.repository = repository;
    }

    public void start() {
        long minutes = Math.max(1, plugin.getConfig().getLong("storage.autosave-minutes", 5));
        long ticks = minutes * 60L * 20L;
        autosaveTask = Bukkit.getScheduler().runTaskTimer(plugin, this::saveDirty, ticks, ticks);
        for (Player player : Bukkit.getOnlinePlayers()) {
            load(player);
        }
    }

    public void stop() {
        if (autosaveTask != null) autosaveTask.cancel();
        List<CompletableFuture<Void>> futures = new ArrayList<>();
        for (PlayerData data : cache.values()) {
            data.setLastSeen(System.currentTimeMillis());
            futures.add(repository.savePlayer(data));
        }
        try {
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).get(10, TimeUnit.SECONDS);
        } catch (Exception e) {
            plugin.getLogger().log(Level.WARNING, "Not all player data could be saved in time", e);
        }
        cache.clear();
    }

    public void setRepository(DataRepository repository) {
        this.repository = repository;
    }

    public CompletableFuture<PlayerData> load(Player player) {
        final UUID uuid = player.getUniqueId();
        CompletableFuture<PlayerData> future = repository.loadPlayer(uuid, player.getName());
        future.thenAccept(data -> {
            data.setLastSeen(System.currentTimeMillis());
            if (player.isOnline()) {
                cache.put(uuid, data);
            } else {
                repository.savePlayer(data);
            }
        });
        return future;
    }

    public void unload(Player player) {
        PlayerData data = cache.remove(player.getUniqueId());
        if (data != null) {
            data.setLastSeen(System.currentTimeMillis());
            repository.savePlayer(data);
        }
    }

    public PlayerData get(Player player) {
        PlayerData data = cache.get(player.getUniqueId());
        if (data == null) {
            data = new PlayerData(player.getUniqueId(), player.getName(), getDefaultElo());
            PlayerData existing = cache.putIfAbsent(player.getUniqueId(), data);
            if (existing != null) return existing;
            load(player);
        }
        return data;
    }

    public PlayerData getCached(UUID uuid) {
        return cache.get(uuid);
    }

    public CompletableFuture<PlayerData> lookup(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return CompletableFuture.completedFuture(get(online));
        }
        return repository.findPlayerByName(name);
    }

    public CompletableFuture<PlayerData> lookup(UUID uuid) {
        PlayerData cached = cache.get(uuid);
        if (cached != null) return CompletableFuture.completedFuture(cached);
        return repository.findPlayer(uuid);
    }

    public void save(PlayerData data) {
        repository.savePlayer(data);
    }

    public void saveDirty() {
        for (PlayerData data : cache.values()) {
            if (data.isDirty()) {
                repository.savePlayer(data);
            }
        }
    }

    public int getDefaultElo() {
        return plugin.getConfig().getInt("ranked.default-elo", 1000);
    }
}

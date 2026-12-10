package de.theredend2000.duels.data;

import de.theredend2000.duels.data.model.KitStats;
import de.theredend2000.duels.data.model.LeaderboardEntry;
import de.theredend2000.duels.data.model.MatchRecord;
import de.theredend2000.duels.data.model.PlayerData;
import de.theredend2000.duels.data.model.StatType;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

public class YamlRepository implements DataRepository {
    private final JavaPlugin plugin;
    private final int defaultElo;
    private final int matchHistorySize;
    private final File folder;

    private final Map<UUID, PlayerData> players = new ConcurrentHashMap<>();
    private final Map<UUID, Deque<MatchRecord>> matches = new ConcurrentHashMap<>();
    private ExecutorService executor;

    public YamlRepository(JavaPlugin plugin, int defaultElo, int matchHistorySize) {
        this.plugin = plugin;
        this.defaultElo = defaultElo;
        this.matchHistorySize = Math.max(1, matchHistorySize);
        this.folder = new File(plugin.getDataFolder(), "data" + File.separator + "players");
    }

    @Override
    public String getType() {
        return "YAML";
    }

    @Override
    public void init() {
        if (!folder.exists()) folder.mkdirs();
        executor = Executors.newSingleThreadExecutor(r -> {
            Thread thread = new Thread(r, "Duels-YAML");
            thread.setDaemon(true);
            return thread;
        });
        File[] files = folder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) return;
        for (File file : files) {
            try {
                UUID uuid = UUID.fromString(file.getName().substring(0, file.getName().length() - 4));
                read(uuid, YamlConfiguration.loadConfiguration(file));
            } catch (IllegalArgumentException ignored) {
            }
        }
        plugin.getLogger().info("Loaded " + players.size() + " player files (YAML storage).");
    }

    @Override
    public void shutdown() {
        if (executor == null) return;
        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) executor.shutdownNow();
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private <T> CompletableFuture<T> async(Callable<T> callable) {
        CompletableFuture<T> future = new CompletableFuture<>();
        try {
            executor.execute(() -> {
                try {
                    future.complete(callable.call());
                } catch (Throwable t) {
                    plugin.getLogger().log(Level.SEVERE, "YAML storage error", t);
                    future.completeExceptionally(t);
                }
            });
        } catch (Throwable rejected) {
            future.completeExceptionally(rejected);
        }
        return future;
    }

    private void read(UUID uuid, YamlConfiguration yaml) {
        PlayerData data = new PlayerData(uuid, yaml.getString("name"), yaml.getInt("stats.elo", defaultElo));
        for (StatType type : StatType.values()) {
            if (type != StatType.ELO) {
                type.set(data, yaml.getInt("stats." + type.getKey(), 0));
            }
        }
        data.setAllowRequests(yaml.getBoolean("settings.allow-requests", true));
        data.setAllowPartyInvites(yaml.getBoolean("settings.allow-party-invites", true));
        data.setAllowSpectators(yaml.getBoolean("settings.allow-spectators", true));
        data.setShowScoreboard(yaml.getBoolean("settings.show-scoreboard", true));
        data.setLastSeen(yaml.getLong("last-seen", 0L));
        ConfigurationSection kits = yaml.getConfigurationSection("kits");
        if (kits != null) {
            for (String kit : kits.getKeys(false)) {
                data.putKitStats(kit, new KitStats(kits.getInt(kit + ".elo", defaultElo),
                        kits.getInt(kit + ".wins"), kits.getInt(kit + ".losses")));
            }
        }
        ConfigurationSection layouts = yaml.getConfigurationSection("layouts");
        if (layouts != null) {
            for (String kit : layouts.getKeys(false)) {
                data.setLayout(kit, layouts.getString(kit));
            }
        }
        Deque<MatchRecord> history = new ArrayDeque<>();
        for (Map<?, ?> map : yaml.getMapList("matches")) {
            history.addLast(fromMap(map));
        }
        data.clearDirty();
        players.put(uuid, data);
        matches.put(uuid, history);
    }

    private void write(PlayerData data) throws IOException {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("name", data.getName());
        yaml.set("last-seen", data.getLastSeen());
        for (StatType type : StatType.values()) {
            yaml.set("stats." + type.getKey(), type.get(data));
        }
        yaml.set("settings.allow-requests", data.isAllowRequests());
        yaml.set("settings.allow-party-invites", data.isAllowPartyInvites());
        yaml.set("settings.allow-spectators", data.isAllowSpectators());
        yaml.set("settings.show-scoreboard", data.isShowScoreboard());
        for (Map.Entry<String, KitStats> entry : data.getAllKitStats().entrySet()) {
            yaml.set("kits." + entry.getKey() + ".elo", entry.getValue().getElo());
            yaml.set("kits." + entry.getKey() + ".wins", entry.getValue().getWins());
            yaml.set("kits." + entry.getKey() + ".losses", entry.getValue().getLosses());
        }
        for (Map.Entry<String, String> entry : data.getLayouts().entrySet()) {
            yaml.set("layouts." + entry.getKey(), entry.getValue());
        }
        Deque<MatchRecord> history = matches.get(data.getUuid());
        if (history != null) {
            List<Map<String, Object>> list = new ArrayList<>();
            for (MatchRecord record : history) {
                list.add(toMap(record));
            }
            yaml.set("matches", list);
        }
        File file = new File(folder, data.getUuid() + ".yml");
        File temp = new File(folder, data.getUuid() + ".yml.tmp");
        yaml.save(temp);
        try {
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static Map<String, Object> toMap(MatchRecord record) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", record.getId());
        map.put("ts", record.getTimestamp());
        map.put("kit", record.getKit());
        map.put("arena", record.getArena());
        map.put("type", record.getType());
        map.put("ranked", record.isRanked());
        map.put("winners", MatchRecord.joinUuids(record.getWinners()));
        map.put("losers", MatchRecord.joinUuids(record.getLosers()));
        map.put("winner-names", record.getWinnerNames());
        map.put("loser-names", record.getLoserNames());
        map.put("elo-change", record.getEloChange());
        map.put("duration", record.getDurationSeconds());
        return map;
    }

    private static MatchRecord fromMap(Map<?, ?> map) {
        return new MatchRecord(str(map.get("id")), num(map.get("ts")), str(map.get("kit")), str(map.get("arena")),
                str(map.get("type")), Boolean.TRUE.equals(map.get("ranked")),
                MatchRecord.splitUuids(str(map.get("winners"))), MatchRecord.splitUuids(str(map.get("losers"))),
                str(map.get("winner-names")), str(map.get("loser-names")),
                (int) num(map.get("elo-change")), num(map.get("duration")));
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }

    private static long num(Object o) {
        if (o instanceof Number) return ((Number) o).longValue();
        try {
            return o == null ? 0L : Long.parseLong(String.valueOf(o));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    @Override
    public CompletableFuture<PlayerData> loadPlayer(UUID uuid, String name) {
        return async(() -> {
            PlayerData data = players.get(uuid);
            if (data == null) {
                data = new PlayerData(uuid, name, defaultElo);
                data.markDirty();
                players.put(uuid, data);
                matches.put(uuid, new ArrayDeque<MatchRecord>());
            } else {
                data.setName(name);
            }
            return data;
        });
    }

    @Override
    public CompletableFuture<PlayerData> findPlayer(UUID uuid) {
        return async(() -> players.get(uuid));
    }

    @Override
    public CompletableFuture<PlayerData> findPlayerByName(String name) {
        return async(() -> {
            PlayerData best = null;
            for (PlayerData data : players.values()) {
                if (data.getName() != null && data.getName().equalsIgnoreCase(name)) {
                    if (best == null || data.getLastSeen() > best.getLastSeen()) best = data;
                }
            }
            return best;
        });
    }

    @Override
    public CompletableFuture<Void> savePlayer(PlayerData data) {
        data.clearDirty();
        players.put(data.getUuid(), data);
        return async(() -> {
            write(data);
            return null;
        });
    }

    @Override
    public CompletableFuture<List<LeaderboardEntry>> getTop(StatType type, int limit) {
        return async(() -> {
            List<PlayerData> list = new ArrayList<>();
            for (PlayerData data : players.values()) {
                if (type == StatType.ELO ? data.getMatches() > 0 : type.get(data) > 0) list.add(data);
            }
            list.sort(Comparator.<PlayerData>comparingInt(type::get).reversed());
            List<LeaderboardEntry> result = new ArrayList<>();
            for (int i = 0; i < Math.min(limit, list.size()); i++) {
                PlayerData d = list.get(i);
                result.add(new LeaderboardEntry(d.getUuid(), d.getName(), type.get(d)));
            }
            return result;
        });
    }

    @Override
    public CompletableFuture<List<LeaderboardEntry>> getTopKitElo(String kit, int limit) {
        return async(() -> {
            List<LeaderboardEntry> result = new ArrayList<>();
            for (PlayerData data : players.values()) {
                KitStats stats = data.peekKitStats(kit);
                if (stats != null && stats.getWins() + stats.getLosses() > 0) {
                    result.add(new LeaderboardEntry(data.getUuid(), data.getName(), stats.getElo()));
                }
            }
            result.sort(Comparator.<LeaderboardEntry>comparingInt(LeaderboardEntry::getValue).reversed());
            return result.size() > limit ? new ArrayList<>(result.subList(0, limit)) : result;
        });
    }

    @Override
    public CompletableFuture<Void> saveMatch(MatchRecord record) {
        return async(() -> {
            List<UUID> all = new ArrayList<>(record.getWinners());
            all.addAll(record.getLosers());
            for (UUID uuid : all) {
                Deque<MatchRecord> history = matches.get(uuid);
                if (history == null) {
                    history = new ArrayDeque<>();
                    matches.put(uuid, history);
                }
                history.addFirst(record);
                while (history.size() > matchHistorySize) history.removeLast();
                PlayerData data = players.get(uuid);
                if (data != null) write(data);
            }
            return null;
        });
    }

    @Override
    public CompletableFuture<List<MatchRecord>> getRecentMatches(UUID uuid, int limit) {
        return async(() -> {
            Deque<MatchRecord> history = matches.get(uuid);
            if (history == null) return Collections.<MatchRecord>emptyList();
            List<MatchRecord> list = new ArrayList<>(history);
            return list.size() > limit ? new ArrayList<>(list.subList(0, limit)) : list;
        });
    }

    @Override
    public CompletableFuture<List<PlayerData>> getAllPlayers() {
        return async(() -> new ArrayList<>(players.values()));
    }

    @Override
    public CompletableFuture<Void> deleteKitData(String kit) {
        return async(() -> {
            String key = kit.toLowerCase(Locale.ROOT);
            for (PlayerData data : players.values()) {
                boolean changed = data.peekKitStats(key) != null || data.getLayout(key) != null;
                data.removeKitStats(key);
                data.setLayout(key, null);
                if (changed) write(data);
            }
            return null;
        });
    }
}

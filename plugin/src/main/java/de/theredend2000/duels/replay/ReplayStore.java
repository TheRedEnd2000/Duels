package de.theredend2000.duels.replay;

import de.theredend2000.duels.Main;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

public class ReplayStore {
    public static final class Info {
        public final String id;
        public final long time;
        public final String kit;
        public final String arena;
        public final String type;
        public final int lengthTicks;
        public final int winnerTeam;
        public final List<UUID> players;
        public final List<String> names;
        public final List<Integer> teams;

        public Info(String id, long time, String kit, String arena, String type, int lengthTicks, int winnerTeam,
                    List<UUID> players, List<String> names, List<Integer> teams) {
            this.id = id;
            this.time = time;
            this.kit = kit;
            this.arena = arena;
            this.type = type;
            this.lengthTicks = lengthTicks;
            this.winnerTeam = winnerTeam;
            this.players = players;
            this.names = names;
            this.teams = teams;
        }

        public boolean involves(UUID uuid) {
            return players.contains(uuid);
        }

        public String teamNames(int team) {
            StringBuilder builder = new StringBuilder();
            for (int i = 0; i < names.size(); i++) {
                if (teams.get(i) != team) continue;
                if (builder.length() > 0) builder.append(", ");
                builder.append(names.get(i));
            }
            return builder.toString();
        }
    }

    private final Main plugin;
    private final File folder;
    private final File indexFile;
    private final Map<String, Info> index = new LinkedHashMap<>();

    public ReplayStore(Main plugin) {
        this.plugin = plugin;
        this.folder = new File(plugin.getDataFolder(), "replays");
        this.indexFile = new File(folder, "index.yml");
    }

    public File file(String id) {
        return new File(folder, id + ".dreplay");
    }

    public synchronized void load() {
        index.clear();
        if (!indexFile.exists()) return;
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(indexFile);
        for (String id : yaml.getKeys(false)) {
            ConfigurationSection section = yaml.getConfigurationSection(id);
            if (section == null || !file(id).exists()) continue;
            List<UUID> players = new ArrayList<>();
            for (String raw : section.getStringList("players")) {
                try {
                    players.add(UUID.fromString(raw));
                } catch (IllegalArgumentException ignored) {
                }
            }
            index.put(id, new Info(id, section.getLong("time"), section.getString("kit", "?"), section.getString("arena", "?"),
                    section.getString("type", "UNRANKED"), section.getInt("length"), section.getInt("winner", -1),
                    players, section.getStringList("names"), section.getIntegerList("teams")));
        }
    }

    private synchronized void saveIndex() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Info info : index.values()) {
            ConfigurationSection section = yaml.createSection(info.id);
            section.set("time", info.time);
            section.set("kit", info.kit);
            section.set("arena", info.arena);
            section.set("type", info.type);
            section.set("length", info.lengthTicks);
            section.set("winner", info.winnerTeam);
            List<String> players = new ArrayList<>();
            for (UUID uuid : info.players) players.add(uuid.toString());
            section.set("players", players);
            section.set("names", info.names);
            section.set("teams", info.teams);
        }
        try {
            if (!folder.exists()) folder.mkdirs();
            yaml.save(indexFile);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not save replays/index.yml", e);
        }
    }

    public void saveAsync(final ReplayRecorder.Result result, final Runnable done) {
        Runnable task = () -> {
            ReplayFile header = result.header;
            try {
                ReplayFile.write(file(header.id), header, result.body);
            } catch (IOException e) {
                plugin.getLogger().log(Level.SEVERE, "Could not save replay " + header.id, e);
                return;
            }
            List<UUID> players = new ArrayList<>();
            List<String> names = new ArrayList<>();
            List<Integer> teams = new ArrayList<>();
            for (ReplayFile.Participant participant : header.participants) {
                players.add(participant.uuid);
                names.add(participant.name);
                teams.add(participant.team);
            }
            synchronized (this) {
                index.put(header.id, new Info(header.id, header.startedAt, header.kit, header.arena, header.matchType,
                        header.lengthTicks, header.winnerTeam, players, names, teams));
            }
            if (!cleanup()) saveIndex();
            if (done != null && plugin.isEnabled()) Bukkit.getScheduler().runTask(plugin, done);
        };
        if (!plugin.isEnabled()) {
            task.run();
        } else {
            Bukkit.getScheduler().runTaskAsynchronously(plugin, task);
        }
    }

    public boolean cleanup() {
        int keepDays = plugin.getConfig().getInt("replays.keep-days", 7);
        int keepPerPlayer = plugin.getConfig().getInt("replays.keep-per-player", 20);
        long now = System.currentTimeMillis();
        Set<String> remove = new HashSet<>();
        synchronized (this) {
            List<Info> all = new ArrayList<>(index.values());
            all.sort(Comparator.comparingLong((Info info) -> info.time).reversed());
            if (keepDays > 0) {
                long maxAge = keepDays * 24L * 60L * 60L * 1000L;
                for (Info info : all) {
                    if (now - info.time > maxAge) remove.add(info.id);
                }
            }
            if (keepPerPlayer > 0) {
                Map<UUID, Integer> counts = new HashMap<>();
                for (Info info : all) {
                    if (remove.contains(info.id)) continue;
                    boolean full = false;
                    for (UUID uuid : info.players) {
                        Integer count = counts.get(uuid);
                        if (count != null && count >= keepPerPlayer) full = true;
                    }
                    if (full) {
                        remove.add(info.id);
                        continue;
                    }
                    for (UUID uuid : info.players) {
                        Integer count = counts.get(uuid);
                        counts.put(uuid, count == null ? 1 : count + 1);
                    }
                }
            }
            if (remove.isEmpty()) return false;
            for (String id : remove) index.remove(id);
        }
        for (String id : remove) {
            File file = file(id);
            if (file.exists() && !file.delete()) plugin.getLogger().warning("Could not delete replay " + file.getName());
        }
        saveIndex();
        return true;
    }

    public synchronized void delete(String id) {
        index.remove(id);
        File file = file(id);
        if (file.exists() && !file.delete()) plugin.getLogger().warning("Could not delete replay " + file.getName());
        Bukkit.getScheduler().runTaskAsynchronously(plugin, this::saveIndex);
    }

    public synchronized Info get(String id) {
        return id == null ? null : index.get(id);
    }

    public synchronized List<Info> list(UUID player) {
        List<Info> result = new ArrayList<>();
        for (Info info : index.values()) {
            if (player == null || info.involves(player)) result.add(info);
        }
        result.sort(Comparator.comparingLong((Info info) -> info.time).reversed());
        return Collections.unmodifiableList(result);
    }
}

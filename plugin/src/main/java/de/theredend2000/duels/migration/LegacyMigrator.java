package de.theredend2000.duels.migration;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.arena.Arena;
import de.theredend2000.duels.data.DataRepository;
import de.theredend2000.duels.data.model.PlayerData;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.kit.KitManager;
import de.theredend2000.duels.util.LazyLocation;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.yaml.snakeyaml.Yaml;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class LegacyMigrator {
    private final Main plugin;
    private final File folder;
    private final File legacyFolder;

    public LegacyMigrator(Main plugin) {
        this.plugin = plugin;
        this.folder = plugin.getDataFolder();
        this.legacyFolder = new File(folder, "legacy");
    }

    public boolean isNeeded() {
        if (new File(legacyFolder, "MIGRATED.txt").exists()) return false;
        File config = new File(folder, "config.yml");
        boolean oldConfig = config.exists() && YamlConfiguration.loadConfiguration(config).contains("message-lang");
        return oldConfig || new File(folder, "arenas.yml").exists() || new File(folder, "stats.yml").exists();
    }

    public void backup() {
        File backups = new File(folder, "backups");
        if (!backups.exists()) backups.mkdirs();
        File zip = new File(backups, "duels-1.x-" + new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss").format(new Date()) + ".zip");
        try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(zip))) {
            addToZip(out, folder, "");
            plugin.getLogger().info("Backup of the old Duels data written to " + zip.getName());
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not create the backup before migrating", e);
        }
    }

    private void addToZip(ZipOutputStream out, File dir, String prefix) throws IOException {
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File file : files) {
            if (file.getName().equals("backups")) continue;
            String name = prefix + file.getName();
            if (file.isDirectory()) {
                addToZip(out, file, name + "/");
            } else {
                out.putNextEntry(new ZipEntry(name));
                Files.copy(file.toPath(), out);
                out.closeEntry();
            }
        }
    }

    public void migrate(DataRepository repository) {
        plugin.getLogger().warning("Duels 1.x data found - migrating to the new format...");
        if (!legacyFolder.exists()) legacyFolder.mkdirs();
        int arenas = migrateArenas();
        int kits = migrateKits();
        int players = migrateStats(repository);
        moveToLegacy(new File(folder, "messageFiles"));
        try {
            Files.write(new File(legacyFolder, "MIGRATED.txt").toPath(),
                    ("Migrated on " + new Date() + ": " + arenas + " arenas, " + kits + " kits, " + players + " players\n").getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {
        }
        plugin.getLogger().warning("Migration finished: " + arenas + " arenas, " + kits + " kits, " + players + " players.");
    }

    @SuppressWarnings("unchecked")
    private int migrateArenas() {
        File file = new File(folder, "arenas.yml");
        if (!file.exists()) return 0;
        int count = 0;
        Map<String, Object> root;
        try (Reader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
            Object loaded = new Yaml().load(reader);
            root = loaded instanceof Map ? (Map<String, Object>) loaded : null;
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Could not read the old arenas.yml", e);
            return 0;
        }
        Object section = root == null ? null : root.get("Arenas");
        if (section instanceof Map) {
            for (Map.Entry<String, Object> entry : ((Map<String, Object>) section).entrySet()) {
                if (!(entry.getValue() instanceof Map)) continue;
                Map<String, Object> data = (Map<String, Object>) entry.getValue();
                String name = entry.getKey().replaceAll("[^A-Za-z0-9_-]", "_");
                if (plugin.getArenaManager().get(name) != null) continue;
                Arena arena = new Arena(name);
                arena.setSpawnA(location(data.get("spawn1")));
                arena.setSpawnB(location(data.get("spawn2")));
                arena.setSpectatorSpawn(location(data.get("endLocation")));
                arena.setLobby(location(data.get("lobbyLocation")));
                arena.setPos1(location(data.get("pos1")));
                arena.setPos2(location(data.get("pos2")));
                if (data.get("icon") != null) arena.setIcon(String.valueOf(data.get("icon")));
                plugin.getArenaManager().save(arena);
                if (plugin.getLobbyManager().getRawLobby() == null && arena.getLobby() != null && arena.getLobby().toLocation() != null) {
                    plugin.getLobbyManager().setLobby(arena.getLobby().toLocation());
                }
                count++;
            }
        }
        moveToLegacy(file);
        plugin.getArenaManager().load();
        return count;
    }

    @SuppressWarnings("unchecked")
    private static LazyLocation location(Object raw) {
        if (!(raw instanceof Map)) return null;
        Map<String, Object> map = (Map<String, Object>) raw;
        Object world = map.get("world");
        if (world == null) return null;
        return new LazyLocation(String.valueOf(world), num(map.get("x")), num(map.get("y")), num(map.get("z")),
                (float) num(map.get("yaw")), (float) num(map.get("pitch")));
    }

    private static double num(Object o) {
        if (o instanceof Number) return ((Number) o).doubleValue();
        try {
            return o == null ? 0 : Double.parseDouble(String.valueOf(o));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private int migrateKits() {
        File kitsFolder = new File(folder, "kits");
        File[] files = kitsFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) return 0;
        File legacyKits = new File(legacyFolder, "kits");
        int count = 0;
        for (File file : files) {
            YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
            if (!yaml.contains("inv")) continue;
            String name = file.getName().substring(0, file.getName().length() - 4);
            try {
                Kit kit = new Kit(name);
                KitManager.readLegacy(kit, yaml);
                if (!legacyKits.exists()) legacyKits.mkdirs();
                Files.copy(file.toPath(), new File(legacyKits, file.getName()).toPath(), StandardCopyOption.REPLACE_EXISTING);
                if (!file.delete()) plugin.getLogger().warning("Could not remove old kit file " + file.getName());
                plugin.getKitManager().save(kit);
                count++;
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Could not migrate kit " + name, e);
            }
        }
        plugin.getKitManager().load();
        return count;
    }

    private int migrateStats(DataRepository repository) {
        File file = new File(folder, "stats.yml");
        if (!file.exists()) return 0;
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection stats = yaml.getConfigurationSection("Stats");
        int count = 0;
        if (stats != null) {
            List<CompletableFuture<Void>> futures = new ArrayList<>();
            for (String key : stats.getKeys(false)) {
                UUID uuid;
                try {
                    uuid = UUID.fromString(key);
                } catch (IllegalArgumentException e) {
                    continue;
                }
                ConfigurationSection s = stats.getConfigurationSection(key);
                if (s == null) continue;
                PlayerData data = new PlayerData(uuid, s.getString("playerName"), s.getInt("rating", plugin.getPlayerDataManager().getDefaultElo()));
                data.setWins(s.getInt("wins"));
                data.setLosses(s.getInt("loses"));
                data.setKills(s.getInt("kills"));
                data.setDeaths(s.getInt("deaths"));
                data.setMatches(s.getInt("wins") + s.getInt("loses"));
                futures.add(repository.savePlayer(data));
                count++;
            }
            try {
                CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).get(60, TimeUnit.SECONDS);
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Not all old stats could be imported", e);
            }
        }
        moveToLegacy(file);
        return count;
    }

    private void moveToLegacy(File file) {
        if (!file.exists()) return;
        try {
            if (!legacyFolder.exists()) legacyFolder.mkdirs();
            Files.move(file.toPath(), new File(legacyFolder, file.getName()).toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            plugin.getLogger().log(Level.WARNING, "Could not move " + file.getName() + " to legacy/", e);
        }
    }
}

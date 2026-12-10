package de.theredend2000.duels.arena;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.util.LazyLocation;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;

public class ArenaManager {
    private final Main plugin;
    private final File folder;
    private final Map<String, Arena> arenas = new LinkedHashMap<>();

    public ArenaManager(Main plugin) {
        this.plugin = plugin;
        this.folder = new File(plugin.getDataFolder(), "arenas");
    }

    public void load() {
        Arena.setNameColor(plugin.getConfig().getString("menus.arena-name-color", "&a"));
        arenas.clear();
        if (!folder.exists()) folder.mkdirs();
        File[] files = folder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) return;
        for (File file : files) {
            try {
                Arena arena = read(YamlConfiguration.loadConfiguration(file), file.getName().substring(0, file.getName().length() - 4));
                arenas.put(arena.getName().toLowerCase(Locale.ROOT), arena);
            } catch (Exception e) {
                plugin.getLogger().log(Level.WARNING, "Could not load arena file " + file.getName(), e);
            }
        }
        plugin.getLogger().info("Loaded " + arenas.size() + " arena(s).");
    }

    private Arena read(YamlConfiguration yaml, String fallbackName) {
        Arena arena = new Arena(yaml.getString("name", fallbackName));
        arena.setIcon(yaml.getString("icon", "GRASS_BLOCK"));
        arena.setEnabled(yaml.getBoolean("enabled", true));
        arena.setSpawnA(LazyLocation.parse(yaml.getString("locations.spawn-a")));
        arena.setSpawnB(LazyLocation.parse(yaml.getString("locations.spawn-b")));
        arena.setSpectatorSpawn(LazyLocation.parse(yaml.getString("locations.spectator")));
        arena.setLobby(LazyLocation.parse(yaml.getString("locations.lobby")));
        arena.setPos1(LazyLocation.parse(yaml.getString("region.pos1")));
        arena.setPos2(LazyLocation.parse(yaml.getString("region.pos2")));
        for (String kit : yaml.getStringList("kits")) {
            arena.getKits().add(kit.toLowerCase(Locale.ROOT));
        }
        return arena;
    }

    public void save(Arena arena) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.options().header("Duels arena file. Edit it in-game with /duels arena edit " + arena.getName());
        yaml.set("name", arena.getName());
        yaml.set("icon", arena.getIcon());
        yaml.set("enabled", arena.isEnabled());
        yaml.set("locations.spawn-a", str(arena.getSpawnA()));
        yaml.set("locations.spawn-b", str(arena.getSpawnB()));
        yaml.set("locations.spectator", str(arena.getSpectatorSpawn()));
        yaml.set("locations.lobby", str(arena.getLobby()));
        yaml.set("region.pos1", str(arena.getPos1()));
        yaml.set("region.pos2", str(arena.getPos2()));
        yaml.set("kits", new ArrayList<>(arena.getKits()));
        try {
            if (!folder.exists()) folder.mkdirs();
            yaml.save(new File(folder, arena.getName().toLowerCase(Locale.ROOT) + ".yml"));
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not save arena " + arena.getName(), e);
        }
    }

    private static String str(LazyLocation location) {
        return location == null ? null : location.serialize();
    }

    public Arena create(String name) {
        Arena arena = new Arena(name);
        arenas.put(name.toLowerCase(Locale.ROOT), arena);
        save(arena);
        return arena;
    }

    public void delete(Arena arena) {
        arenas.remove(arena.getName().toLowerCase(Locale.ROOT));
        File file = new File(folder, arena.getName().toLowerCase(Locale.ROOT) + ".yml");
        if (file.exists() && !file.delete()) {
            plugin.getLogger().warning("Could not delete " + file.getName());
        }
    }

    public void remove(Arena arena) {
        delete(arena);
        plugin.getKitManager().unlinkArena(arena.getName());
    }

    public void unlinkKit(String kitName) {
        relinkKit(kitName, null);
    }

    public void relinkKit(String oldName, String newName) {
        String oldKey = oldName.toLowerCase(Locale.ROOT);
        for (Arena arena : arenas.values()) {
            int index = arena.getKits().indexOf(oldKey);
            if (index < 0) continue;
            if (newName == null) {
                arena.getKits().remove(index);
            } else {
                arena.getKits().set(index, newName.toLowerCase(Locale.ROOT));
            }
            save(arena);
        }
    }

    public boolean hasReadyArena(de.theredend2000.duels.kit.Kit kit) {
        for (Arena arena : arenas.values()) {
            if (arena.isReady() && arena.allowsKit(kit)) return true;
        }
        return false;
    }

    public Arena rename(Arena arena, String newName) {
        Arena renamed = new Arena(newName);
        renamed.setIcon(arena.getIcon());
        renamed.setEnabled(arena.isEnabled());
        renamed.setSpawnA(arena.getSpawnA());
        renamed.setSpawnB(arena.getSpawnB());
        renamed.setSpectatorSpawn(arena.getSpectatorSpawn());
        renamed.setLobby(arena.getLobby());
        renamed.setPos1(arena.getPos1());
        renamed.setPos2(arena.getPos2());
        renamed.getKits().addAll(arena.getKits());
        delete(arena);
        arenas.put(newName.toLowerCase(Locale.ROOT), renamed);
        save(renamed);
        String oldKey = arena.getName().toLowerCase(Locale.ROOT);
        for (de.theredend2000.duels.kit.Kit kit : plugin.getKitManager().getKits()) {
            int index = kit.getArenas().indexOf(oldKey);
            if (index >= 0) {
                kit.getArenas().set(index, newName.toLowerCase(Locale.ROOT));
                plugin.getKitManager().save(kit);
            }
        }
        return renamed;
    }

    public Arena get(String name) {
        return name == null ? null : arenas.get(name.toLowerCase(Locale.ROOT));
    }

    public Collection<Arena> getArenas() {
        return Collections.unmodifiableCollection(arenas.values());
    }

    public List<String> getNames() {
        List<String> names = new ArrayList<>();
        for (Arena arena : arenas.values()) {
            names.add(arena.getName());
        }
        return names;
    }

    public Arena findFree(Kit kit) {
        List<Arena> available = new ArrayList<>();
        for (Arena arena : arenas.values()) {
            if (arena.isAvailable() && arena.allowsKit(kit)) {
                available.add(arena);
            }
        }
        if (available.isEmpty()) return null;
        return available.get(ThreadLocalRandom.current().nextInt(available.size()));
    }

    public int countAvailable(Kit kit) {
        int count = 0;
        for (Arena arena : arenas.values()) {
            if (arena.isAvailable() && arena.allowsKit(kit)) count++;
        }
        return count;
    }

    public Arena getActiveArenaAt(Location location) {
        for (Arena arena : arenas.values()) {
            if (arena.getTracker() == null && arena.getState() != ArenaState.RESETTING) continue;
            Cuboid region = arena.getRegion();
            if (region != null && region.contains(location)) return arena;
        }
        return null;
    }

    public Arena getArenaAt(Location location) {
        for (Arena arena : arenas.values()) {
            Cuboid region = arena.getRegion();
            if (region != null && region.contains(location)) return arena;
        }
        return null;
    }
}

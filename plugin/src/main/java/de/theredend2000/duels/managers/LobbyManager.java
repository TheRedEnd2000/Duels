package de.theredend2000.duels.managers;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.arena.Arena;
import de.theredend2000.duels.util.LazyLocation;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.logging.Level;

public class LobbyManager {
    private final Main plugin;
    private final File file;
    private LazyLocation lobby;

    public LobbyManager(Main plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "locations.yml");
        load();
    }

    public void load() {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        lobby = LazyLocation.parse(yaml.getString("lobby"));
    }

    public void resetLobby() {
        setLobby(null);
    }

    public void setLobby(Location location) {
        lobby = location == null ? null : LazyLocation.of(location);
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        yaml.set("lobby", lobby == null ? null : lobby.serialize());
        try {
            yaml.save(file);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not save locations.yml", e);
        }
    }

    public boolean isReturnToPrevious() {
        return plugin.getConfig().getBoolean("lobby.return-to-previous-location", false);
    }

    public LazyLocation getRawLobby() {
        return lobby;
    }

    public Location getLobby(Arena arena, Location previous) {
        if (plugin.getConfig().getBoolean("lobby.return-to-previous-location", false) && previous != null) {
            return previous;
        }
        if (arena != null && arena.getLobby() != null && arena.getLobby().toLocation() != null) {
            return arena.getLobby().toLocation();
        }
        if (lobby != null && lobby.toLocation() != null) {
            return lobby.toLocation();
        }
        return previous;
    }
}

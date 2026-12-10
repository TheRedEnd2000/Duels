package de.theredend2000.duels.player;

import de.theredend2000.duels.Main;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

public class PlayerStateManager {
    private final Main plugin;
    private final File folder;
    private final Map<UUID, PlayerState> states = new ConcurrentHashMap<>();
    private final java.util.concurrent.ExecutorService io = java.util.concurrent.Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "Duels-States");
        thread.setDaemon(true);
        return thread;
    });

    public PlayerStateManager(Main plugin) {
        this.plugin = plugin;
        this.folder = new File(plugin.getDataFolder(), "data" + File.separator + "states");
    }

    public boolean has(Player player) {
        return states.containsKey(player.getUniqueId());
    }

    public void save(Player player) {
        if (states.containsKey(player.getUniqueId())) return;
        PlayerState state = PlayerState.capture(player);
        states.put(player.getUniqueId(), state);
        final YamlConfiguration yaml = new YamlConfiguration();
        state.write(yaml);
        final File file = file(player.getUniqueId());
        final String data = yaml.saveToString();
        io.execute(() -> write(file, data));
    }

    private synchronized void write(File file, String data) {
        try {
            if (!folder.exists()) folder.mkdirs();
            java.nio.file.Files.write(file.toPath(), data.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not write player state " + file.getName(), e);
        }
    }

    public boolean restore(Player player, Location target) {
        PlayerState state = states.remove(player.getUniqueId());
        if (state == null) return false;
        try {
            state.restore(player, target);
        } finally {
            final File file = file(player.getUniqueId());
            io.execute(() -> delete(file));
        }
        return true;
    }

    private synchronized void delete(File file) {
        if (file.exists() && !file.delete()) {
            plugin.getLogger().warning("Could not delete " + file.getName());
        }
    }

    public void restoreLeftover(Player player) {
        if (states.containsKey(player.getUniqueId())) return;
        File file = file(player.getUniqueId());
        if (!file.exists()) return;
        try {
            PlayerState state = PlayerState.read(YamlConfiguration.loadConfiguration(file));
            state.restore(player, plugin.getLobbyManager().getLobby(null, state.getLocation() == null ? null : state.getLocation().toLocation()));
            plugin.getMessageManager().send(player, "general.state-restored");
        } catch (Exception e) {
            plugin.getLogger().log(Level.SEVERE, "Could not restore saved state of " + player.getName()
                    + ", the file is kept: " + file.getName(), e);
            return;
        }
        delete(file);
    }

    public void shutdown() {
        io.shutdown();
        try {
            io.awaitTermination(5, java.util.concurrent.TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private File file(UUID uuid) {
        return new File(folder, uuid + ".yml");
    }
}

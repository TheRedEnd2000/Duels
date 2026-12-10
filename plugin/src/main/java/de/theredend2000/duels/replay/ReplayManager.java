package de.theredend2000.duels.replay;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.managers.MessageManager;
import de.theredend2000.duels.match.Match;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

public class ReplayManager {
    private final Main plugin;
    private final ReplayRenderer renderer;
    private final ReplayStore store;
    private final Map<String, ReplayRecorder> recorders = new HashMap<>();
    private final Map<UUID, ReplayRecorder> byPlayer = new HashMap<>();
    private final Map<UUID, ReplaySession> sessions = new HashMap<>();
    private final java.util.Set<UUID> loading = new java.util.HashSet<>();
    private BukkitTask task;

    public ReplayManager(Main plugin) throws ReflectiveOperationException {
        this.plugin = plugin;
        this.renderer = (ReplayRenderer) Class.forName("de.theredend2000.duels.replay.packet.PacketEventsRenderer")
                .getConstructor(java.util.logging.Logger.class).newInstance(plugin.getLogger());
        this.store = new ReplayStore(plugin);
    }

    private MessageManager msg() {
        return plugin.getMessageManager();
    }

    public void start() {
        store.load();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, store::cleanup);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tickRecorders, 1L, 1L);
    }

    public void shutdown() {
        if (task != null) task.cancel();
        for (UUID uuid : new ArrayList<>(sessions.keySet())) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) stop(player, true);
        }
        sessions.clear();
    }

    public ReplayStore getStore() {
        return store;
    }

    public boolean isRecordingEnabled() {
        return plugin.getConfig().getBoolean("replays.enabled", true);
    }

    public void startRecording(Match match) {
        if (!isRecordingEnabled()) return;
        int maxTicks = Math.max(1, plugin.getConfig().getInt("replays.max-length-minutes", 30)) * 60 * 20;
        ReplayRecorder recorder;
        try {
            recorder = new ReplayRecorder(match, renderer, maxTicks);
        } catch (Throwable t) {
            plugin.getLogger().log(Level.WARNING, "Could not start the replay recording of match " + match.getId(), t);
            return;
        }
        recorders.put(match.getId(), recorder);
        for (Player player : match.getPlayers()) {
            byPlayer.put(player.getUniqueId(), recorder);
        }
        if (match.getArena().getTracker() != null) {
            match.getArena().getTracker().setWatcher(recorder::blockTouched);
        }
    }

    public boolean isRecording(String matchId) {
        ReplayRecorder recorder = recorders.get(matchId);
        return recorder != null && !recorder.isStopped();
    }

    public ReplayRecorder getRecorder(Player player) {
        ReplayRecorder recorder = byPlayer.get(player.getUniqueId());
        return recorder == null || recorder.isStopped() ? null : recorder;
    }

    public ReplayRecorder getRecorder(Match match) {
        return recorders.get(match.getId());
    }

    public void eliminated(Match match, Player player) {
        ReplayRecorder recorder = recorders.get(match.getId());
        if (recorder != null) recorder.eliminated(player.getUniqueId());
    }

    public void projectileLaunched(Player shooter, Entity projectile) {
        ReplayRecorder recorder = getRecorder(shooter);
        if (recorder != null) recorder.projectileLaunched(projectile);
    }

    private void tickRecorders() {
        Iterator<ReplayRecorder> iterator = recorders.values().iterator();
        while (iterator.hasNext()) {
            ReplayRecorder recorder = iterator.next();
            if (recorder.isStopped()) continue;
            if (!recorder.tick()) {
                save(recorder);
            }
        }
    }

    public void stopRecording(Match match) {
        ReplayRecorder recorder = recorders.get(match.getId());
        if (recorder == null) return;
        if (match.getArena().getTracker() != null) match.getArena().getTracker().setWatcher(null);
        if (!recorder.isStopped()) save(recorder);
        recorders.remove(match.getId());
        byPlayer.values().removeIf(r -> r == recorder);
    }

    private void save(ReplayRecorder recorder) {
        ReplayRecorder.Result result = recorder.stop();
        if (result == null || result.header.lengthTicks < 20) return;
        store.saveAsync(result, null);
    }

    public boolean isWatching(Player player) {
        return sessions.containsKey(player.getUniqueId()) || loading.contains(player.getUniqueId());
    }

    public ReplaySession getSession(Player player) {
        return sessions.get(player.getUniqueId());
    }

    public void watch(final Player viewer, final String id) {
        final ReplayStore.Info info = store.get(id);
        if (info == null) {
            msg().send(viewer, isRecording(id) ? "replay.not-ready" : "replay.not-found");
            return;
        }
        if (!canWatch(viewer, info)) {
            msg().send(viewer, "general.no-permission");
            return;
        }
        if (plugin.getMatchManager().isBusy(viewer) || isWatching(viewer)) {
            msg().send(viewer, "general.busy");
            return;
        }
        final World world = Bukkit.getWorld(worldOf(info));
        loading.add(viewer.getUniqueId());
        plugin.getQueueManager().leave(viewer, false);
        msg().send(viewer, "replay.loading");
        final File file = store.file(id);
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            ReplayFile replay;
            try {
                replay = ReplayFile.read(file);
            } catch (IOException e) {
                plugin.getLogger().log(Level.WARNING, "Could not read replay " + id, e);
                replay = null;
            }
            final ReplayFile loaded = replay;
            Bukkit.getScheduler().runTask(plugin, () -> {
                loading.remove(viewer.getUniqueId());
                if (!viewer.isOnline()) return;
                if (loaded == null) {
                    msg().send(viewer, "replay.broken");
                    return;
                }
                World target = world != null ? world : Bukkit.getWorld(loaded.world);
                if (target == null) {
                    msg().send(viewer, "replay.world-missing", "%world%", loaded.world);
                    return;
                }
                if (plugin.getMatchManager().isBusy(viewer)) {
                    msg().send(viewer, "general.busy");
                    return;
                }
                ReplaySession session = new ReplaySession(plugin, this, viewer, loaded, renderer, target);
                sessions.put(viewer.getUniqueId(), session);
                try {
                    session.start();
                } catch (Throwable t) {
                    plugin.getLogger().log(Level.SEVERE, "Could not start replay " + id, t);
                    stop(viewer, false);
                }
            });
        });
    }

    private String worldOf(ReplayStore.Info info) {
        de.theredend2000.duels.arena.Arena arena = plugin.getArenaManager().get(info.arena);
        if (arena != null && arena.getSpawnA() != null) return arena.getSpawnA().getWorld();
        return "";
    }

    public boolean canWatch(Player viewer, ReplayStore.Info info) {
        if (info.involves(viewer.getUniqueId())) return viewer.hasPermission("duels.replay");
        return viewer.hasPermission("duels.replay.others");
    }

    public void stop(Player viewer, boolean quit) {
        ReplaySession session = sessions.remove(viewer.getUniqueId());
        if (session == null) return;
        session.stop(quit);
    }

    public void handleQuit(Player player) {
        loading.remove(player.getUniqueId());
        stop(player, true);
    }

    public void handleJoin(Player joined) {
        de.theredend2000.duels.platform.PlatformAdapter adapter = de.theredend2000.duels.platform.PlatformAccess.get();
        for (ReplaySession session : sessions.values()) {
            adapter.hidePlayer(plugin, session.getViewer(), joined);
            adapter.hidePlayer(plugin, joined, session.getViewer());
        }
    }
}

package de.theredend2000.duels.spectate;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.managers.ItemManager;
import de.theredend2000.duels.managers.MessageManager;
import de.theredend2000.duels.match.Match;
import de.theredend2000.duels.match.MatchState;
import de.theredend2000.duels.platform.PlatformAccess;
import de.theredend2000.duels.platform.PlatformAdapter;
import de.theredend2000.duels.player.PlayerState;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class SpectateManager {
    private final Main plugin;
    private final Map<UUID, Match> spectating = new HashMap<>();

    public SpectateManager(Main plugin) {
        this.plugin = plugin;
    }

    private MessageManager msg() {
        return plugin.getMessageManager();
    }

    public boolean isSpectating(Player player) {
        return spectating.containsKey(player.getUniqueId());
    }

    public Match getMatch(Player player) {
        return spectating.get(player.getUniqueId());
    }

    public void start(Player viewer, Match match, Player target) {
        if (!viewer.hasPermission("duels.spectate")) {
            msg().send(viewer, "general.no-permission");
            return;
        }
        if (match == null || match.getState() == MatchState.FINISHED) {
            msg().send(viewer, "spectate.not-in-match");
            return;
        }
        if (plugin.getMatchManager().isInMatch(viewer) || plugin.getKitEditorManager().isEditing(viewer)) {
            msg().send(viewer, "general.busy");
            return;
        }
        if (!viewer.hasPermission("duels.spectate.bypass")) {
            for (UUID uuid : match.getTeamA().getMembers()) {
                if (!allows(uuid)) {
                    msg().send(viewer, "spectate.disabled-by-player", "%player%", match.getName(uuid));
                    return;
                }
            }
            for (UUID uuid : match.getTeamB().getMembers()) {
                if (!allows(uuid)) {
                    msg().send(viewer, "spectate.disabled-by-player", "%player%", match.getName(uuid));
                    return;
                }
            }
        }

        Match previous = spectating.get(viewer.getUniqueId());
        if (previous != null) {
            previous.getSpectators().remove(viewer.getUniqueId());
            showAll(viewer, previous);
        } else {
            plugin.getQueueManager().leave(viewer, false);
            plugin.getPlayerStateManager().save(viewer);
        }
        spectating.put(viewer.getUniqueId(), match);
        match.getSpectators().add(viewer.getUniqueId());

        PlayerState.clear(viewer);
        viewer.setGameMode(GameMode.ADVENTURE);
        viewer.setAllowFlight(true);
        viewer.setFlying(true);
        PlatformAdapter adapter = PlatformAccess.get();
        for (Player participant : match.getPlayers()) {
            adapter.hidePlayer(plugin, participant, viewer);
        }
        Location destination = target != null && match.isParticipant(target.getUniqueId())
                ? target.getLocation().add(0, 2, 0) : match.getArena().getSpectatorLocation();
        if (destination != null) viewer.teleport(destination);
        plugin.getItemManager().give(viewer, ItemManager.SPECTATOR_TELEPORT);
        plugin.getItemManager().give(viewer, ItemManager.SPECTATOR_LEAVE);
        plugin.getScoreboardManager().refresh(viewer);

        msg().send(viewer, "spectate.started", "%players%", de.theredend2000.duels.util.Text.color(
                match.getTeamNames(match.getTeamA()) + " &7vs &f" + match.getTeamNames(match.getTeamB())));
        if (plugin.getConfig().getBoolean("spectate.announce", true) && !viewer.hasPermission("duels.spectate.silent")) {
            for (Player participant : match.getPlayers()) {
                msg().send(participant, "spectate.announce", "%player%", viewer.getName());
            }
        }
    }

    private boolean allows(UUID uuid) {
        Player player = Bukkit.getPlayer(uuid);
        return player == null || plugin.getPlayerDataManager().get(player).isAllowSpectators();
    }

    public void stop(Player viewer, boolean matchOver) {
        Match match = spectating.remove(viewer.getUniqueId());
        if (match == null) return;
        match.getSpectators().remove(viewer.getUniqueId());
        showAll(viewer, match);
        viewer.setFlying(false);
        viewer.setAllowFlight(false);
        Location target = plugin.getLobbyManager().isReturnToPrevious() ? null : plugin.getLobbyManager().getLobby(null, null);
        if (plugin.getConfig().getBoolean("spectate.return-to-previous-location", true)) {
            target = null;
        }
        plugin.getPlayerStateManager().restore(viewer, target);
        plugin.getScoreboardManager().refresh(viewer);
        msg().send(viewer, matchOver ? "spectate.match-over" : "spectate.stopped");
    }

    private void showAll(Player viewer, Match match) {
        PlatformAdapter adapter = PlatformAccess.get();
        for (Player participant : match.getPlayers()) {
            adapter.showPlayer(plugin, participant, viewer);
        }
    }

    public void handleQuit(Player player) {
        if (isSpectating(player)) stop(player, false);
    }

    public void stopAll() {
        for (UUID uuid : new java.util.ArrayList<>(spectating.keySet())) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) stop(player, true);
        }
        spectating.clear();
    }
}

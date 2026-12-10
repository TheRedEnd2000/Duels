package de.theredend2000.duels.listeners;

import de.theredend2000.duels.Main;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class PlayerConnectionListener implements Listener {
    private final Main plugin;

    public PlayerConnectionListener(Main plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        plugin.getPlayerDataManager().load(player);
        plugin.getPlayerStateManager().restoreLeftover(player);
        if (plugin.getConfig().getBoolean("lobby.teleport-on-join", false)) {
            Location lobby = plugin.getLobbyManager().getLobby(null, null);
            if (lobby != null) player.teleport(lobby);
        }
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) return;
            plugin.getLobbyItemManager().give(player);
            plugin.getScoreboardManager().refresh(player);
            if (player.hasPermission("duels.admin")) {
                plugin.getUpdateChecker().notify(player);
            }
        }, 10L);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        plugin.getMatchManager().handleQuit(player);
        plugin.getSpectateManager().handleQuit(player);
        plugin.getKitEditorManager().handleQuit(player);
        plugin.getQueueManager().leave(player, true);
        plugin.getRequestManager().cancelAll(player);
        plugin.getPartyManager().handleQuit(player);
        plugin.getScoreboardManager().handleQuit(player);
        plugin.getSelectionManager().clear(player);
        plugin.getPlayerDataManager().unload(player);
    }
}

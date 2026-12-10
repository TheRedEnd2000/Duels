package de.theredend2000.duels.listeners;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.managers.ItemManager;
import de.theredend2000.duels.managers.LobbyItemManager;
import de.theredend2000.duels.match.Match;
import de.theredend2000.duels.match.MatchState;
import de.theredend2000.duels.menu.Menu;
import de.theredend2000.duels.menu.player.SpectatorTeleportMenu;
import de.theredend2000.duels.platform.PlatformAccess;
import de.theredend2000.duels.util.LazyLocation;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Locale;

public class ItemListener implements Listener {
    private final Main plugin;

    public ItemListener(Main plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onInteract(PlayerInteractEvent event) {
        if (!PlatformAccess.get().isMainHandInteract(event)) return;
        Player player = event.getPlayer();
        ItemStack item = event.getItem();
        String key = plugin.getItemManager().identify(item);

        if (ItemManager.WAND.equals(key) && player.hasPermission("duels.admin") && event.getClickedBlock() != null) {
            event.setCancelled(true);
            int index = event.getAction() == Action.LEFT_CLICK_BLOCK ? 0 : 1;
            LazyLocation location = LazyLocation.of(event.getClickedBlock().getLocation());
            plugin.getSelectionManager().setPos(player, index, location);
            plugin.getMessageManager().send(player, "arena.wand-pos", "%pos%", String.valueOf(index + 1),
                    "%location%", location.toDisplay());
            return;
        }

        boolean rightClick = event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK;
        Match match = plugin.getMatchManager().getMatch(player);
        boolean spectating = plugin.getSpectateManager().isSpectating(player);

        if (key != null && rightClick) {
            event.setCancelled(true);
            switch (key) {
                case ItemManager.REMATCH:
                    plugin.getMatchManager().voteRematch(player);
                    return;
                case ItemManager.LEAVE_MATCH:
                    if (match != null) plugin.getMatchManager().leave(player);
                    return;
                case ItemManager.SPECTATOR_TELEPORT:
                    Match watched = spectating ? plugin.getSpectateManager().getMatch(player) : match;
                    if (watched != null) new SpectatorTeleportMenu(player, plugin, watched).open();
                    return;
                case ItemManager.SPECTATOR_LEAVE:
                    if (spectating) plugin.getSpectateManager().stop(player, false);
                    return;
                case ItemManager.QUEUE_LEAVE:
                    plugin.getQueueManager().leave(player, false);
                    return;
                default:
                    return;
            }
        }

        if (spectating) {
            event.setCancelled(true);
            return;
        }
        if (match != null) {
            if (!match.isAlive(player.getUniqueId()) || match.getState() == MatchState.ENDING) {
                event.setCancelled(true);
                return;
            }
            if (match.getState() == MatchState.STARTING && item != null && rightClick
                    && !plugin.getConfig().getStringList("match.countdown.allowed-items").contains(item.getType().name())) {
                event.setCancelled(true);
                return;
            }
            return;
        }

        LobbyItemManager.LobbyItem lobbyItem = plugin.getLobbyItemManager().match(item);
        if (lobbyItem != null && (rightClick || event.getAction() == Action.LEFT_CLICK_AIR)) {
            event.setCancelled(true);
            runLobbyAction(player, lobbyItem.getAction());
        }
    }

    private void runLobbyAction(Player player, String action) {
        if (action == null) return;
        String lower = action.toLowerCase(Locale.ROOT);
        if (lower.startsWith("command:")) {
            player.performCommand(action.substring("command:".length()).trim());
        } else if (lower.startsWith("menu:")) {
            plugin.getMenuOpener().open(player, action.substring("menu:".length()).trim());
        }
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        Player player = event.getPlayer();
        if (plugin.getSpectateManager().isSpectating(player)) {
            event.setCancelled(true);
            return;
        }
        Match match = plugin.getMatchManager().getMatch(player);
        if (match != null && (!match.isAlive(player.getUniqueId()) || match.getState() != MatchState.RUNNING)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        ItemStack item = event.getItemDrop().getItemStack();
        if (plugin.getItemManager().identify(item) != null || plugin.getLobbyItemManager().match(item) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        if (event.getInventory().getHolder() instanceof Menu) return;
        Player player = (Player) event.getWhoClicked();
        if (plugin.getSpectateManager().isSpectating(player)) {
            event.setCancelled(true);
            return;
        }
        Match match = plugin.getMatchManager().getMatch(player);
        if (match != null && (!match.isAlive(player.getUniqueId()) || match.getState() == MatchState.ENDING)) {
            event.setCancelled(true);
            return;
        }
        if (match == null && plugin.getLobbyItemManager().isEnabled()) {
            ItemStack current = event.getCurrentItem();
            ItemStack hotbar = event.getHotbarButton() >= 0 ? player.getInventory().getItem(event.getHotbarButton()) : null;
            if (plugin.getLobbyItemManager().match(current) != null || plugin.getLobbyItemManager().match(hotbar) != null) {
                if (!player.hasPermission("duels.admin") || player.getGameMode().name().equals("SURVIVAL")) {
                    event.setCancelled(true);
                    Bukkit.getScheduler().runTask(plugin, player::updateInventory);
                }
            }
        }
    }
}

package de.theredend2000.duels.listeners;

import de.theredend2000.duels.menu.Button;
import de.theredend2000.duels.menu.Menu;
import de.theredend2000.duels.util.Materials;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

public class MenuListener implements Listener {
    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) return;
        Inventory top = event.getInventory();
        if (!(top.getHolder() instanceof Menu)) return;
        Menu menu = (Menu) top.getHolder();
        Player player = (Player) event.getWhoClicked();

        boolean bottomClick = event.getClickedInventory() != null && !event.getClickedInventory().equals(top);
        boolean allowed = menu.allowPlayerInventory() && bottomClick
                && event.getAction() != InventoryAction.MOVE_TO_OTHER_INVENTORY
                && event.getAction() != InventoryAction.COLLECT_TO_CURSOR
                && event.getAction() != InventoryAction.UNKNOWN;
        event.setCancelled(!allowed);

        if (menu.isClosing()) {
            event.setCancelled(true);
            player.updateInventory();
            return;
        }
        if (event.getClickedInventory() != null) {
            menu.performClick(event);
        }
        if (event.isCancelled()) {
            player.updateInventory();
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent event) {
        Inventory top = event.getInventory();
        if (!(top.getHolder() instanceof Menu)) return;
        Menu menu = (Menu) top.getHolder();
        if (menu.isClosing()) {
            event.setCancelled(true);
            return;
        }
        menu.handleDrag(event);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player)) return;
        Inventory inventory = event.getInventory();
        if (!(inventory.getHolder() instanceof Menu)) return;
        Menu menu = (Menu) inventory.getHolder();
        if (menu.isReopening()) return;
        menu.markClosing();
        menu.handleClose(event);
        Player player = (Player) event.getPlayer();
        ItemStack cursor = player.getItemOnCursor();
        if (!Materials.isAir(cursor) && !menu.allowPlayerInventory()) {
            player.setItemOnCursor(null);
            for (ItemStack leftover : player.getInventory().addItem(cursor).values()) {
                player.getWorld().dropItem(player.getLocation(), leftover);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        Button.removeCooldown(event.getPlayer().getUniqueId());
    }
}

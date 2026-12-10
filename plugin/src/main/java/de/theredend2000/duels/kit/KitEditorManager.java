package de.theredend2000.duels.kit;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.data.model.PlayerData;
import de.theredend2000.duels.managers.MessageManager;
import de.theredend2000.duels.menu.player.KitEditorMenu;
import de.theredend2000.duels.platform.PlatformAccess;
import de.theredend2000.duels.player.PlayerState;
import de.theredend2000.duels.util.ItemSerializer;
import de.theredend2000.duels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class KitEditorManager {
    private final Main plugin;
    private final Map<UUID, Kit> sessions = new HashMap<>();

    public KitEditorManager(Main plugin) {
        this.plugin = plugin;
    }

    private MessageManager msg() {
        return plugin.getMessageManager();
    }

    public boolean isEditing(Player player) {
        return sessions.containsKey(player.getUniqueId());
    }

    public Kit getKit(Player player) {
        return sessions.get(player.getUniqueId());
    }

    public void start(Player player, Kit kit) {
        if (kit == null || !kit.isEditable() || kit.isEmpty()) {
            msg().send(player, "kit-editor.not-editable");
            return;
        }
        if (plugin.getMatchManager().isInMatch(player) || plugin.getSpectateManager().isSpectating(player)) {
            msg().send(player, "general.busy");
            return;
        }
        if (isEditing(player)) {
            finish(player);
        }
        plugin.getQueueManager().leave(player, false);
        plugin.getPlayerStateManager().save(player);
        sessions.put(player.getUniqueId(), kit);
        PlayerState.clear(player);
        ItemStack[] layout = loadLayout(player, kit);
        PlatformAccess.get().setStorageContents(player.getInventory(), copy(layout != null ? layout : kit.getStorage()));
        player.updateInventory();
        msg().send(player, "kit-editor.started", "%kit%", Text.color(kit.getDisplayName()));
        new KitEditorMenu(player, plugin, kit).open();
    }

    private ItemStack[] loadLayout(Player player, Kit kit) {
        String raw = plugin.getPlayerDataManager().get(player).getLayout(kit.getName());
        if (raw == null) return null;
        try {
            ItemStack[] layout = ItemSerializer.resize(ItemSerializer.fromBase64(raw), 36);
            return kit.isValidLayout(layout) ? layout : null;
        } catch (Exception e) {
            return null;
        }
    }

    private static ItemStack[] copy(ItemStack[] items) {
        ItemStack[] result = new ItemStack[36];
        for (int i = 0; i < Math.min(36, items.length); i++) {
            result[i] = items[i] == null ? null : items[i].clone();
        }
        return result;
    }

    public void save(Player player) {
        Kit kit = sessions.get(player.getUniqueId());
        if (kit == null) return;
        ItemStack cursor = player.getItemOnCursor();
        if (cursor != null && !cursor.getType().name().equals("AIR")) {
            player.getInventory().addItem(cursor);
            player.setItemOnCursor(null);
        }
        ItemStack[] layout = PlatformAccess.get().getStorageContents(player.getInventory());
        if (!kit.isValidLayout(layout)) {
            msg().send(player, "kit-editor.invalid");
            return;
        }
        PlayerData data = plugin.getPlayerDataManager().get(player);
        data.setLayout(kit.getName(), ItemSerializer.toBase64(layout));
        plugin.getPlayerDataManager().save(data);
        msg().send(player, "kit-editor.saved", "%kit%", Text.color(kit.getDisplayName()));
        finish(player);
    }

    public void reset(Player player) {
        Kit kit = sessions.get(player.getUniqueId());
        if (kit == null) return;
        player.setItemOnCursor(null);
        PlatformAccess.get().setStorageContents(player.getInventory(), copy(kit.getStorage()));
        PlayerData data = plugin.getPlayerDataManager().get(player);
        data.setLayout(kit.getName(), null);
        plugin.getPlayerDataManager().save(data);
        player.updateInventory();
        msg().send(player, "kit-editor.reset", "%kit%", Text.color(kit.getDisplayName()));
    }

    public void cancel(Player player) {
        if (!isEditing(player)) return;
        msg().send(player, "kit-editor.cancelled");
        finish(player);
    }

    private void finish(Player player) {
        sessions.remove(player.getUniqueId());
        player.setItemOnCursor(null);
        if (player.getOpenInventory() != null) {
            Bukkit.getScheduler().runTask(plugin, player::closeInventory);
        }
        plugin.getPlayerStateManager().restore(player, null);
    }

    public void handleQuit(Player player) {
        if (isEditing(player)) finish(player);
    }

    public void stopAll() {
        for (UUID uuid : new ArrayList<>(sessions.keySet())) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) finish(player);
        }
        sessions.clear();
    }
}

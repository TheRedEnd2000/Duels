package de.theredend2000.duels.listeners;

import de.theredend2000.duels.Main;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public class ChatInputListener implements Listener {
    private static final class Prompt {
        private final Consumer<String> callback;
        private final Runnable onCancel;
        private final long expiresAt;

        private Prompt(Consumer<String> callback, Runnable onCancel, long expiresAt) {
            this.callback = callback;
            this.onCancel = onCancel;
            this.expiresAt = expiresAt;
        }
    }

    private final Main plugin;
    private final Map<UUID, Prompt> prompts = new ConcurrentHashMap<>();

    public ChatInputListener(Main plugin) {
        this.plugin = plugin;
    }

    public void prompt(Player player, String messageKey, Consumer<String> callback, Runnable onCancel, String... placeholders) {
        player.closeInventory();
        long timeout = plugin.getConfig().getLong("menus.chat-input-timeout-seconds", 60) * 1000L;
        prompts.put(player.getUniqueId(), new Prompt(callback, onCancel, System.currentTimeMillis() + timeout));
        plugin.getMessageManager().send(player, messageKey, placeholders);
        plugin.getMessageManager().send(player, "general.chat-input-cancel-hint",
                "%word%", plugin.getConfig().getString("menus.cancel-word", "cancel"));
    }

    public boolean isPrompted(Player player) {
        return prompts.containsKey(player.getUniqueId());
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent event) {
        final Player player = event.getPlayer();
        final Prompt prompt = prompts.remove(player.getUniqueId());
        if (prompt == null) return;
        event.setCancelled(true);
        final String message = event.getMessage().trim();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (System.currentTimeMillis() > prompt.expiresAt
                    || message.equalsIgnoreCase(plugin.getConfig().getString("menus.cancel-word", "cancel"))) {
                plugin.getMessageManager().send(player, "general.chat-input-cancelled");
                if (prompt.onCancel != null) prompt.onCancel.run();
                return;
            }
            prompt.callback.accept(message);
        });
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        prompts.remove(event.getPlayer().getUniqueId());
    }
}

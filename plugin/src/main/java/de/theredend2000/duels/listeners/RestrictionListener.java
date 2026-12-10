package de.theredend2000.duels.listeners;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.match.Match;
import de.theredend2000.duels.party.Party;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;

import java.util.Iterator;
import java.util.List;
import java.util.Locale;

public class RestrictionListener implements Listener {
    private static final String[] ALWAYS_ALLOWED = {"duel", "duels", "party", "p", "leave", "spectate"};

    private final Main plugin;

    public RestrictionListener(Main plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (player.hasPermission("duels.bypass.commands")) return;
        if (!plugin.getMatchManager().isBusy(player)) return;

        String label = event.getMessage().substring(1).split(" ")[0].toLowerCase(Locale.ROOT);
        String stripped = label.contains(":") ? label.substring(label.indexOf(':') + 1) : label;
        for (String allowed : ALWAYS_ALLOWED) {
            if (stripped.equals(allowed)) return;
        }
        for (String allowed : plugin.getConfig().getStringList("restrictions.commands.always-allowed")) {
            if (stripped.equalsIgnoreCase(allowed)) return;
        }
        boolean whitelist = "WHITELIST".equalsIgnoreCase(plugin.getConfig().getString("restrictions.commands.mode", "BLACKLIST"));
        List<String> list = plugin.getConfig().getStringList("restrictions.commands.list");
        boolean listed = false;
        for (String entry : list) {
            String normalized = entry.toLowerCase(Locale.ROOT).replace("/", "");
            if (normalized.equals(label) || normalized.equals(stripped)) {
                listed = true;
                break;
            }
        }
        if (whitelist != listed) {
            event.setCancelled(true);
            plugin.getMessageManager().send(player, "general.command-blocked");
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        String prefix = plugin.getConfig().getString("party.chat-prefix", "@");
        if (prefix != null && !prefix.isEmpty() && !plugin.getPartyManager().isExternal() && event.getMessage().startsWith(prefix)) {
            Party party = plugin.getPartyManager().getParty(player);
            if (party != null) {
                event.setCancelled(true);
                final String message = event.getMessage().substring(prefix.length()).trim();
                plugin.getServer().getScheduler().runTask(plugin, () -> plugin.getPartyManager().chat(player, message));
                return;
            }
        }
        if (!plugin.getConfig().getBoolean("match.chat.isolate", false)) return;
        Match match = plugin.getMatchManager().getMatch(player);
        if (match == null) match = plugin.getSpectateManager().getMatch(player);
        if (match == null) return;
        final Match own = match;
        Iterator<Player> iterator = event.getRecipients().iterator();
        while (iterator.hasNext()) {
            Player recipient = iterator.next();
            Match other = plugin.getMatchManager().getMatch(recipient);
            if (other == null) other = plugin.getSpectateManager().getMatch(recipient);
            if (other != own) {
                try {
                    iterator.remove();
                } catch (UnsupportedOperationException ignored) {
                    return;
                }
            }
        }
    }
}

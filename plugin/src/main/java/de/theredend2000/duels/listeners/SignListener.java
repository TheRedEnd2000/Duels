package de.theredend2000.duels.listeners;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.match.MatchType;
import de.theredend2000.duels.util.Text;
import org.bukkit.block.BlockState;
import org.bukkit.block.Sign;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.SignChangeEvent;
import org.bukkit.event.player.PlayerInteractEvent;

import java.util.Locale;

public class SignListener implements Listener {
    private final Main plugin;

    public SignListener(Main plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCreate(SignChangeEvent event) {
        if (!"[duels]".equalsIgnoreCase(Text.strip(event.getLine(0)))) return;
        Player player = event.getPlayer();
        if (!player.hasPermission("duels.admin.signs")) {
            plugin.getMessageManager().send(player, "general.no-permission");
            event.setCancelled(true);
            return;
        }
        String action = event.getLine(1) == null ? "" : Text.strip(event.getLine(1)).toLowerCase(Locale.ROOT);
        String kitName = event.getLine(2) == null ? "" : Text.strip(event.getLine(2));
        Kit kit = plugin.getKitManager().get(kitName);
        boolean needsKit = action.equals("unranked") || action.equals("ranked") || action.equals("party");
        if (!action.matches("unranked|ranked|party|menu|leave") || (needsKit && kit == null)) {
            plugin.getMessageManager().send(player, "signs.invalid");
            return;
        }
        event.setLine(0, plugin.getMessageManager().plain("signs.header"));
        event.setLine(1, plugin.getMessageManager().plain("signs.action." + action));
        event.setLine(2, kit == null ? "" : Text.color(kit.getDisplayName()));
        event.setLine(3, kit == null ? "" : Text.color("&8" + kit.getName()));
        plugin.getMessageManager().send(player, "signs.created");
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null) return;
        BlockState state = event.getClickedBlock().getState();
        if (!(state instanceof Sign)) return;
        @SuppressWarnings("deprecation")
        String[] lines = ((Sign) state).getLines();
        if (!Text.strip(lines[0]).equals(Text.strip(plugin.getMessageManager().plain("signs.header")))) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        String actionLine = Text.strip(lines[1]);
        Kit kit = plugin.getKitManager().get(Text.strip(lines[3]));
        for (String action : new String[]{"unranked", "ranked", "party", "menu", "leave"}) {
            if (!actionLine.equals(Text.strip(plugin.getMessageManager().plain("signs.action." + action)))) continue;
            switch (action) {
                case "unranked":
                    plugin.getQueueManager().join(player, kit, MatchType.UNRANKED);
                    break;
                case "ranked":
                    plugin.getQueueManager().join(player, kit, MatchType.RANKED);
                    break;
                case "party":
                    plugin.getQueueManager().join(player, kit, MatchType.PARTY_QUEUE);
                    break;
                case "leave":
                    plugin.getQueueManager().leave(player, false);
                    break;
                default:
                    plugin.getMenuOpener().open(player, "main");
                    break;
            }
            return;
        }
    }
}

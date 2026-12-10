package de.theredend2000.duels.menu.player;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.match.MatchType;
import de.theredend2000.duels.menu.PagedMenu;
import de.theredend2000.duels.queue.Queue;
import de.theredend2000.duels.util.ItemBuilder;
import de.theredend2000.duels.util.Text;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class QueueMenu extends PagedMenu<Kit> {
    private final MatchType type;

    public QueueMenu(Player player, Main plugin, MatchType type) {
        super(player, plugin);
        this.type = type;
    }

    @Override
    public String getTitle() {
        return msg().plain("gui.queue.title", "%type%", msg().plain("types." + type.getKey()));
    }

    @Override
    protected int autoRefreshTicks() {
        return 20;
    }

    @Override
    protected List<Kit> getEntries() {
        List<Kit> kits = new ArrayList<>();
        for (Kit kit : plugin.getKitManager().getSorted(true)) {
            if (!(type == MatchType.RANKED ? kit.isRanked() : kit.isUnranked())) continue;
            if (!kit.canUse(player) || !plugin.getArenaManager().hasReadyArena(kit)) continue;
            kits.add(kit);
        }
        return kits;
    }

    @Override
    protected void setStaticItems() {
        XMaterial material = type == MatchType.RANKED ? XMaterial.DIAMOND_SWORD : type == MatchType.PARTY_QUEUE ? XMaterial.CAKE : XMaterial.IRON_SWORD;
        item(4, icon(material, "gui.queue.info",
                "%type%", msg().plain("types." + type.getKey()),
                "%queued%", String.valueOf(plugin.getQueueManager().countAllQueued())));
        Queue current = plugin.getQueueManager().getQueue(player);
        if (current != null) {
            button(53, icon(XMaterial.RED_DYE, "gui.queue.leave", "%kit%", Text.color(current.getKit().getDisplayName())), e -> {
                plugin.getQueueManager().leave(player, false);
                refresh();
            });
        }
    }

    @Override
    protected ItemStack render(Kit kit) {
        Queue current = plugin.getQueueManager().getQueue(player);
        boolean queued = current != null && current.getKit() == kit && current.getType() == type;
        ItemBuilder builder = KitIcons.base(plugin, kit).amount(Math.max(1, plugin.getQueueManager().countQueued(kit, type)));
        List<String> lore = new ArrayList<>();
        for (String line : kit.getDescription()) lore.add(line);
        lore.addAll(msg().getList("gui.queue.kit-lore",
                "%playing%", String.valueOf(plugin.getMatchManager().countPlayersInMatches(kit, type)),
                "%queued%", String.valueOf(plugin.getQueueManager().countQueued(kit, type)),
                "%arenas%", String.valueOf(plugin.getArenaManager().countAvailable(kit))));
        if (type == MatchType.RANKED) {
            lore.addAll(msg().getList("gui.queue.kit-lore-ranked", "%elo%", String.valueOf(
                    plugin.getPlayerDataManager().get(player).getKitStats(kit.getName(), plugin.getPlayerDataManager().getDefaultElo()).getElo())));
        }
        lore.add("");
        lore.add(msg().plain(queued ? "gui.queue.click-leave" : "gui.queue.click-join"));
        return builder.lore(lore).glow(queued).hideFlags().build();
    }

    @Override
    protected void click(Kit kit, InventoryClickEvent event) {
        plugin.getQueueManager().join(player, kit, type);
        if (plugin.getQueueManager().isQueued(player) || !plugin.getMatchManager().isInMatch(player)) {
            refresh();
        }
    }
}

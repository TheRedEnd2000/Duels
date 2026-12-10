package de.theredend2000.duels.menu.player;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.data.model.KitStats;
import de.theredend2000.duels.data.model.PlayerData;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.menu.Menu;
import de.theredend2000.duels.util.ItemBuilder;
import de.theredend2000.duels.util.Tasks;
import de.theredend2000.duels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.UUID;

public class StatsMenu extends Menu {
    private static final int[] KIT_SLOTS = {28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43};

    private final PlayerData data;

    private StatsMenu(Player player, Main plugin, PlayerData data) {
        super(player, plugin);
        this.data = data;
    }

    public static void open(Player viewer, Main plugin, UUID target, Menu previous) {
        Tasks.then(plugin.getPlayerDataManager().lookup(target), data -> {
            if (data == null) {
                plugin.getMessageManager().send(viewer, "general.player-not-found");
                return;
            }
            new StatsMenu(viewer, plugin, data).setPreviousMenu(previous).open();
        });
    }

    public static void open(Player viewer, Main plugin, String name, Menu previous) {
        Tasks.then(plugin.getPlayerDataManager().lookup(name), data -> {
            if (data == null) {
                plugin.getMessageManager().send(viewer, "general.player-not-found");
                return;
            }
            new StatsMenu(viewer, plugin, data).setPreviousMenu(previous).open();
        });
    }

    @Override
    public String getTitle() {
        return msg().plain("gui.stats.title", "%player%", data.getName() == null ? "?" : data.getName());
    }

    @Override
    public int getRows() {
        return 6;
    }



    @Override
    protected void setItems() {
        Player online = Bukkit.getPlayer(data.getUuid());
        ItemBuilder head = new ItemBuilder(XMaterial.PLAYER_HEAD);
        head.skullOwner(online != null ? online : Bukkit.getOfflinePlayer(data.getUuid()));
        item(4, head.name(msg().plain("gui.stats.head.name", "%player%", data.getName()))
                .lore(msg().getList("gui.stats.head.lore",
                        "%status%", msg().plain(online != null ? "gui.stats.online" : "gui.stats.offline")))
                .build());

        item(19, icon(XMaterial.NETHER_STAR, "gui.stats.elo", "%value%", String.valueOf(data.getElo())));
        item(20, icon(XMaterial.EMERALD, "gui.stats.wins", "%value%", String.valueOf(data.getWins()),
                "%winrate%", Text.winRate(data.getWins(), data.getLosses())));
        item(21, icon(XMaterial.REDSTONE, "gui.stats.losses", "%value%", String.valueOf(data.getLosses()),
                "%draws%", String.valueOf(data.getDraws())));
        item(22, icon(XMaterial.IRON_SWORD, "gui.stats.kd", "%kills%", String.valueOf(data.getKills()),
                "%deaths%", String.valueOf(data.getDeaths()), "%kd%", Text.kd(data.getKills(), data.getDeaths())));
        item(23, icon(XMaterial.BLAZE_POWDER, "gui.stats.winstreak", "%value%", String.valueOf(data.getWinstreak())));
        item(24, icon(XMaterial.GOLD_INGOT, "gui.stats.best-winstreak", "%value%", String.valueOf(data.getBestWinstreak())));
        item(25, icon(XMaterial.BOOK, "gui.stats.matches", "%value%", String.valueOf(data.getMatches())));

        List<Kit> kits = plugin.getKitManager().getSorted(true);
        int i = 0;
        for (Kit kit : kits) {
            if (i >= KIT_SLOTS.length) break;
            KitStats stats = data.peekKitStats(kit.getName());
            int elo = stats == null ? plugin.getPlayerDataManager().getDefaultElo() : stats.getElo();
            int wins = stats == null ? 0 : stats.getWins();
            int losses = stats == null ? 0 : stats.getLosses();
            item(KIT_SLOTS[i++], KitIcons.base(plugin, kit).lore(msg().getList("gui.stats.kit-lore",
                    "%elo%", kit.isRanked() ? String.valueOf(elo) : "-",
                    "%wins%", String.valueOf(wins),
                    "%losses%", String.valueOf(losses),
                    "%winrate%", Text.winRate(wins, losses))).build());
        }

        final boolean own = data.getUuid().equals(player.getUniqueId());
        final boolean replays = plugin.getReplayManager() != null
                && (own ? player.hasPermission("duels.replay") : player.hasPermission("duels.replay.others"));
        button(replays ? 51 : 50, icon(XMaterial.OAK_SIGN, "gui.stats.search", "%player%", data.getName() == null ? "?" : data.getName()), e -> {
            if (e.isRightClick()) {
                if (!data.getUuid().equals(player.getUniqueId())) {
                    StatsMenu.open(player, plugin, player.getUniqueId(), previousMenu);
                }
                return;
            }
            plugin.getChatInput().prompt(player, "gui.stats.search-prompt", input ->
                    Tasks.then(plugin.getPlayerDataManager().lookup(input.trim()), found -> {
                        if (found == null) {
                            msg().send(player, "general.player-not-found");
                            open();
                            return;
                        }
                        new StatsMenu(player, plugin, found).setPreviousMenu(previousMenu).open();
                    }), this::open);
        });
        button(replays ? 50 : 48, icon(XMaterial.CLOCK, "gui.stats.history"),
                e -> new MatchHistoryMenu(player, plugin, data.getUuid(), data.getName()).setPreviousMenu(this).open());
        if (replays) {
            button(48, icon(XMaterial.ENDER_EYE, "gui.stats.replays",
                    "%count%", String.valueOf(plugin.getReplayManager().getStore().list(data.getUuid()).size())), e -> {
                if (!own && !player.hasPermission("duels.replay.others")) {
                    msg().send(player, "general.no-permission");
                    return;
                }
                new ReplayListMenu(player, plugin, data.getUuid(), data.getName()).setPreviousMenu(this).open();
            });
        }
        fillBorder();
        fill();
    }
}

package de.theredend2000.duels.menu.player;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.data.model.PlayerData;
import de.theredend2000.duels.match.MatchType;
import de.theredend2000.duels.menu.Menu;
import de.theredend2000.duels.util.ItemBuilder;
import de.theredend2000.duels.util.Text;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class MainMenu extends Menu {
    public MainMenu(Player player, Main plugin) {
        super(player, plugin);
    }

    @Override
    public String getTitle() {
        return msg().plain("gui.main.title");
    }

    @Override
    public int getRows() {
        return 5;
    }

    @Override
    protected int autoRefreshTicks() {
        return 40;
    }

    @Override
    protected void setItems() {
        PlayerData data = plugin.getPlayerDataManager().get(player);
        item(4, new ItemBuilder(XMaterial.PLAYER_HEAD).skullOwner(player)
                .name(msg().plain("gui.main.profile.name", "%player%", player.getName()))
                .lore(msg().getList("gui.main.profile.lore",
                        "%elo%", String.valueOf(data.getElo()),
                        "%wins%", String.valueOf(data.getWins()),
                        "%losses%", String.valueOf(data.getLosses()),
                        "%winrate%", Text.winRate(data.getWins(), data.getLosses()),
                        "%winstreak%", String.valueOf(data.getWinstreak()),
                        "%kd%", Text.kd(data.getKills(), data.getDeaths())))
                .build());

        String inMatch = String.valueOf(plugin.getMatchManager().countPlayersInMatches(null, null));
        String queued = String.valueOf(plugin.getQueueManager().countAllQueued());

        boolean unranked = false;
        boolean ranked = false;
        boolean editable = false;
        for (de.theredend2000.duels.kit.Kit kit : plugin.getKitManager().getSorted(true)) {
            if (!kit.canUse(player) || !plugin.getArenaManager().hasReadyArena(kit)) continue;
            if (kit.isUnranked()) unranked = true;
            if (kit.isRanked()) ranked = true;
            if (kit.isEditable() && !kit.isEmpty()) editable = true;
        }
        List<ItemStack> top = new ArrayList<>();
        List<Consumer<InventoryClickEvent>> topActions = new ArrayList<>();
        if (unranked) {
            top.add(icon(XMaterial.IRON_SWORD, "gui.main.unranked",
                    "%playing%", String.valueOf(plugin.getMatchManager().countPlayersInMatches(null, MatchType.UNRANKED)), "%queued%", queued));
            topActions.add(e -> new QueueMenu(player, plugin, MatchType.UNRANKED).setPreviousMenu(this).open());
        }
        if (ranked) {
            top.add(icon(XMaterial.DIAMOND_SWORD, "gui.main.ranked",
                    "%playing%", String.valueOf(plugin.getMatchManager().countPlayersInMatches(null, MatchType.RANKED)), "%elo%", String.valueOf(data.getElo())));
            topActions.add(e -> new QueueMenu(player, plugin, MatchType.RANKED).setPreviousMenu(this).open());
        }
        top.add(icon(XMaterial.NAME_TAG, "gui.main.duel"));
        topActions.add(e -> new PlayerSelectMenu(player, plugin, target -> new DuelSetupMenu(player, plugin, target, false).setPreviousMenu(this).open())
                .setPreviousMenu(this).open());
        top.add(icon(XMaterial.CAKE, "gui.main.party",
                "%status%", plugin.getPartyManager().isInParty(player)
                        ? msg().plain("gui.main.party.in-party", "%size%", String.valueOf(plugin.getPartyManager().getParty(player).size()))
                        : msg().plain("gui.main.party.no-party")));
        topActions.add(e -> new PartyMenu(player, plugin).setPreviousMenu(this).open());
        int[] topSlots = centered(22, top.size());
        for (int i = 0; i < top.size(); i++) button(topSlots[i], top.get(i), topActions.get(i));

        List<ItemStack> middle = new ArrayList<>();
        List<Consumer<InventoryClickEvent>> middleActions = new ArrayList<>();
        middle.add(icon(XMaterial.ENDER_EYE, "gui.main.spectate",
                "%matches%", String.valueOf(plugin.getMatchManager().getMatches().size())));
        middleActions.add(e -> new SpectateMenu(player, plugin).setPreviousMenu(this).open());
        if (editable) {
            middle.add(icon(XMaterial.BOOK, "gui.main.kit-editor"));
            middleActions.add(e -> KitSelectMenu.forEditor(player, plugin).setPreviousMenu(this).open());
        }
        middle.add(icon(XMaterial.GOLD_INGOT, "gui.main.leaderboard"));
        middleActions.add(e -> new LeaderboardMenu(player, plugin, null, null).setPreviousMenu(this).open());
        int[] middleSlots = centered(31, middle.size());
        for (int i = 0; i < middle.size(); i++) button(middleSlots[i], middle.get(i), middleActions.get(i));
        button(39, icon(XMaterial.PAPER, "gui.main.stats", "%in_match%", inMatch),
                e -> StatsMenu.open(player, plugin, player.getUniqueId(), this));
        button(41, icon(XMaterial.COMPARATOR, "gui.main.settings"),
                e -> new SettingsMenu(player, plugin).setPreviousMenu(this).open());
        fillBorder();
        fill();
    }
}

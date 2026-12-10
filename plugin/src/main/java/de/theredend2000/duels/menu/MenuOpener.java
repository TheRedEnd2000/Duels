package de.theredend2000.duels.menu;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.match.MatchType;
import de.theredend2000.duels.menu.player.DuelSetupMenu;
import de.theredend2000.duels.menu.player.KitSelectMenu;
import de.theredend2000.duels.menu.player.LeaderboardMenu;
import de.theredend2000.duels.menu.player.MainMenu;
import de.theredend2000.duels.menu.player.PartyMenu;
import de.theredend2000.duels.menu.player.PlayerSelectMenu;
import de.theredend2000.duels.menu.player.QueueMenu;
import de.theredend2000.duels.menu.player.SettingsMenu;
import de.theredend2000.duels.menu.player.SpectateMenu;
import de.theredend2000.duels.menu.player.StatsMenu;
import org.bukkit.entity.Player;

import java.util.Locale;

public class MenuOpener {
    public static final String[] NAMES = {"main", "unranked", "ranked", "party-queue", "duel", "party", "spectate",
            "kit-editor", "leaderboard", "stats", "settings"};

    private final Main plugin;

    public MenuOpener(Main plugin) {
        this.plugin = plugin;
    }

    public void open(Player player, String name) {
        switch (name.toLowerCase(Locale.ROOT)) {
            case "unranked":
                new QueueMenu(player, plugin, MatchType.UNRANKED).open();
                break;
            case "ranked":
                new QueueMenu(player, plugin, MatchType.RANKED).open();
                break;
            case "party-queue":
                new QueueMenu(player, plugin, MatchType.PARTY_QUEUE).open();
                break;
            case "duel":
                new PlayerSelectMenu(player, plugin, target -> new DuelSetupMenu(player, plugin, target, false).open()).open();
                break;
            case "party":
                new PartyMenu(player, plugin).open();
                break;
            case "spectate":
                new SpectateMenu(player, plugin).open();
                break;
            case "kit-editor":
            case "editor":
                KitSelectMenu.forEditor(player, plugin).open();
                break;
            case "leaderboard":
            case "top":
                new LeaderboardMenu(player, plugin, null, null).open();
                break;
            case "stats":
                StatsMenu.open(player, plugin, player.getUniqueId(), null);
                break;
            case "settings":
                new SettingsMenu(player, plugin).open();
                break;
            default:
                new MainMenu(player, plugin).open();
                break;
        }
    }
}

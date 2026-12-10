package de.theredend2000.duels.commands;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.managers.MessageManager;
import de.theredend2000.duels.match.Match;
import de.theredend2000.duels.match.MatchType;
import de.theredend2000.duels.match.PostMatchInventory;
import de.theredend2000.duels.menu.MenuOpener;
import de.theredend2000.duels.menu.player.DuelSetupMenu;
import de.theredend2000.duels.menu.player.KitSelectMenu;
import de.theredend2000.duels.menu.player.MainMenu;
import de.theredend2000.duels.menu.player.PostMatchInventoryMenu;
import de.theredend2000.duels.menu.player.StatsMenu;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class DuelCommand implements CommandExecutor, TabCompleter {
    private static final List<String> SUBCOMMANDS = Arrays.asList("accept", "deny", "leave", "queue", "spectate", "stats",
            "top", "editkit", "settings", "menu", "party", "replays", "help");

    private final PartyCommand partyCommand;

    private final Main plugin;

    public DuelCommand(Main plugin) {
        this.plugin = plugin;
        this.partyCommand = new PartyCommand(plugin);
    }

    private MessageManager msg() {
        return plugin.getMessageManager();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            msg().send(sender, "general.only-players");
            return true;
        }
        Player player = (Player) sender;
        if (args.length > 0 && (args[0].equalsIgnoreCase("party") || args[0].equalsIgnoreCase("p"))) {
            return partyCommand.onCommand(sender, Arrays.copyOfRange(args, 1, args.length));
        }
        if (!player.hasPermission("duels.use")) {
            msg().send(player, "general.no-permission");
            return true;
        }
        if (args.length == 0) {
            if (plugin.getMatchManager().isBusy(player)) {
                msg().send(player, "general.busy");
                return true;
            }
            new MainMenu(player, plugin).open();
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "accept":
                if (args.length < 2) {
                    msg().send(player, "general.usage", "%usage%", "/duel accept <player>");
                    return true;
                }
                plugin.getRequestManager().accept(player, Bukkit.getPlayerExact(args[1]));
                return true;
            case "deny":
                if (args.length < 2) {
                    msg().send(player, "general.usage", "%usage%", "/duel deny <player>");
                    return true;
                }
                plugin.getRequestManager().deny(player, Bukkit.getPlayerExact(args[1]));
                return true;
            case "leave":
                leave(player);
                return true;
            case "queue":
                if (args.length < 2) {
                    plugin.getMenuOpener().open(player, args.length > 2 && args[2].equalsIgnoreCase("ranked") ? "ranked" : "unranked");
                    return true;
                }
                Kit kit = plugin.getKitManager().get(args[1]);
                if (kit == null) {
                    msg().send(player, "kit.not-found", "%kit%", args[1]);
                    return true;
                }
                MatchType type = MatchType.UNRANKED;
                if (args.length > 2) {
                    if (args[2].equalsIgnoreCase("ranked")) type = MatchType.RANKED;
                    if (args[2].equalsIgnoreCase("party") || args[2].equalsIgnoreCase("2v2")) type = MatchType.PARTY_QUEUE;
                }
                plugin.getQueueManager().join(player, kit, type);
                return true;
            case "spectate":
            case "spec":
                if (args.length < 2) {
                    plugin.getMenuOpener().open(player, "spectate");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                Match match = target == null ? null : plugin.getMatchManager().getMatch(target);
                if (match == null) {
                    msg().send(player, "spectate.not-in-match");
                    return true;
                }
                plugin.getSpectateManager().start(player, match, target);
                return true;
            case "stats":
                if (args.length > 1) {
                    StatsMenu.open(player, plugin, args[1], null);
                } else {
                    StatsMenu.open(player, plugin, player.getUniqueId(), null);
                }
                return true;
            case "top":
            case "leaderboard":
                plugin.getMenuOpener().open(player, "leaderboard");
                return true;
            case "editkit":
            case "kiteditor":
                if (args.length > 1) {
                    plugin.getKitEditorManager().start(player, plugin.getKitManager().get(args[1]));
                } else {
                    KitSelectMenu.forEditor(player, plugin).open();
                }
                return true;
            case "settings":
                plugin.getMenuOpener().open(player, "settings");
                return true;
            case "menu":
                plugin.getMenuOpener().open(player, args.length > 1 ? args[1] : "main");
                return true;
            case "inventory":
            case "inv":
                if (args.length < 3) return true;
                PostMatchInventory inventory = plugin.getMatchManager().getInventory(args[1], args[2]);
                if (inventory == null) {
                    msg().send(player, "match.inventory-expired");
                    return true;
                }
                new PostMatchInventoryMenu(player, plugin, inventory).open();
                return true;
            case "replay":
                if (plugin.getReplayManager() == null) {
                    msg().send(player, "replay.disabled");
                    return true;
                }
                if (args.length < 2) {
                    new de.theredend2000.duels.menu.player.ReplayListMenu(player, plugin, player.getUniqueId(), player.getName()).open();
                    return true;
                }
                plugin.getReplayManager().watch(player, args[1]);
                return true;
            case "replays":
                if (plugin.getReplayManager() == null) {
                    msg().send(player, "replay.disabled");
                    return true;
                }
                if (args.length > 1 && !args[1].equalsIgnoreCase(player.getName())) {
                    if (args[1].equalsIgnoreCase("all") || args[1].equals("*")) {
                        if (!player.hasPermission("duels.replay.others")) {
                            msg().send(player, "general.no-permission");
                            return true;
                        }
                        new de.theredend2000.duels.menu.player.ReplayListMenu(player, plugin, null, null).open();
                        return true;
                    }
                    if (!player.hasPermission("duels.replay.others")) {
                        msg().send(player, "general.no-permission");
                        return true;
                    }
                    @SuppressWarnings("deprecation")
                    org.bukkit.OfflinePlayer other = Bukkit.getOfflinePlayer(args[1]);
                    new de.theredend2000.duels.menu.player.ReplayListMenu(player, plugin, other.getUniqueId(),
                            other.getName() == null ? args[1] : other.getName()).open();
                    return true;
                }
                new de.theredend2000.duels.menu.player.ReplayListMenu(player, plugin, player.getUniqueId(), player.getName()).open();
                return true;
            case "help":
                msg().sendList(player, "help.duel");
                return true;
            default:
                Player opponent = Bukkit.getPlayerExact(args[0]);
                if (opponent == null) {
                    msg().send(player, "general.player-not-found");
                    return true;
                }
                if (!plugin.getRequestManager().canChallenge(player, opponent, false)) return true;
                DuelSetupMenu menu = new DuelSetupMenu(player, plugin, opponent, false);
                if (args.length > 1) {
                    Kit selected = plugin.getKitManager().get(args[1]);
                    if (selected != null) menu.kit(selected);
                }
                menu.open();
                return true;
        }
    }

    private void leave(Player player) {
        if (plugin.getReplayManager() != null && plugin.getReplayManager().isWatching(player)) {
            plugin.getReplayManager().stop(player, false);
        } else if (plugin.getMatchManager().isInMatch(player)) {
            plugin.getMatchManager().leave(player);
        } else if (plugin.getSpectateManager().isSpectating(player)) {
            plugin.getSpectateManager().stop(player, false);
        } else if (plugin.getKitEditorManager().isEditing(player)) {
            plugin.getKitEditorManager().cancel(player);
        } else if (plugin.getQueueManager().isQueued(player)) {
            plugin.getQueueManager().leave(player, false);
        } else {
            msg().send(player, "general.nothing-to-leave");
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> options = new ArrayList<>(SUBCOMMANDS);
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (online != sender) options.add(online.getName());
            }
            return filter(options, args[0]);
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("party") || sub.equals("p")) {
            return partyCommand.onTabComplete(sender, Arrays.copyOfRange(args, 1, args.length));
        }
        if (args.length == 2) {
            switch (sub) {
                case "accept":
                case "deny":
                case "spectate":
                case "spec":
                case "stats":
                    return null;
                case "replays":
                    List<String> names = new ArrayList<>();
                    names.add("all");
                    for (Player online : Bukkit.getOnlinePlayers()) names.add(online.getName());
                    return filter(names, args[1]);
                case "queue":
                case "editkit":
                    return filter(plugin.getKitManager().getNames(), args[1]);
                case "menu":
                    return filter(Arrays.asList(MenuOpener.NAMES), args[1]);
                default:
                    if (Bukkit.getPlayerExact(args[0]) != null) return filter(plugin.getKitManager().getNames(), args[1]);
                    return Collections.emptyList();
            }
        }
        if (args.length == 3 && sub.equals("queue")) {
            return filter(Arrays.asList("unranked", "ranked", "party"), args[2]);
        }
        return Collections.emptyList();
    }

    static List<String> filter(List<String> options, String input) {
        List<String> result = new ArrayList<>();
        String lower = input.toLowerCase(Locale.ROOT);
        for (String option : options) {
            if (option.toLowerCase(Locale.ROOT).startsWith(lower)) result.add(option);
        }
        return result;
    }
}

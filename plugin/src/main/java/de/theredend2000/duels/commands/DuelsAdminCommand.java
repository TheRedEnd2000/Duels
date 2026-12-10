package de.theredend2000.duels.commands;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.arena.Arena;
import de.theredend2000.duels.data.model.PlayerData;
import de.theredend2000.duels.data.model.StatType;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.managers.ItemManager;
import de.theredend2000.duels.managers.MessageManager;
import de.theredend2000.duels.match.Match;
import de.theredend2000.duels.menu.admin.AdminMenu;
import de.theredend2000.duels.menu.admin.ArenaEditorMenu;
import de.theredend2000.duels.menu.admin.ArenaListMenu;
import de.theredend2000.duels.menu.admin.KitAdminMenu;
import de.theredend2000.duels.menu.admin.KitListMenu;
import de.theredend2000.duels.platform.PlatformAccess;
import de.theredend2000.duels.util.LazyLocation;
import de.theredend2000.duels.util.Materials;
import de.theredend2000.duels.util.Tasks;
import de.theredend2000.duels.util.Text;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class DuelsAdminCommand implements CommandExecutor, TabCompleter {
    private static final List<String> SUBCOMMANDS = Arrays.asList("arena", "kit", "lobby", "setlobby", "wand", "stats", "match",
            "reload", "migrate", "help");
    private static final List<String> ARENA_SUB = Arrays.asList("create", "delete", "edit", "list", "setspawn", "setregion",
            "rename", "tp", "enable", "disable");
    private static final List<String> KIT_SUB = Arrays.asList("create", "save", "delete", "edit", "load", "list", "seticon", "rename");

    private final Main plugin;

    public DuelsAdminCommand(Main plugin) {
        this.plugin = plugin;
    }

    private MessageManager msg() {
        return plugin.getMessageManager();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("duels.admin")) {
            msg().send(sender, "general.no-permission");
            return true;
        }
        Player player = sender instanceof Player ? (Player) sender : null;
        if (args.length == 0) {
            if (player == null) {
                msg().sendList(sender, "help.admin");
            } else {
                new AdminMenu(player, plugin).open();
            }
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "arena":
                if (player == null) return onlyPlayers(sender);
                arena(player, args);
                return true;
            case "kit":
                if (player == null) return onlyPlayers(sender);
                kit(player, args);
                return true;
            case "setlobby":
                if (player == null) return onlyPlayers(sender);
                plugin.getLobbyManager().setLobby(player.getLocation());
                msg().send(player, "admin.lobby-set");
                return true;
            case "lobby":
                String lobbyAction = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "";
                if (lobbyAction.equals("reset") || lobbyAction.equals("remove")) {
                    plugin.getLobbyManager().resetLobby();
                    msg().send(sender, "admin.lobby-reset");
                    return true;
                }
                if (player == null) return onlyPlayers(sender);
                if (lobbyAction.equals("set")) {
                    plugin.getLobbyManager().setLobby(player.getLocation());
                    msg().send(player, "admin.lobby-set");
                } else if (lobbyAction.equals("tp")) {
                    if (plugin.getLobbyManager().getRawLobby() == null || plugin.getLobbyManager().getRawLobby().toLocation() == null) {
                        msg().send(player, "admin.no-lobby");
                    } else {
                        player.teleport(plugin.getLobbyManager().getRawLobby().toLocation());
                    }
                } else {
                    msg().send(player, "general.usage", "%usage%", "/duels lobby <set|reset|tp>");
                }
                return true;
            case "wand":
                if (player == null) return onlyPlayers(sender);
                plugin.getItemManager().give(player, ItemManager.WAND);
                msg().send(player, "arena.wand-received");
                return true;
            case "stats":
                stats(sender, args);
                return true;
            case "match":
                match(sender, args);
                return true;
            case "reload":
                plugin.reload();
                msg().send(sender, "admin.reloaded");
                return true;
            case "migrate":
                if (args.length < 2) {
                    msg().send(sender, "general.usage", "%usage%", "/duels migrate <yaml|sqlite|mysql|mariadb>");
                    return true;
                }
                plugin.getMigrationService().migrate(sender, args[1]);
                return true;
            default:
                msg().sendList(sender, "help.admin");
                return true;
        }
    }

    private boolean onlyPlayers(CommandSender sender) {
        msg().send(sender, "general.only-players");
        return true;
    }

    private void arena(Player player, String[] args) {
        if (args.length < 2) {
            new ArenaListMenu(player, plugin).open();
            return;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        if (action.equals("list")) {
            msg().send(player, "arena.list-header");
            for (Arena arena : plugin.getArenaManager().getArenas()) {
                msg().send(player, "arena.list-entry", "%arena%", arena.getName(),
                        "%status%", msg().plain("gui.arena-status." + arena.getState().name().toLowerCase(Locale.ROOT)));
            }
            return;
        }
        if (args.length < 3) {
            msg().sendList(player, "help.admin");
            return;
        }
        String name = args[2];
        if (action.equals("create")) {
            if (!Text.isValidName(name)) {
                msg().send(player, "general.invalid-name");
            } else if (plugin.getArenaManager().get(name) != null) {
                msg().send(player, "arena.exists", "%arena%", name);
            } else {
                Arena arena = plugin.getArenaManager().create(name);
                msg().send(player, "arena.created", "%arena%", name);
                new ArenaEditorMenu(player, plugin, arena).open();
            }
            return;
        }
        Arena arena = plugin.getArenaManager().get(name);
        if (arena == null) {
            msg().send(player, "arena.not-found", "%arena%", name);
            return;
        }
        switch (action) {
            case "delete":
                if (arena.getMatch() != null) {
                    msg().send(player, "arena.in-use");
                    return;
                }
                plugin.getArenaManager().remove(arena);
                msg().send(player, "arena.deleted", "%arena%", arena.getName());
                break;
            case "edit":
                new ArenaEditorMenu(player, plugin, arena).open();
                break;
            case "setspawn":
                String which = args.length > 3 ? args[3].toLowerCase(Locale.ROOT) : "";
                Location location = player.getLocation();
                switch (which) {
                    case "a":
                    case "1":
                        arena.setSpawnA(LazyLocation.centered(location));
                        break;
                    case "b":
                    case "2":
                        arena.setSpawnB(LazyLocation.centered(location));
                        break;
                    case "spectator":
                    case "spec":
                        arena.setSpectatorSpawn(LazyLocation.of(location));
                        break;
                    case "lobby":
                        arena.setLobby(LazyLocation.of(location));
                        break;
                    default:
                        msg().send(player, "general.usage", "%usage%", "/duels arena setspawn <arena> <a|b|spectator|lobby>");
                        return;
                }
                plugin.getArenaManager().save(arena);
                msg().send(player, "arena.location-set", "%location%", which, "%arena%", arena.getName());
                break;
            case "setregion":
                if (!plugin.getSelectionManager().hasSelection(player)) {
                    msg().send(player, "arena.no-selection");
                    return;
                }
                arena.setPos1(plugin.getSelectionManager().getPos(player, 0));
                arena.setPos2(plugin.getSelectionManager().getPos(player, 1));
                plugin.getArenaManager().save(arena);
                msg().send(player, "arena.region-set", "%arena%", arena.getName(),
                        "%size%", arena.getRegion() == null ? "-" : arena.getRegion().toDisplay());
                break;
            case "rename":
                if (args.length < 4 || !Text.isValidName(args[3])) {
                    msg().send(player, "general.invalid-name");
                    return;
                }
                if (plugin.getArenaManager().get(args[3]) != null) {
                    msg().send(player, "arena.exists", "%arena%", args[3]);
                    return;
                }
                if (arena.getMatch() != null) {
                    msg().send(player, "arena.in-use");
                    return;
                }
                plugin.getArenaManager().rename(arena, args[3]);
                msg().send(player, "arena.renamed", "%old%", arena.getName(), "%new%", args[3]);
                break;
            case "tp":
                Location target = arena.getSpectatorLocation();
                if (target == null) {
                    msg().send(player, "arena.no-location");
                } else {
                    player.teleport(target);
                }
                break;
            case "enable":
            case "disable":
                arena.setEnabled(action.equals("enable"));
                plugin.getArenaManager().save(arena);
                msg().send(player, arena.isEnabled() ? "arena.enabled" : "arena.disabled", "%arena%", arena.getName());
                break;
            default:
                msg().sendList(player, "help.admin");
                break;
        }
    }

    private void kit(Player player, String[] args) {
        if (args.length < 2) {
            new KitListMenu(player, plugin).open();
            return;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        if (action.equals("list")) {
            msg().send(player, "kit.list-header");
            for (Kit kit : plugin.getKitManager().getSorted(false)) {
                msg().send(player, "kit.list-entry", "%kit%", kit.getName(), "%display%", Text.color(kit.getDisplayName()));
            }
            return;
        }
        if (args.length < 3) {
            msg().sendList(player, "help.admin");
            return;
        }
        String name = args[2];
        if (action.equals("create")) {
            if (!Text.isValidName(name)) {
                msg().send(player, "general.invalid-name");
            } else if (plugin.getKitManager().get(name) != null) {
                msg().send(player, "kit.exists", "%kit%", name);
            } else {
                Kit kit = plugin.getKitManager().create(name, player);
                msg().send(player, "kit.created", "%kit%", name);
                new KitAdminMenu(player, plugin, kit).open();
            }
            return;
        }
        Kit kit = plugin.getKitManager().get(name);
        if (kit == null) {
            msg().send(player, "kit.not-found", "%kit%", name);
            return;
        }
        switch (action) {
            case "save":
                kit.setContents(player);
                plugin.getKitManager().save(kit);
                msg().send(player, "kit.contents-set", "%kit%", kit.getName());
                break;
            case "delete":
                plugin.getQueueManager().clearKit(kit);
                plugin.getKitManager().remove(kit);
                msg().send(player, "kit.deleted", "%kit%", kit.getName());
                break;
            case "edit":
                new KitAdminMenu(player, plugin, kit).open();
                break;
            case "load":
                kit.apply(player, null);
                kit.applyEffects(player);
                msg().send(player, "kit.loaded", "%kit%", kit.getName());
                break;
            case "seticon":
                ItemStack hand = PlatformAccess.get().getItemInMainHand(player);
                if (Materials.isAir(hand)) {
                    msg().send(player, "general.hold-item");
                    return;
                }
                kit.setIcon(hand.getType().name());
                plugin.getKitManager().save(kit);
                msg().send(player, "kit.icon-set", "%kit%", kit.getName(), "%icon%", hand.getType().name());
                break;
            case "rename":
                if (args.length < 4 || !Text.isValidName(args[3])) {
                    msg().send(player, "general.invalid-name");
                    return;
                }
                if (plugin.getKitManager().get(args[3]) != null) {
                    msg().send(player, "kit.exists", "%kit%", args[3]);
                    return;
                }
                plugin.getQueueManager().clearKit(kit);
                plugin.getKitManager().rename(kit, args[3]);
                msg().send(player, "kit.renamed", "%old%", kit.getName(), "%new%", args[3]);
                break;
            default:
                msg().sendList(player, "help.admin");
                break;
        }
    }

    private void stats(final CommandSender sender, final String[] args) {
        if (args.length < 3) {
            msg().send(sender, "general.usage", "%usage%", "/duels stats <get|set|add|remove|reset|setkitelo> <player> [stat|kit] [value]");
            return;
        }
        final String action = args[1].toLowerCase(Locale.ROOT);
        Tasks.then(plugin.getPlayerDataManager().lookup(args[2]), data -> {
            if (data == null) {
                msg().send(sender, "general.player-not-found");
                return;
            }
            handleStats(sender, action, data, args);
        });
    }

    private void handleStats(CommandSender sender, String action, PlayerData data, String[] args) {
        switch (action) {
            case "get":
                msg().sendList(sender, "admin.stats-get", "%player%", data.getName(),
                        "%elo%", String.valueOf(data.getElo()), "%wins%", String.valueOf(data.getWins()),
                        "%losses%", String.valueOf(data.getLosses()), "%draws%", String.valueOf(data.getDraws()),
                        "%kills%", String.valueOf(data.getKills()), "%deaths%", String.valueOf(data.getDeaths()),
                        "%kd%", Text.kd(data.getKills(), data.getDeaths()),
                        "%winstreak%", String.valueOf(data.getWinstreak()), "%best%", String.valueOf(data.getBestWinstreak()),
                        "%matches%", String.valueOf(data.getMatches()));
                return;
            case "reset":
                if (args.length > 3 && !args[3].equalsIgnoreCase("all")) {
                    StatType type = StatType.match(args[3]);
                    if (type == null) {
                        msg().send(sender, "admin.stats-invalid");
                        return;
                    }
                    type.set(data, type == StatType.ELO ? plugin.getPlayerDataManager().getDefaultElo() : 0);
                } else {
                    for (StatType type : StatType.values()) {
                        type.set(data, type == StatType.ELO ? plugin.getPlayerDataManager().getDefaultElo() : 0);
                    }
                    data.clearKitStats();
                }
                plugin.getPlayerDataManager().save(data);
                msg().send(sender, "admin.stats-reset", "%player%", data.getName());
                return;
            case "setkitelo":
                if (args.length < 5) {
                    msg().send(sender, "general.usage", "%usage%", "/duels stats setkitelo <player> <kit> <elo>");
                    return;
                }
                Kit kit = plugin.getKitManager().get(args[3]);
                if (kit == null) {
                    msg().send(sender, "kit.not-found", "%kit%", args[3]);
                    return;
                }
                try {
                    data.getKitStats(kit.getName(), plugin.getPlayerDataManager().getDefaultElo()).setElo(Integer.parseInt(args[4]));
                    data.markDirty();
                    plugin.getPlayerDataManager().save(data);
                    msg().send(sender, "admin.stats-changed", "%player%", data.getName(), "%stat%", kit.getName() + " ELO", "%value%", args[4]);
                } catch (NumberFormatException e) {
                    msg().send(sender, "general.invalid-number");
                }
                return;
            case "set":
            case "add":
            case "remove":
                if (args.length < 5) {
                    msg().send(sender, "general.usage", "%usage%", "/duels stats " + action + " <player> <stat> <value>");
                    return;
                }
                StatType type = StatType.match(args[3]);
                if (type == null) {
                    msg().send(sender, "admin.stats-invalid");
                    return;
                }
                int value;
                try {
                    value = Integer.parseInt(args[4]);
                } catch (NumberFormatException e) {
                    msg().send(sender, "general.invalid-number");
                    return;
                }
                int current = type.get(data);
                int result = action.equals("set") ? value : action.equals("add") ? current + value : current - value;
                type.set(data, result);
                plugin.getPlayerDataManager().save(data);
                msg().send(sender, "admin.stats-changed", "%player%", data.getName(),
                        "%stat%", msg().plain("stats." + type.getKey()), "%value%", String.valueOf(type.get(data)));
                return;
            default:
                msg().send(sender, "general.usage", "%usage%", "/duels stats <get|set|add|remove|reset|setkitelo> <player>");
        }
    }

    private void match(CommandSender sender, String[] args) {
        if (args.length >= 3 && args[1].equalsIgnoreCase("end")) {
            Match match = plugin.getMatchManager().getMatchById(args[2]);
            if (match == null) {
                msg().send(sender, "admin.match-not-found");
                return;
            }
            plugin.getMatchManager().forceEnd(match);
            msg().send(sender, "admin.match-ended", "%id%", match.getId(),
                    "%team_a%", match.getTeamNames(match.getTeamA()), "%team_b%", match.getTeamNames(match.getTeamB()), "%kit%", match.getKit().getName());
            return;
        }
        msg().send(sender, "admin.match-list-header", "%count%", String.valueOf(plugin.getMatchManager().getMatches().size()));
        for (Match match : plugin.getMatchManager().getMatches()) {
            msg().send(sender, "admin.match-list-entry", "%id%", match.getId(),
                    "%team_a%", match.getTeamNames(match.getTeamA()), "%team_b%", match.getTeamNames(match.getTeamB()),
                    "%kit%", match.getKit().getName(), "%arena%", match.getArena().getName(),
                    "%state%", msg().plain("gui.match-state." + match.getState().name().toLowerCase(Locale.ROOT)));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("duels.admin")) return Collections.emptyList();
        if (args.length == 1) return DuelCommand.filter(SUBCOMMANDS, args[0]);
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "arena":
                if (args.length == 2) return DuelCommand.filter(ARENA_SUB, args[1]);
                if (args.length == 3 && !args[1].equalsIgnoreCase("create")) return DuelCommand.filter(plugin.getArenaManager().getNames(), args[2]);
                if (args.length == 4 && args[1].equalsIgnoreCase("setspawn")) return DuelCommand.filter(Arrays.asList("a", "b", "spectator", "lobby"), args[3]);
                break;
            case "kit":
                if (args.length == 2) return DuelCommand.filter(KIT_SUB, args[1]);
                if (args.length == 3 && !args[1].equalsIgnoreCase("create")) return DuelCommand.filter(plugin.getKitManager().getNames(), args[2]);
                break;
            case "stats":
                if (args.length == 2) return DuelCommand.filter(Arrays.asList("get", "set", "add", "remove", "reset", "setkitelo"), args[1]);
                if (args.length == 3) return null;
                if (args.length == 4) {
                    if (args[1].equalsIgnoreCase("setkitelo")) return DuelCommand.filter(plugin.getKitManager().getNames(), args[3]);
                    List<String> stats = new ArrayList<>();
                    for (StatType type : StatType.values()) stats.add(type.getKey());
                    if (args[1].equalsIgnoreCase("reset")) stats.add("all");
                    return DuelCommand.filter(stats, args[3]);
                }
                break;
            case "match":
                if (args.length == 2) return DuelCommand.filter(Arrays.asList("list", "end"), args[1]);
                if (args.length == 3) {
                    List<String> ids = new ArrayList<>();
                    for (Match match : plugin.getMatchManager().getMatches()) ids.add(match.getId());
                    return DuelCommand.filter(ids, args[2]);
                }
                break;
            case "lobby":
                if (args.length == 2) return DuelCommand.filter(Arrays.asList("set", "reset", "tp"), args[1]);
                break;
            case "migrate":
                if (args.length == 2) return DuelCommand.filter(Arrays.asList("yaml", "sqlite", "mysql", "mariadb"), args[1]);
                break;
            default:
                break;
        }
        return Collections.emptyList();
    }
}

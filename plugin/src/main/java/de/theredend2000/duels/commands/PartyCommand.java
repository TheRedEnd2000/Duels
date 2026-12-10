package de.theredend2000.duels.commands;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.managers.MessageManager;
import de.theredend2000.duels.menu.player.DuelSetupMenu;
import de.theredend2000.duels.menu.player.KitSelectMenu;
import de.theredend2000.duels.menu.player.PartyMenu;
import de.theredend2000.duels.party.Party;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class PartyCommand {
    private static final List<String> SUBCOMMANDS = Arrays.asList("create", "invite", "accept", "deny", "join", "leave",
            "kick", "promote", "disband", "open", "chat", "duel", "split", "info", "help");

    private final Main plugin;

    public PartyCommand(Main plugin) {
        this.plugin = plugin;
    }

    private MessageManager msg() {
        return plugin.getMessageManager();
    }

    public boolean onCommand(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            msg().send(sender, "general.only-players");
            return true;
        }
        Player player = (Player) sender;
        if (!player.hasPermission("duels.party")) {
            msg().send(player, "general.no-permission");
            return true;
        }
        if (args.length == 0) {
            new PartyMenu(player, plugin).open();
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        Player target = args.length > 1 ? Bukkit.getPlayerExact(args[1]) : null;
        switch (sub) {
            case "create":
                plugin.getPartyManager().create(player);
                return true;
            case "invite":
                if (target == null) {
                    msg().send(player, "general.player-not-found");
                    return true;
                }
                plugin.getPartyManager().invite(player, target);
                return true;
            case "accept":
                plugin.getPartyManager().accept(player, target);
                return true;
            case "deny":
                plugin.getPartyManager().deny(player, target);
                return true;
            case "join":
                plugin.getPartyManager().join(player, target);
                return true;
            case "leave":
                plugin.getPartyManager().leave(player);
                return true;
            case "kick":
                plugin.getPartyManager().kick(player, target);
                return true;
            case "promote":
                plugin.getPartyManager().promote(player, target);
                return true;
            case "disband":
                Party party = plugin.getPartyManager().getParty(player);
                if (party == null) {
                    msg().send(player, "party.not-in-party");
                } else {
                    plugin.getPartyManager().disband(party, player);
                }
                return true;
            case "open":
            case "close":
                plugin.getPartyManager().toggleOpen(player);
                return true;
            case "chat":
            case "c":
                if (args.length < 2) {
                    msg().send(player, "general.usage", "%usage%", "/duel party chat <message>");
                    return true;
                }
                plugin.getPartyManager().chat(player, String.join(" ", Arrays.copyOfRange(args, 1, args.length)));
                return true;
            case "duel":
                if (target == null) {
                    msg().send(player, "general.player-not-found");
                    return true;
                }
                if (plugin.getRequestManager().canChallenge(player, target, true)) {
                    new DuelSetupMenu(player, plugin, target, true).open();
                }
                return true;
            case "split":
                if (args.length > 1) {
                    Kit kit = plugin.getKitManager().get(args[1]);
                    if (kit == null) {
                        msg().send(player, "kit.not-found", "%kit%", args[1]);
                        return true;
                    }
                    plugin.getPartyManager().split(player, kit);
                } else {
                    new KitSelectMenu(player, plugin, kit -> {
                        player.closeInventory();
                        plugin.getPartyManager().split(player, kit);
                    }, k -> k.canUse(player)).title("gui.party.split-title").open();
                }
                return true;
            case "info":
            case "list":
                Party info = plugin.getPartyManager().getParty(player);
                if (info == null) {
                    msg().send(player, "party.not-in-party");
                    return true;
                }
                StringBuilder members = new StringBuilder();
                for (Player member : info.getOnlineMembers()) {
                    if (members.length() > 0) members.append(", ");
                    members.append(member.getName());
                }
                msg().sendList(player, "party.info", "%leader%", info.getLeaderName(),
                        "%size%", String.valueOf(info.size()), "%members%", members.toString());
                return true;
            default:
                msg().sendList(player, "help.party");
                return true;
        }
    }

    public List<String> onTabComplete(CommandSender sender, String[] args) {
        if (args.length == 1) return DuelCommand.filter(SUBCOMMANDS, args[0]);
        if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if (sub.equals("split")) return DuelCommand.filter(plugin.getKitManager().getNames(), args[1]);
            if (sub.equals("chat") || sub.equals("c")) return Collections.emptyList();
            return null;
        }
        return Collections.emptyList();
    }
}

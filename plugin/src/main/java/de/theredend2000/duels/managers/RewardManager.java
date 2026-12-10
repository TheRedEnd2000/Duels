package de.theredend2000.duels.managers;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.match.Match;
import de.theredend2000.duels.match.MatchTeam;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class RewardManager {
    private final Main plugin;

    public RewardManager(Main plugin) {
        this.plugin = plugin;
    }

    public void reward(Match match) {
        MatchTeam winner = match.getWinner();
        if (winner == null) return;
        MatchTeam loser = match.getOther(winner);
        String path = "rewards." + match.getType().getKey();
        if (!plugin.getConfig().isConfigurationSection(path)) {
            path = "rewards.default";
        }

        for (UUID uuid : winner.getMembers()) {
            List<String> commands = new ArrayList<>(plugin.getConfig().getStringList(path + ".win.commands"));
            commands.addAll(match.getKit().getWinCommands());
            run(match, uuid, loser, commands);
            pay(uuid, plugin.getConfig().getDouble(path + ".win.money", 0));
        }
        for (UUID uuid : loser.getMembers()) {
            List<String> commands = new ArrayList<>(plugin.getConfig().getStringList(path + ".loss.commands"));
            commands.addAll(match.getKit().getLossCommands());
            run(match, uuid, winner, commands);
            pay(uuid, plugin.getConfig().getDouble(path + ".loss.money", 0));
        }
    }

    private void run(Match match, UUID uuid, MatchTeam opponents, List<String> commands) {
        String name = match.getName(uuid);
        for (String command : commands) {
            if (command == null || command.trim().isEmpty()) continue;
            String parsed = command
                    .replace("%player%", name)
                    .replace("%uuid%", uuid.toString())
                    .replace("%opponent%", match.getTeamNames(opponents))
                    .replace("%kit%", match.getKit().getName())
                    .replace("%arena%", match.getArena().getName())
                    .replace("%elo_change%", String.valueOf(match.getEloChange()))
                    .replace("%type%", match.getType().getKey());
            if (parsed.startsWith("/")) parsed = parsed.substring(1);
            try {
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), parsed);
            } catch (Exception e) {
                plugin.getLogger().warning("Reward command failed: " + parsed + " (" + e.getMessage() + ")");
            }
        }
    }

    private void pay(UUID uuid, double amount) {
        if (amount <= 0 || !plugin.getEconomy().isEnabled()) return;
        plugin.getEconomy().deposit(Bukkit.getOfflinePlayer(uuid), amount);
        Player player = Bukkit.getPlayer(uuid);
        if (player != null) {
            plugin.getMessageManager().send(player, "match.end.money-reward", "%amount%", plugin.getEconomy().format(amount));
        }
    }
}

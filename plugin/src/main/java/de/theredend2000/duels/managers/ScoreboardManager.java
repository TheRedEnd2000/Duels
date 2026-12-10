package de.theredend2000.duels.managers;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.data.model.PlayerData;
import de.theredend2000.duels.match.Match;
import de.theredend2000.duels.match.MatchState;
import de.theredend2000.duels.match.MatchTeam;
import de.theredend2000.duels.platform.PlatformAccess;
import de.theredend2000.duels.platform.PlatformAdapter;
import de.theredend2000.duels.queue.Queue;
import de.theredend2000.duels.queue.QueueEntry;
import de.theredend2000.duels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class ScoreboardManager {
    private static final String SIDEBAR = "duels_side";
    private static final String HEALTH = "duels_hp";

    private final Main plugin;
    private final Map<UUID, Scoreboard> boards = new HashMap<>();
    private BukkitTask task;
    private Boolean papi;

    public ScoreboardManager(Main plugin) {
        this.plugin = plugin;
    }

    public void start() {
        long interval = Math.max(5L, plugin.getConfig().getLong("scoreboard.update-ticks", 20L));
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                refresh(player);
            }
        }, interval, interval);
    }

    public void stop() {
        if (task != null) task.cancel();
        for (UUID uuid : new ArrayList<>(boards.keySet())) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) remove(player);
        }
        boards.clear();
    }

    public void remove(Player player) {
        Scoreboard board = boards.remove(player.getUniqueId());
        if (board != null && player.getScoreboard() == board) {
            player.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard());
        }
    }

    public void handleQuit(Player player) {
        boards.remove(player.getUniqueId());
    }

    public void refresh(Player player) {
        if (!player.isOnline()) return;
        if (!plugin.getConfig().getBoolean("scoreboard.enabled", true)) {
            remove(player);
            return;
        }
        PlayerData data = plugin.getPlayerDataManager().get(player);
        if (!data.isShowScoreboard()) {
            remove(player);
            return;
        }
        Match match = plugin.getMatchManager().getMatch(player);
        Match spectating = plugin.getSpectateManager().getMatch(player);
        Queue queue = plugin.getQueueManager().getQueue(player);

        String template;
        if (match != null) {
            template = match.getState() == MatchState.STARTING ? "scoreboard.match-starting"
                    : match.getState() == MatchState.ENDING || match.getState() == MatchState.FINISHED ? "scoreboard.match-ending"
                    : match.isSolo() ? "scoreboard.match" : "scoreboard.match-team";
        } else if (spectating != null) {
            template = "scoreboard.spectating";
        } else if (queue != null) {
            template = "scoreboard.queue";
        } else if (plugin.getConfig().getBoolean("scoreboard.lobby", false) && !plugin.isDisabledWorld(player.getWorld())) {
            template = "scoreboard.lobby";
        } else {
            remove(player);
            return;
        }

        String[] placeholders = placeholders(player, data, match != null ? match : spectating, queue);
        String title = plugin.getMessageManager().plain(template + ".title", placeholders);
        List<String> lines = new ArrayList<>();
        for (String line : plugin.getMessageManager().getList(template + ".lines", placeholders)) {
            lines.add(applyPapi(player, line));
        }

        Scoreboard board = boards.get(player.getUniqueId());
        if (board == null) {
            board = Bukkit.getScoreboardManager().getNewScoreboard();
            boards.put(player.getUniqueId(), board);
        }
        render(board, title, lines);
        updateNameTags(board, player, match);
        if (player.getScoreboard() != board) {
            player.setScoreboard(board);
        }
    }

    private String applyPapi(Player player, String line) {
        if (papi == null) {
            papi = Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null;
        }
        if (!papi || line.indexOf('%') < 0) return line;
        try {
            return me.clip.placeholderapi.PlaceholderAPI.setPlaceholders(player, line);
        } catch (Throwable t) {
            papi = false;
            return line;
        }
    }

    private void render(Scoreboard board, String title, List<String> lines) {
        PlatformAdapter adapter = PlatformAccess.get();
        Objective objective = board.getObjective(SIDEBAR);
        if (objective == null) {
            objective = board.registerNewObjective(SIDEBAR, "dummy");
            objective.setDisplaySlot(DisplaySlot.SIDEBAR);
        }
        int titleLimit = adapter.getObjectiveTitleLimit();
        objective.setDisplayName(title.length() > titleLimit ? title.substring(0, titleLimit) : title);

        int limit = adapter.getScoreboardTextLimit();
        int count = Math.min(15, lines.size());
        for (int i = 0; i < 15; i++) {
            String entry = ChatColor.values()[i].toString() + ChatColor.RESET;
            Team team = board.getTeam("duels_l" + i);
            if (i >= count) {
                if (team != null) team.unregister();
                board.resetScores(entry);
                continue;
            }
            if (team == null) {
                team = board.registerNewTeam("duels_l" + i);
                team.addEntry(entry);
            }
            String text = lines.get(i);
            String prefix;
            String suffix = "";
            if (text.length() <= limit) {
                prefix = text;
            } else {
                int cut = limit;
                if (text.charAt(cut - 1) == ChatColor.COLOR_CHAR) cut--;
                prefix = text.substring(0, cut);
                suffix = ChatColor.getLastColors(prefix) + text.substring(cut);
                if (suffix.length() > limit) suffix = suffix.substring(0, limit);
            }
            if (!prefix.equals(team.getPrefix())) team.setPrefix(prefix);
            if (!suffix.equals(team.getSuffix())) team.setSuffix(suffix);
            objective.getScore(entry).setScore(count - i);
        }
    }

    private void updateNameTags(Scoreboard board, Player viewer, Match match) {
        Team a = board.getTeam("duels_ta");
        Team b = board.getTeam("duels_tb");
        Objective health = board.getObjective(HEALTH);
        if (match == null) {
            if (a != null) a.unregister();
            if (b != null) b.unregister();
            if (health != null) health.unregister();
            return;
        }
        if (plugin.getConfig().getBoolean("scoreboard.team-colors", true)) {
            MatchTeam own = match.getTeam(viewer.getUniqueId());
            if (a == null) a = board.registerNewTeam("duels_ta");
            if (b == null) b = board.registerNewTeam("duels_tb");
            a.setPrefix(Text.color(plugin.getConfig().getString("scoreboard.own-team-color", "&a")));
            b.setPrefix(Text.color(plugin.getConfig().getString("scoreboard.enemy-team-color", "&c")));
            for (Player participant : match.getPlayers()) {
                boolean friendly = own != null && own.contains(participant.getUniqueId());
                Team target = friendly ? a : b;
                if (!target.hasEntry(participant.getName())) target.addEntry(participant.getName());
            }
        }
        if (plugin.getConfig().getBoolean("scoreboard.health-below-name", true) && health == null) {
            health = board.registerNewObjective(HEALTH, "health");
            health.setDisplaySlot(DisplaySlot.BELOW_NAME);
            health.setDisplayName(ChatColor.RED + "❤");
        }
    }

    private String[] placeholders(Player player, PlayerData data, Match match, Queue queue) {
        PlatformAdapter adapter = PlatformAccess.get();
        Map<String, String> values = new HashMap<>();
        values.put("%player%", player.getName());
        values.put("%ping%", String.valueOf(adapter.getPing(player)));
        values.put("%online%", String.valueOf(Bukkit.getOnlinePlayers().size()));
        values.put("%in_match%", String.valueOf(plugin.getMatchManager().countPlayersInMatches(null, null)));
        values.put("%in_queue%", String.valueOf(plugin.getQueueManager().countAllQueued()));
        values.put("%wins%", String.valueOf(data.getWins()));
        values.put("%losses%", String.valueOf(data.getLosses()));
        values.put("%kills%", String.valueOf(data.getKills()));
        values.put("%deaths%", String.valueOf(data.getDeaths()));
        values.put("%winstreak%", String.valueOf(data.getWinstreak()));
        values.put("%elo%", String.valueOf(data.getElo()));
        values.put("%health%", Text.hearts(player.getHealth()));

        if (match != null) {
            values.put("%kit%", Text.color(match.getKit().getDisplayName()));
            values.put("%arena%", Text.color(match.getArena().getDisplayName()));
            values.put("%duration%", Text.formatDuration(match.getDurationSeconds()));
            values.put("%countdown%", String.valueOf(match.getCountdown()));
            values.put("%type%", plugin.getMessageManager().plain("types." + match.getType().getKey()));
            values.put("%spectators%", String.valueOf(match.getSpectators().size()));
            values.put("%players_a%", match.getTeamNames(match.getTeamA()));
            values.put("%players_b%", match.getTeamNames(match.getTeamB()));
            values.put("%alive_a%", String.valueOf(match.getTeamA().getAliveCount()));
            values.put("%alive_b%", String.valueOf(match.getTeamB().getAliveCount()));
            MatchTeam own = match.getTeam(player.getUniqueId());
            if (own != null) {
                MatchTeam enemy = match.getOther(own);
                values.put("%team_alive%", own.getAliveCount() + "/" + own.size());
                values.put("%enemy_alive%", enemy.getAliveCount() + "/" + enemy.size());
                values.put("%hits%", String.valueOf(match.isSolo() ? match.getStats(player.getUniqueId()).getHits()
                        : de.theredend2000.duels.listeners.MatchListener.teamHits(match, own)));
                values.put("%combo%", String.valueOf(match.getStats(player.getUniqueId()).getCombo()));
                values.put("%kit_elo%", String.valueOf(data.getKitStats(match.getKit().getName(), plugin.getPlayerDataManager().getDefaultElo()).getElo()));
                UUID opponentId = match.getOpponent(player.getUniqueId());
                Player opponent = opponentId == null ? null : Bukkit.getPlayer(opponentId);
                values.put("%opponent%", opponentId == null ? match.getTeamNames(enemy) : match.getName(opponentId));
                values.put("%opponent_ping%", opponent == null ? "-" : String.valueOf(adapter.getPing(opponent)));
                values.put("%opponent_health%", opponent == null ? "0" : Text.hearts(opponent.getHealth()));
                values.put("%opponent_hits%", !match.isSolo() ? String.valueOf(de.theredend2000.duels.listeners.MatchListener.teamHits(match, enemy))
                        : opponentId == null ? "0" : String.valueOf(match.getStats(opponentId).getHits()));
                PlayerData opponentData = opponentId == null ? null : plugin.getPlayerDataManager().getCached(opponentId);
                values.put("%opponent_elo%", opponentData == null ? "-"
                        : String.valueOf(opponentData.getKitStats(match.getKit().getName(), plugin.getPlayerDataManager().getDefaultElo()).getElo()));
                values.put("%boxing_target%", String.valueOf(match.getKit().value(de.theredend2000.duels.kit.KitRule.BOXING_HITS)));
            }
        }
        if (queue != null) {
            QueueEntry entry = queue.find(player.getUniqueId());
            values.put("%queue_kit%", Text.color(queue.getKit().getDisplayName()));
            values.put("%queue_type%", plugin.getMessageManager().plain("types." + queue.getType().getKey()));
            values.put("%queue_time%", entry == null ? "0:00" : Text.formatDuration(entry.getWaitingSeconds()));
            values.put("%queue_players%", String.valueOf(queue.countPlayers()));
            values.put("%range%", entry == null ? "-" : String.valueOf(plugin.getQueueManager().getRange(entry)));
            values.put("%queue_elo%", entry == null ? "-" : String.valueOf(entry.getElo()));
        }
        String[] result = new String[values.size() * 2];
        int i = 0;
        for (Map.Entry<String, String> entry : values.entrySet()) {
            result[i++] = entry.getKey();
            result[i++] = entry.getValue();
        }
        return result;
    }
}

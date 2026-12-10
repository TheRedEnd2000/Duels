package de.theredend2000.duels.hooks;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.data.model.KitStats;
import de.theredend2000.duels.data.model.LeaderboardEntry;
import de.theredend2000.duels.data.model.PlayerData;
import de.theredend2000.duels.data.model.StatType;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.match.Match;
import de.theredend2000.duels.match.MatchState;
import de.theredend2000.duels.match.MatchType;
import de.theredend2000.duels.party.Party;
import de.theredend2000.duels.platform.PlatformAccess;
import de.theredend2000.duels.queue.Queue;
import de.theredend2000.duels.queue.QueueEntry;
import de.theredend2000.duels.util.Text;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

public class DuelsExpansion extends PlaceholderExpansion {
    private final Main plugin;

    public DuelsExpansion(Main plugin) {
        this.plugin = plugin;
    }

    @Override
    public String getIdentifier() {
        return "duels";
    }

    @Override
    public String getAuthor() {
        return "theredend2000";
    }

    @Override
    public String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    private String none() {
        return plugin.getMessageManager().plain("placeholders.none");
    }

    @Override
    public String onRequest(OfflinePlayer offline, String params) {
        String p = params.toLowerCase(Locale.ROOT);

        if (p.equals("online_in_matches")) return String.valueOf(plugin.getMatchManager().countPlayersInMatches(null, null));
        if (p.equals("online_in_queue")) return String.valueOf(plugin.getQueueManager().countAllQueued());
        if (p.equals("running_matches")) return String.valueOf(plugin.getMatchManager().getMatches().size());
        if (p.startsWith("top_")) return top(p.substring(4));
        if (p.startsWith("queue_count_")) {
            String rest = params.substring("queue_count_".length());
            int idx = rest.lastIndexOf('_');
            if (idx <= 0) return "0";
            Kit kit = plugin.getKitManager().get(rest.substring(0, idx));
            MatchType type = typeOf(rest.substring(idx + 1));
            return kit == null || type == null ? "0" : String.valueOf(plugin.getQueueManager().countQueued(kit, type));
        }
        if (p.startsWith("playing_count_")) {
            Kit kit = plugin.getKitManager().get(params.substring("playing_count_".length()));
            return kit == null ? "0" : String.valueOf(plugin.getMatchManager().countPlayersInMatches(kit, null));
        }

        if (offline == null) return "";
        Player player = offline.getPlayer();
        PlayerData data = player != null ? plugin.getPlayerDataManager().get(player) : plugin.getPlayerDataManager().getCached(offline.getUniqueId());

        if (data != null) {
            StatType stat = StatType.match(p);
            if (stat != null) return String.valueOf(stat.get(data));
            if (p.equals("kd")) return Text.kd(data.getKills(), data.getDeaths());
            if (p.equals("winrate")) return Text.winRate(data.getWins(), data.getLosses());
            if (p.startsWith("kit_elo_") || p.startsWith("kit_wins_") || p.startsWith("kit_losses_")) {
                String kitName = params.substring(params.indexOf('_', 4) + 1);
                KitStats stats = data.peekKitStats(kitName);
                if (p.startsWith("kit_elo_")) return String.valueOf(stats == null ? plugin.getPlayerDataManager().getDefaultElo() : stats.getElo());
                if (p.startsWith("kit_wins_")) return String.valueOf(stats == null ? 0 : stats.getWins());
                return String.valueOf(stats == null ? 0 : stats.getLosses());
            }
        }
        if (player == null) return "";

        Match match = plugin.getMatchManager().getMatch(player);
        if (p.equals("in_match")) return String.valueOf(match != null);
        if (p.equals("in_queue")) return String.valueOf(plugin.getQueueManager().isQueued(player));
        if (p.equals("spectating")) return String.valueOf(plugin.getSpectateManager().isSpectating(player));
        if (p.startsWith("queue_")) return queue(player, p);
        if (p.startsWith("party_")) return party(player, p);
        if (p.startsWith("match_") || p.startsWith("game_")) return match(player, match, p);
        return null;
    }

    private static MatchType typeOf(String raw) {
        switch (raw.toLowerCase(Locale.ROOT)) {
            case "ranked":
                return MatchType.RANKED;
            case "unranked":
                return MatchType.UNRANKED;
            case "party":
            case "2v2":
                return MatchType.PARTY_QUEUE;
            default:
                return null;
        }
    }

    private String top(String rest) {
        String[] parts = rest.split("_");
        if (parts.length < 3) return "";
        String field = parts[parts.length - 1];
        int rank;
        try {
            rank = Integer.parseInt(parts[parts.length - 2]);
        } catch (NumberFormatException e) {
            return "";
        }
        List<LeaderboardEntry> list;
        if (parts[0].equals("kit") && parts.length >= 4) {
            String kit = String.join("_", java.util.Arrays.copyOfRange(parts, 1, parts.length - 2));
            list = plugin.getLeaderboardManager().getKit(kit);
        } else {
            StatType type = StatType.match(String.join("_", java.util.Arrays.copyOfRange(parts, 0, parts.length - 2)));
            if (type == null) return "";
            list = plugin.getLeaderboardManager().get(type);
        }
        if (rank < 1 || rank > list.size()) return field.equals("value") ? "0" : none();
        LeaderboardEntry entry = list.get(rank - 1);
        return field.equals("value") ? String.valueOf(entry.getValue()) : (entry.getName() == null ? none() : entry.getName());
    }

    private String queue(Player player, String p) {
        Queue queue = plugin.getQueueManager().getQueue(player);
        if (queue == null) return none();
        QueueEntry entry = queue.find(player.getUniqueId());
        switch (p) {
            case "queue_kit":
                return Text.color(queue.getKit().getDisplayName());
            case "queue_type":
                return plugin.getMessageManager().plain("types." + queue.getType().getKey());
            case "queue_time":
                return entry == null ? "0:00" : Text.formatDuration(entry.getWaitingSeconds());
            case "queue_players":
                return String.valueOf(queue.countPlayers());
            default:
                return null;
        }
    }

    private String party(Player player, String p) {
        Party party = plugin.getPartyManager().getParty(player);
        if (p.equals("party_in")) return String.valueOf(party != null);
        if (party == null) return none();
        if (p.equals("party_size")) return String.valueOf(party.size());
        if (p.equals("party_leader")) return party.getLeaderName();
        if (p.equals("party_is_leader")) return String.valueOf(party.isLeader(player.getUniqueId()));
        if (p.equals("party_online")) return String.valueOf(party.getOnlineMembers().size());
        if (p.equals("party_members")) {
            StringBuilder names = new StringBuilder();
            for (Player member : party.getOnlineMembers()) {
                if (names.length() > 0) names.append(", ");
                names.append(member.getName());
            }
            return names.toString();
        }
        return null;
    }

    private String match(Player player, Match match, String p) {
        if (match == null) {
            return plugin.getMessageManager().plain("placeholders.not-in-match");
        }
        UUID opponentId = match.getOpponent(player.getUniqueId());
        Player opponent = opponentId == null ? null : Bukkit.getPlayer(opponentId);
        PlayerData own = plugin.getPlayerDataManager().get(player);
        PlayerData opp = opponentId == null ? null : plugin.getPlayerDataManager().getCached(opponentId);
        switch (p) {
            case "match_kit":
            case "game_kit":
                return Text.color(match.getKit().getDisplayName());
            case "match_arena":
            case "game_arena":
                return Text.color(match.getArena().getDisplayName());
            case "match_type":
                return plugin.getMessageManager().plain("types." + match.getType().getKey());
            case "match_state":
                return plugin.getMessageManager().plain("gui.match-state." + match.getState().name().toLowerCase(Locale.ROOT));
            case "match_duration":
                return Text.formatDuration(match.getDurationSeconds());
            case "match_id":
                return match.getId();
            case "match_opponent":
            case "game_opponent_name":
                return opponentId == null ? match.getTeamNames(match.getOpponentTeam(player.getUniqueId())) : match.getName(opponentId);
            case "match_opponent_health":
            case "game_opponent_health":
                return opponent == null ? "0" : Text.hearts(opponent.getHealth());
            case "match_opponent_ping":
                return opponent == null ? "0" : String.valueOf(PlatformAccess.get().getPing(opponent));
            case "match_opponent_elo":
            case "game_opponent_rating":
                return opp == null ? none() : String.valueOf(opp.getElo());
            case "match_hits":
                return String.valueOf(match.getStats(player.getUniqueId()).getHits());
            case "match_combo":
                return String.valueOf(match.getStats(player.getUniqueId()).getCombo());
            case "game_player_rating":
                return String.valueOf(own.getElo());
            case "game_player_name":
                return player.getDisplayName();
            case "game_player_health":
            case "match_health":
                return Text.hearts(player.getHealth());
            case "game_starting_seconds":
            case "match_countdown":
                return match.getState() == MatchState.STARTING || match.getState() == MatchState.ENDING
                        ? String.valueOf(match.getCountdown()) : "0";
            case "game_ending_seconds":
                return match.getState() == MatchState.ENDING ? String.valueOf(match.getCountdown()) : "0";
            default:
                return null;
        }
    }
}

package de.theredend2000.duels.data.model;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class MatchRecord {
    private final String id;
    private final long timestamp;
    private final String kit;
    private final String arena;
    private final String type;
    private final boolean ranked;
    private final List<UUID> winners;
    private final List<UUID> losers;
    private final String winnerNames;
    private final String loserNames;
    private final int eloChange;
    private final long durationSeconds;

    public MatchRecord(String id, long timestamp, String kit, String arena, String type, boolean ranked,
                       List<UUID> winners, List<UUID> losers, String winnerNames, String loserNames,
                       int eloChange, long durationSeconds) {
        this.id = id;
        this.timestamp = timestamp;
        this.kit = kit;
        this.arena = arena;
        this.type = type;
        this.ranked = ranked;
        this.winners = winners == null ? new ArrayList<UUID>() : winners;
        this.losers = losers == null ? new ArrayList<UUID>() : losers;
        this.winnerNames = winnerNames == null ? "" : winnerNames;
        this.loserNames = loserNames == null ? "" : loserNames;
        this.eloChange = eloChange;
        this.durationSeconds = durationSeconds;
    }

    public String getId() {
        return id;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public String getKit() {
        return kit;
    }

    public String getArena() {
        return arena;
    }

    public String getType() {
        return type;
    }

    public boolean isRanked() {
        return ranked;
    }

    public List<UUID> getWinners() {
        return winners;
    }

    public List<UUID> getLosers() {
        return losers;
    }

    public String getWinnerNames() {
        return winnerNames;
    }

    public String getLoserNames() {
        return loserNames;
    }

    public int getEloChange() {
        return eloChange;
    }

    public long getDurationSeconds() {
        return durationSeconds;
    }

    public boolean isDraw() {
        return winners.isEmpty();
    }

    public static String joinUuids(List<UUID> uuids) {
        StringBuilder sb = new StringBuilder();
        for (UUID uuid : uuids) {
            if (sb.length() > 0) sb.append(',');
            sb.append(uuid);
        }
        return sb.toString();
    }

    public static List<UUID> splitUuids(String raw) {
        List<UUID> result = new ArrayList<>();
        if (raw == null || raw.isEmpty()) return result;
        for (String part : raw.split(",")) {
            try {
                result.add(UUID.fromString(part.trim()));
            } catch (IllegalArgumentException ignored) {
            }
        }
        return result;
    }
}

package de.theredend2000.duels.queue;

import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.match.MatchType;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class Queue {
    private final Kit kit;
    private final MatchType type;
    private final int teamSize;
    private final List<QueueEntry> entries = new ArrayList<>();

    public Queue(Kit kit, MatchType type, int teamSize) {
        this.kit = kit;
        this.type = type;
        this.teamSize = teamSize;
    }

    public Kit getKit() {
        return kit;
    }

    public MatchType getType() {
        return type;
    }

    public int getTeamSize() {
        return teamSize;
    }

    public List<QueueEntry> getEntries() {
        return entries;
    }

    public QueueEntry find(UUID uuid) {
        for (QueueEntry entry : entries) {
            if (entry.contains(uuid)) return entry;
        }
        return null;
    }

    public int countPlayers() {
        int count = 0;
        for (QueueEntry entry : entries) {
            count += entry.getMembers().size();
        }
        return count;
    }

    public static String key(Kit kit, MatchType type) {
        return kit.getName().toLowerCase(java.util.Locale.ROOT) + ":" + type.name();
    }

    public List<QueueEntry> snapshot() {
        return new ArrayList<>(entries);
    }
}

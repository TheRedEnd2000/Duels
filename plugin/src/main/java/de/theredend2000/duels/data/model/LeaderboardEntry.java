package de.theredend2000.duels.data.model;

import java.util.UUID;

public class LeaderboardEntry {
    private final UUID uuid;
    private final String name;
    private final int value;

    public LeaderboardEntry(UUID uuid, String name, int value) {
        this.uuid = uuid;
        this.name = name;
        this.value = value;
    }

    public UUID getUuid() {
        return uuid;
    }

    public String getName() {
        return name;
    }

    public int getValue() {
        return value;
    }
}

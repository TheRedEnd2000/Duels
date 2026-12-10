package de.theredend2000.duels.request;

import de.theredend2000.duels.arena.Arena;
import de.theredend2000.duels.kit.Kit;

import java.util.UUID;

public class DuelRequest {
    private final UUID sender;
    private final UUID target;
    private final Kit kit;
    private final Arena arena;
    private final double bet;
    private final boolean party;
    private final long createdAt = System.currentTimeMillis();

    public DuelRequest(UUID sender, UUID target, Kit kit, Arena arena, double bet, boolean party) {
        this.sender = sender;
        this.target = target;
        this.kit = kit;
        this.arena = arena;
        this.bet = bet;
        this.party = party;
    }

    public UUID getSender() {
        return sender;
    }

    public UUID getTarget() {
        return target;
    }

    public Kit getKit() {
        return kit;
    }

    public Arena getArena() {
        return arena;
    }

    public double getBet() {
        return bet;
    }

    public boolean isParty() {
        return party;
    }

    public long getCreatedAt() {
        return createdAt;
    }
}

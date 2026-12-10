package de.theredend2000.duels.api;

import de.theredend2000.duels.party.Party;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.UUID;

public class PartyLeaderChangeEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Party party;
    private final UUID oldLeader;
    private final UUID newLeader;

    public PartyLeaderChangeEvent(Party party, UUID oldLeader, UUID newLeader) {
        this.party = party;
        this.oldLeader = oldLeader;
        this.newLeader = newLeader;
    }

    public Party getParty() {
        return party;
    }

    public UUID getOldLeader() {
        return oldLeader;
    }

    public UUID getNewLeader() {
        return newLeader;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}

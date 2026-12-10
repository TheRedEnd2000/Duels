package de.theredend2000.duels.api;

import de.theredend2000.duels.party.Party;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.UUID;

public class PartyCreateEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Party party;
    private final UUID leader;

    public PartyCreateEvent(Party party, UUID leader) {
        this.party = party;
        this.leader = leader;
    }

    public Party getParty() {
        return party;
    }

    public UUID getLeader() {
        return leader;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}

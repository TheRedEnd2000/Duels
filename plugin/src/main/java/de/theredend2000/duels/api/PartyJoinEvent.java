package de.theredend2000.duels.api;

import de.theredend2000.duels.party.Party;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.UUID;

public class PartyJoinEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Party party;
    private final UUID player;

    public PartyJoinEvent(Party party, UUID player) {
        this.party = party;
        this.player = player;
    }

    public Party getParty() {
        return party;
    }

    public UUID getPlayer() {
        return player;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}

package de.theredend2000.duels.api;

import de.theredend2000.duels.party.Party;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.UUID;

public class PartyLeaveEvent extends Event {

    public enum Reason {
        LEFT, KICKED, QUIT
    }

    private static final HandlerList HANDLERS = new HandlerList();
    private final Party party;
    private final UUID player;
    private final Reason reason;

    public PartyLeaveEvent(Party party, UUID player, Reason reason) {
        this.party = party;
        this.player = player;
        this.reason = reason;
    }

    public Party getParty() {
        return party;
    }

    public UUID getPlayer() {
        return player;
    }

    public Reason getReason() {
        return reason;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}

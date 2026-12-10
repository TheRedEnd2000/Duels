package de.theredend2000.duels.api;

import de.theredend2000.duels.match.Match;
import de.theredend2000.duels.match.MatchTeam;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

public class MatchEndEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final Match match;
    private final MatchTeam winner;
    private final String reason;

    public MatchEndEvent(Match match, MatchTeam winner, String reason) {
        this.match = match;
        this.winner = winner;
        this.reason = reason;
    }

    public Match getMatch() {
        return match;
    }

    public MatchTeam getWinner() {
        return winner;
    }

    public String getReason() {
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

package de.theredend2000.duels.api;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.match.Match;
import de.theredend2000.duels.party.Party;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public final class DuelsAPI {

    private static Main plugin;

    private DuelsAPI() {
    }

    public static void init(Main main) {
        plugin = main;
    }

    private static Main plugin() {
        if (plugin == null) throw new IllegalStateException("Duels is not enabled");
        return plugin;
    }

    public static boolean isInParty(Player player) {
        return plugin().getPartyManager().getParty(player) != null;
    }

    public static Party getParty(Player player) {
        return plugin().getPartyManager().getParty(player);
    }

    public static UUID getPartyLeader(Player player) {
        Party party = getParty(player);
        return party == null ? null : party.getLeader();
    }

    public static boolean isPartyLeader(Player player) {
        Party party = getParty(player);
        return party != null && party.isLeader(player.getUniqueId());
    }

    public static List<UUID> getPartyMembers(Player player) {
        Party party = getParty(player);
        return party == null ? Collections.<UUID>emptyList() : Collections.unmodifiableList(new ArrayList<>(party.getMembers()));
    }

    public static List<Player> getOnlinePartyMembers(Player player) {
        Party party = getParty(player);
        return party == null ? Collections.<Player>emptyList() : party.getOnlineMembers();
    }

    public static boolean isInMatch(Player player) {
        return plugin().getMatchManager().isInMatch(player);
    }

    public static Match getMatch(Player player) {
        return plugin().getMatchManager().getMatch(player);
    }

    public static boolean isInQueue(Player player) {
        return plugin().getQueueManager().isQueued(player);
    }

    public static boolean isSpectating(Player player) {
        return plugin().getSpectateManager().isSpectating(player);
    }

    public static boolean isBusy(Player player) {
        return plugin().getMatchManager().isBusy(player);
    }
}

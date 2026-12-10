package de.theredend2000.duels.party;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class Party {
    private UUID leader;
    private final Set<UUID> members = new LinkedHashSet<>();
    private final Map<UUID, Long> invites = new HashMap<>();
    private boolean open;

    public Party(UUID leader) {
        this.leader = leader;
        members.add(leader);
    }

    public UUID getLeader() {
        return leader;
    }

    public void setLeader(UUID leader) {
        this.leader = leader;
    }

    public boolean isLeader(UUID uuid) {
        return leader.equals(uuid);
    }

    public Set<UUID> getMembers() {
        return members;
    }

    public int size() {
        return members.size();
    }

    public Map<UUID, Long> getInvites() {
        return invites;
    }

    public boolean isOpen() {
        return open;
    }

    public void setOpen(boolean open) {
        this.open = open;
    }

    public List<Player> getOnlineMembers() {
        List<Player> list = new ArrayList<>();
        for (UUID uuid : members) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) list.add(player);
        }
        return list;
    }

    public Player getLeaderPlayer() {
        return Bukkit.getPlayer(leader);
    }

    public String getLeaderName() {
        Player player = getLeaderPlayer();
        return player == null ? "?" : player.getName();
    }
}

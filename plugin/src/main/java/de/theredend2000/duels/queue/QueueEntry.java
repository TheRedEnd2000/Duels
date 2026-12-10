package de.theredend2000.duels.queue;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class QueueEntry {
    private final UUID leader;
    private final List<UUID> members;
    private final int elo;
    private final long joinedAt = System.currentTimeMillis();
    private boolean noArenaNotified;

    public QueueEntry(UUID leader, List<UUID> members, int elo) {
        this.leader = leader;
        this.members = new ArrayList<>(members);
        this.elo = elo;
    }

    public UUID getLeader() {
        return leader;
    }

    public List<UUID> getMembers() {
        return members;
    }

    public int getElo() {
        return elo;
    }

    public long getJoinedAt() {
        return joinedAt;
    }

    public long getWaitingSeconds() {
        return (System.currentTimeMillis() - joinedAt) / 1000L;
    }

    public boolean contains(UUID uuid) {
        return members.contains(uuid);
    }

    public List<Player> getOnlinePlayers() {
        List<Player> list = new ArrayList<>();
        for (UUID uuid : members) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) list.add(player);
        }
        return list;
    }

    public boolean isComplete() {
        return getOnlinePlayers().size() == members.size();
    }

    public boolean isNoArenaNotified() {
        return noArenaNotified;
    }

    public void setNoArenaNotified(boolean noArenaNotified) {
        this.noArenaNotified = noArenaNotified;
    }
}

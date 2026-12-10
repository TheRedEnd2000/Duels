package de.theredend2000.duels.match;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class MatchTeam {
    private final String id;
    private final String color;
    private final Set<UUID> members = new LinkedHashSet<>();
    private final Set<UUID> alive = new LinkedHashSet<>();

    public MatchTeam(String id, String color, List<Player> players) {
        this.id = id;
        this.color = color;
        for (Player player : players) {
            members.add(player.getUniqueId());
            alive.add(player.getUniqueId());
        }
    }

    public String getId() {
        return id;
    }

    public String getColor() {
        return color;
    }

    public Set<UUID> getMembers() {
        return members;
    }

    public boolean contains(UUID uuid) {
        return members.contains(uuid);
    }

    public boolean isAlive(UUID uuid) {
        return alive.contains(uuid);
    }

    public void eliminate(UUID uuid) {
        alive.remove(uuid);
    }

    public boolean isEliminated() {
        return alive.isEmpty();
    }

    public int getAliveCount() {
        return alive.size();
    }

    public Set<UUID> getAlive() {
        return alive;
    }

    public List<Player> getOnlineMembers() {
        List<Player> list = new ArrayList<>();
        for (UUID uuid : members) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) list.add(player);
        }
        return list;
    }

    public int size() {
        return members.size();
    }
}

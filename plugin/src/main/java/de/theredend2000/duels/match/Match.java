package de.theredend2000.duels.match;

import de.theredend2000.duels.arena.Arena;
import de.theredend2000.duels.kit.Kit;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public class Match {
    private static final String ID_CHARS = "abcdefghijkmnpqrstuvwxyz23456789";

    private final String id;
    private final MatchType type;
    private final Kit kit;
    private final Arena arena;
    private final MatchTeam teamA;
    private final MatchTeam teamB;
    private final double bet;
    private final Map<UUID, String> names = new HashMap<>();
    private final Map<UUID, MatchStats> stats = new HashMap<>();
    private final Map<UUID, UUID> lastDamager = new HashMap<>();
    private final Map<UUID, Long> lastDamageTime = new HashMap<>();
    private final Map<UUID, Long> pearlCooldowns = new HashMap<>();
    private final Set<UUID> spectators = new LinkedHashSet<>();
    private final Set<UUID> rematchVotes = new LinkedHashSet<>();
    private final Map<UUID, PostMatchInventory> inventories = new HashMap<>();

    private MatchState state = MatchState.STARTING;
    private int countdown;
    private long startedAt;
    private long endedAt;
    private BukkitTask task;
    private MatchTeam winner;
    private int eloChange;
    private boolean betsPaid;

    public Match(MatchType type, Kit kit, Arena arena, List<Player> teamA, List<Player> teamB, double bet) {
        this.id = generateId();
        this.type = type;
        this.kit = kit;
        this.arena = arena;
        this.teamA = new MatchTeam("A", "&9", teamA);
        this.teamB = new MatchTeam("B", "&c", teamB);
        this.bet = bet;
        List<Player> all = new ArrayList<>(teamA);
        all.addAll(teamB);
        for (Player player : all) {
            names.put(player.getUniqueId(), player.getName());
            stats.put(player.getUniqueId(), new MatchStats());
        }
    }

    private static String generateId() {
        StringBuilder sb = new StringBuilder();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < 8; i++) {
            sb.append(ID_CHARS.charAt(random.nextInt(ID_CHARS.length())));
        }
        return sb.toString();
    }

    public MatchTeam getTeam(UUID uuid) {
        if (teamA.contains(uuid)) return teamA;
        if (teamB.contains(uuid)) return teamB;
        return null;
    }

    public MatchTeam getOpponentTeam(UUID uuid) {
        MatchTeam team = getTeam(uuid);
        if (team == null) return null;
        return team == teamA ? teamB : teamA;
    }

    public MatchTeam getOther(MatchTeam team) {
        return team == teamA ? teamB : teamA;
    }

    public boolean isParticipant(UUID uuid) {
        return teamA.contains(uuid) || teamB.contains(uuid);
    }

    public boolean isAlive(UUID uuid) {
        MatchTeam team = getTeam(uuid);
        return team != null && team.isAlive(uuid);
    }

    public boolean isSolo() {
        return teamA.size() == 1 && teamB.size() == 1;
    }

    public List<Player> getPlayers() {
        List<Player> list = new ArrayList<>(teamA.getOnlineMembers());
        list.addAll(teamB.getOnlineMembers());
        return list;
    }

    public List<Player> getAlivePlayers() {
        List<Player> list = new ArrayList<>();
        for (Player player : getPlayers()) {
            if (isAlive(player.getUniqueId())) list.add(player);
        }
        return list;
    }

    public List<Player> getAudience() {
        List<Player> list = getPlayers();
        for (UUID uuid : spectators) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) list.add(player);
        }
        return list;
    }

    public UUID getOpponent(UUID uuid) {
        MatchTeam other = getOpponentTeam(uuid);
        if (other == null || other.size() != 1) return null;
        return other.getMembers().iterator().next();
    }

    public String getName(UUID uuid) {
        String name = names.get(uuid);
        return name == null ? "?" : name;
    }

    public String getTeamNames(MatchTeam team) {
        StringBuilder sb = new StringBuilder();
        for (UUID uuid : team.getMembers()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(getName(uuid));
        }
        return sb.toString();
    }

    public MatchStats getStats(UUID uuid) {
        MatchStats s = stats.get(uuid);
        if (s == null) {
            s = new MatchStats();
            stats.put(uuid, s);
        }
        return s;
    }

    public void setLastDamager(UUID victim, UUID damager) {
        lastDamager.put(victim, damager);
        lastDamageTime.put(victim, System.currentTimeMillis());
    }

    public UUID getLastDamager(UUID victim) {
        Long time = lastDamageTime.get(victim);
        if (time == null || System.currentTimeMillis() - time > 15000L) return null;
        return lastDamager.get(victim);
    }

    public Map<UUID, Long> getPearlCooldowns() {
        return pearlCooldowns;
    }

    public String getId() {
        return id;
    }

    public MatchType getType() {
        return type;
    }

    public Kit getKit() {
        return kit;
    }

    public Arena getArena() {
        return arena;
    }

    public MatchTeam getTeamA() {
        return teamA;
    }

    public MatchTeam getTeamB() {
        return teamB;
    }

    public double getBet() {
        return bet;
    }

    public MatchState getState() {
        return state;
    }

    public void setState(MatchState state) {
        this.state = state;
    }

    public int getCountdown() {
        return countdown;
    }

    public void setCountdown(int countdown) {
        this.countdown = countdown;
    }

    public long getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(long startedAt) {
        this.startedAt = startedAt;
    }

    public long getEndedAt() {
        return endedAt;
    }

    public void setEndedAt(long endedAt) {
        this.endedAt = endedAt;
    }

    public long getDurationSeconds() {
        if (startedAt == 0) return 0;
        long end = endedAt == 0 ? System.currentTimeMillis() : endedAt;
        return Math.max(0, (end - startedAt) / 1000L);
    }

    public BukkitTask getTask() {
        return task;
    }

    public void setTask(BukkitTask task) {
        if (this.task != null) this.task.cancel();
        this.task = task;
    }

    public Set<UUID> getSpectators() {
        return spectators;
    }

    public Set<UUID> getRematchVotes() {
        return rematchVotes;
    }

    public Map<UUID, PostMatchInventory> getInventories() {
        return inventories;
    }

    public MatchTeam getWinner() {
        return winner;
    }

    public void setWinner(MatchTeam winner) {
        this.winner = winner;
    }

    public int getEloChange() {
        return eloChange;
    }

    public void setEloChange(int eloChange) {
        this.eloChange = eloChange;
    }

    public boolean isBetsPaid() {
        return betsPaid;
    }

    public void setBetsPaid(boolean betsPaid) {
        this.betsPaid = betsPaid;
    }
}

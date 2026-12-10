package de.theredend2000.duels.data.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class PlayerData {
    private final UUID uuid;
    private volatile String name;

    private int elo;
    private int wins;
    private int losses;
    private int draws;
    private int kills;
    private int deaths;
    private int winstreak;
    private int bestWinstreak;
    private int matches;

    private boolean allowRequests = true;
    private boolean allowPartyInvites = true;
    private boolean allowSpectators = true;
    private boolean showScoreboard = true;

    private long lastSeen;

    private final Map<String, KitStats> kitStats = new ConcurrentHashMap<>();
    private final Map<String, String> layouts = new ConcurrentHashMap<>();

    private volatile boolean dirty;

    public PlayerData(UUID uuid, String name, int defaultElo) {
        this.uuid = uuid;
        this.name = name;
        this.elo = defaultElo;
    }

    public UUID getUuid() {
        return uuid;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        if (name != null && !name.equals(this.name)) {
            this.name = name;
            markDirty();
        }
    }

    public int getElo() {
        return elo;
    }

    public void setElo(int elo) {
        this.elo = Math.max(0, elo);
    }

    public int getWins() {
        return wins;
    }

    public void setWins(int wins) {
        this.wins = wins;
    }

    public int getLosses() {
        return losses;
    }

    public void setLosses(int losses) {
        this.losses = losses;
    }

    public int getDraws() {
        return draws;
    }

    public void setDraws(int draws) {
        this.draws = draws;
    }

    public int getKills() {
        return kills;
    }

    public void setKills(int kills) {
        this.kills = kills;
    }

    public int getDeaths() {
        return deaths;
    }

    public void setDeaths(int deaths) {
        this.deaths = deaths;
    }

    public int getWinstreak() {
        return winstreak;
    }

    public void setWinstreak(int winstreak) {
        this.winstreak = winstreak;
    }

    public int getBestWinstreak() {
        return bestWinstreak;
    }

    public void setBestWinstreak(int bestWinstreak) {
        this.bestWinstreak = bestWinstreak;
    }

    public int getMatches() {
        return matches;
    }

    public void setMatches(int matches) {
        this.matches = matches;
    }

    public boolean isAllowRequests() {
        return allowRequests;
    }

    public void setAllowRequests(boolean allowRequests) {
        this.allowRequests = allowRequests;
        markDirty();
    }

    public boolean isAllowPartyInvites() {
        return allowPartyInvites;
    }

    public void setAllowPartyInvites(boolean allowPartyInvites) {
        this.allowPartyInvites = allowPartyInvites;
        markDirty();
    }

    public boolean isAllowSpectators() {
        return allowSpectators;
    }

    public void setAllowSpectators(boolean allowSpectators) {
        this.allowSpectators = allowSpectators;
        markDirty();
    }

    public boolean isShowScoreboard() {
        return showScoreboard;
    }

    public void setShowScoreboard(boolean showScoreboard) {
        this.showScoreboard = showScoreboard;
        markDirty();
    }

    public long getLastSeen() {
        return lastSeen;
    }

    public void setLastSeen(long lastSeen) {
        this.lastSeen = lastSeen;
    }

    public KitStats getKitStats(String kit, int defaultElo) {
        String key = kit.toLowerCase(java.util.Locale.ROOT);
        KitStats stats = kitStats.get(key);
        if (stats == null) {
            stats = new KitStats(defaultElo, 0, 0);
            kitStats.put(key, stats);
        }
        return stats;
    }

    public KitStats peekKitStats(String kit) {
        return kitStats.get(kit.toLowerCase(java.util.Locale.ROOT));
    }

    public void putKitStats(String kit, KitStats stats) {
        kitStats.put(kit.toLowerCase(java.util.Locale.ROOT), stats);
    }

    public Map<String, KitStats> getAllKitStats() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(kitStats));
    }

    public void clearKitStats() {
        kitStats.clear();
    }

    public void removeKitStats(String kit) {
        kitStats.remove(kit.toLowerCase(java.util.Locale.ROOT));
    }

    public String getLayout(String kit) {
        return layouts.get(kit.toLowerCase(java.util.Locale.ROOT));
    }

    public void setLayout(String kit, String base64) {
        String key = kit.toLowerCase(java.util.Locale.ROOT);
        if (base64 == null) {
            layouts.remove(key);
        } else {
            layouts.put(key, base64);
        }
        markDirty();
    }

    public Map<String, String> getLayouts() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(layouts));
    }

    public boolean isDirty() {
        return dirty;
    }

    public void markDirty() {
        this.dirty = true;
    }

    public void clearDirty() {
        this.dirty = false;
    }
}

package de.theredend2000.duels.data;

import de.theredend2000.duels.data.model.LeaderboardEntry;
import de.theredend2000.duels.data.model.MatchRecord;
import de.theredend2000.duels.data.model.PlayerData;
import de.theredend2000.duels.data.model.StatType;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public interface DataRepository {
    void init();

    void shutdown();

    String getType();

    CompletableFuture<PlayerData> loadPlayer(UUID uuid, String name);

    CompletableFuture<PlayerData> findPlayer(UUID uuid);

    CompletableFuture<PlayerData> findPlayerByName(String name);

    CompletableFuture<Void> savePlayer(PlayerData data);

    CompletableFuture<List<LeaderboardEntry>> getTop(StatType type, int limit);

    CompletableFuture<List<LeaderboardEntry>> getTopKitElo(String kit, int limit);

    CompletableFuture<Void> saveMatch(MatchRecord record);

    CompletableFuture<List<MatchRecord>> getRecentMatches(UUID uuid, int limit);

    CompletableFuture<List<PlayerData>> getAllPlayers();

    CompletableFuture<Void> deleteKitData(String kit);
}

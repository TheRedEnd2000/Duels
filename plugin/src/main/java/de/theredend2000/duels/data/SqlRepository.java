package de.theredend2000.duels.data;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import de.theredend2000.duels.data.model.KitStats;
import de.theredend2000.duels.data.model.LeaderboardEntry;
import de.theredend2000.duels.data.model.MatchRecord;
import de.theredend2000.duels.data.model.PlayerData;
import de.theredend2000.duels.data.model.StatType;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;

public class SqlRepository implements DataRepository {
    public enum Dialect {SQLITE, MYSQL, MARIADB}

    private static final int SCHEMA_VERSION = 1;

    private final JavaPlugin plugin;
    private final Dialect dialect;
    private final ConfigurationSection mysql;
    private final String prefix;
    private final int defaultElo;

    private HikariDataSource dataSource;
    private ExecutorService executor;

    public SqlRepository(JavaPlugin plugin, Dialect dialect, ConfigurationSection mysql, String tablePrefix, int defaultElo) {
        this.plugin = plugin;
        this.dialect = dialect;
        this.mysql = mysql;
        this.prefix = tablePrefix == null || tablePrefix.isEmpty() ? "duels_" : tablePrefix.replaceAll("[^A-Za-z0-9_]", "");
        this.defaultElo = defaultElo;
    }

    @Override
    public String getType() {
        return dialect.name();
    }

    @Override
    public void init() {
        HikariConfig config = new HikariConfig();
        config.setPoolName("Duels-" + dialect.name());
        if (dialect == Dialect.SQLITE) {
            File folder = plugin.getDataFolder();
            if (!folder.exists()) folder.mkdirs();
            File dbFile = new File(folder, "database.db");
            config.setDriverClassName("org.sqlite.JDBC");
            config.setJdbcUrl("jdbc:sqlite:" + dbFile.getAbsolutePath());
            config.setMaximumPoolSize(1);
            config.setMinimumIdle(1);
            config.setConnectionTestQuery("SELECT 1");
            executor = Executors.newSingleThreadExecutor(threadFactory("Duels-SQLite"));
        } else {
            String host = mysql.getString("host", "localhost");
            int port = mysql.getInt("port", 3306);
            String database = mysql.getString("database", "duels");
            boolean ssl = mysql.getBoolean("use-ssl", false);
            String protocol = dialect == Dialect.MARIADB ? "jdbc:mariadb://" : "jdbc:mysql://";
            config.setJdbcUrl(protocol + host + ":" + port + "/" + database
                    + "?useSSL=" + ssl + "&allowPublicKeyRetrieval=true&characterEncoding=utf8&useUnicode=true");
            String driver = findDriver();
            if (driver != null) config.setDriverClassName(driver);
            config.setUsername(mysql.getString("username", "root"));
            config.setPassword(mysql.getString("password", ""));
            config.setMaximumPoolSize(Math.max(2, mysql.getInt("pool.maximum-pool-size", 8)));
            config.setMinimumIdle(Math.max(1, mysql.getInt("pool.minimum-idle", 2)));
            config.setConnectionTimeout(mysql.getLong("pool.connection-timeout", 10000L));
            config.setMaxLifetime(mysql.getLong("pool.max-lifetime", 1800000L));
            config.addDataSourceProperty("cachePrepStmts", "true");
            config.addDataSourceProperty("prepStmtCacheSize", "250");
            config.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
            config.addDataSourceProperty("useServerPrepStmts", "true");
            ConfigurationSection properties = mysql.getConfigurationSection("properties");
            if (properties != null) {
                for (Map.Entry<String, Object> entry : properties.getValues(false).entrySet()) {
                    config.addDataSourceProperty(entry.getKey(), String.valueOf(entry.getValue()));
                }
            }
            executor = Executors.newFixedThreadPool(4, threadFactory("Duels-SQL"));
        }
        dataSource = new HikariDataSource(config);
        createTables();
    }

    private String findDriver() {
        String[] candidates = dialect == Dialect.MARIADB
                ? new String[]{"org.mariadb.jdbc.Driver", "com.mysql.cj.jdbc.Driver", "com.mysql.jdbc.Driver"}
                : new String[]{"com.mysql.cj.jdbc.Driver", "com.mysql.jdbc.Driver", "org.mariadb.jdbc.Driver"};
        for (String candidate : candidates) {
            try {
                Class.forName(candidate);
                return candidate;
            } catch (ClassNotFoundException ignored) {
            }
        }
        plugin.getLogger().warning("No MySQL/MariaDB JDBC driver found on the server, relying on DriverManager.");
        return null;
    }

    private static java.util.concurrent.ThreadFactory threadFactory(final String name) {
        final AtomicInteger counter = new AtomicInteger();
        return runnable -> {
            Thread thread = new Thread(runnable, name + "-" + counter.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
    }

    @Override
    public void shutdown() {
        if (executor != null) {
            executor.shutdown();
            try {
                if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                    executor.shutdownNow();
                }
            } catch (InterruptedException e) {
                executor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
    }

    private String t(String table) {
        return prefix + table;
    }

    private void createTables() {
        boolean sqlite = dialect == Dialect.SQLITE;
        String text = sqlite ? "TEXT" : "MEDIUMTEXT";
        String engine = sqlite ? "" : " ENGINE=InnoDB DEFAULT CHARSET=utf8mb4";
        try (Connection conn = dataSource.getConnection(); Statement st = conn.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS " + t("schema") + " (version INT NOT NULL)" + engine);
            st.execute("CREATE TABLE IF NOT EXISTS " + t("players") + " ("
                    + "uuid VARCHAR(36) NOT NULL PRIMARY KEY,"
                    + "name VARCHAR(16),"
                    + "elo INT NOT NULL DEFAULT " + defaultElo + ","
                    + "wins INT NOT NULL DEFAULT 0,"
                    + "losses INT NOT NULL DEFAULT 0,"
                    + "draws INT NOT NULL DEFAULT 0,"
                    + "kills INT NOT NULL DEFAULT 0,"
                    + "deaths INT NOT NULL DEFAULT 0,"
                    + "winstreak INT NOT NULL DEFAULT 0,"
                    + "best_winstreak INT NOT NULL DEFAULT 0,"
                    + "matches INT NOT NULL DEFAULT 0,"
                    + "allow_requests INT NOT NULL DEFAULT 1,"
                    + "allow_party INT NOT NULL DEFAULT 1,"
                    + "allow_spectators INT NOT NULL DEFAULT 1,"
                    + "show_scoreboard INT NOT NULL DEFAULT 1,"
                    + "last_seen BIGINT NOT NULL DEFAULT 0"
                    + (sqlite ? "" : ", INDEX " + t("idx_players_name") + " (name)")
                    + ")" + engine);
            st.execute("CREATE TABLE IF NOT EXISTS " + t("kit_stats") + " ("
                    + "uuid VARCHAR(36) NOT NULL,"
                    + "kit VARCHAR(64) NOT NULL,"
                    + "elo INT NOT NULL,"
                    + "wins INT NOT NULL DEFAULT 0,"
                    + "losses INT NOT NULL DEFAULT 0,"
                    + "PRIMARY KEY (uuid, kit)"
                    + (sqlite ? "" : ", INDEX " + t("idx_kit_stats_kit") + " (kit, elo)")
                    + ")" + engine);
            st.execute("CREATE TABLE IF NOT EXISTS " + t("layouts") + " ("
                    + "uuid VARCHAR(36) NOT NULL,"
                    + "kit VARCHAR(64) NOT NULL,"
                    + "data " + text + " NOT NULL,"
                    + "PRIMARY KEY (uuid, kit))" + engine);
            st.execute("CREATE TABLE IF NOT EXISTS " + t("matches") + " ("
                    + "id VARCHAR(36) NOT NULL PRIMARY KEY,"
                    + "ts BIGINT NOT NULL,"
                    + "kit VARCHAR(64),"
                    + "arena VARCHAR(64),"
                    + "type VARCHAR(24),"
                    + "ranked INT NOT NULL DEFAULT 0,"
                    + "winners TEXT,"
                    + "losers TEXT,"
                    + "winner_names TEXT,"
                    + "loser_names TEXT,"
                    + "elo_change INT NOT NULL DEFAULT 0,"
                    + "duration BIGINT NOT NULL DEFAULT 0)" + engine);
            st.execute("CREATE TABLE IF NOT EXISTS " + t("match_players") + " ("
                    + "match_id VARCHAR(36) NOT NULL,"
                    + "uuid VARCHAR(36) NOT NULL,"
                    + "PRIMARY KEY (match_id, uuid)"
                    + (sqlite ? "" : ", INDEX " + t("idx_match_players_uuid") + " (uuid)")
                    + ")" + engine);
            if (sqlite) {
                st.execute("CREATE INDEX IF NOT EXISTS " + t("idx_players_name") + " ON " + t("players") + " (name)");
                st.execute("CREATE INDEX IF NOT EXISTS " + t("idx_kit_stats_kit") + " ON " + t("kit_stats") + " (kit, elo)");
                st.execute("CREATE INDEX IF NOT EXISTS " + t("idx_match_players_uuid") + " ON " + t("match_players") + " (uuid)");
            }

            int version = 0;
            try (ResultSet rs = st.executeQuery("SELECT version FROM " + t("schema"))) {
                if (rs.next()) {
                    version = rs.getInt(1);
                } else {
                    st.execute("INSERT INTO " + t("schema") + " (version) VALUES (" + SCHEMA_VERSION + ")");
                    version = SCHEMA_VERSION;
                }
            }
            if (version < SCHEMA_VERSION) {
                st.execute("UPDATE " + t("schema") + " SET version = " + SCHEMA_VERSION);
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not create the Duels database tables", e);
        }
    }

    private String upsert(String table, String columns, String placeholders, String keyColumns, String[] updateColumns) {
        if (dialect == Dialect.SQLITE) {
            return "INSERT OR REPLACE INTO " + t(table) + " (" + columns + ") VALUES (" + placeholders + ")";
        }
        StringBuilder sb = new StringBuilder("INSERT INTO ").append(t(table)).append(" (").append(columns)
                .append(") VALUES (").append(placeholders).append(") ON DUPLICATE KEY UPDATE ");
        for (int i = 0; i < updateColumns.length; i++) {
            if (i > 0) sb.append(", ");
            sb.append(updateColumns[i]).append(" = VALUES(").append(updateColumns[i]).append(')');
        }
        return sb.toString();
    }

    private interface SqlCall<T> {
        T call(Connection connection) throws SQLException;
    }

    private <T> CompletableFuture<T> async(final SqlCall<T> call) {
        final CompletableFuture<T> future = new CompletableFuture<>();
        try {
            executor.execute(() -> {
                try (Connection connection = dataSource.getConnection()) {
                    future.complete(call.call(connection));
                } catch (Throwable t) {
                    plugin.getLogger().log(Level.SEVERE, "Database error", t);
                    future.completeExceptionally(t);
                }
            });
        } catch (Throwable rejected) {
            future.completeExceptionally(rejected);
        }
        return future;
    }

    @Override
    public CompletableFuture<PlayerData> loadPlayer(final UUID uuid, final String name) {
        return async(conn -> {
            PlayerData data = readPlayer(conn, uuid);
            if (data == null) {
                data = new PlayerData(uuid, name, defaultElo);
                data.markDirty();
            } else if (name != null) {
                data.setName(name);
            }
            return data;
        });
    }

    @Override
    public CompletableFuture<PlayerData> findPlayer(final UUID uuid) {
        return async(conn -> readPlayer(conn, uuid));
    }

    @Override
    public CompletableFuture<PlayerData> findPlayerByName(final String name) {
        return async(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("SELECT uuid FROM " + t("players")
                    + " WHERE LOWER(name) = ? ORDER BY last_seen DESC LIMIT 1")) {
                ps.setString(1, name.toLowerCase(Locale.ROOT));
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) return null;
                    return readPlayer(conn, UUID.fromString(rs.getString(1)));
                }
            }
        });
    }

    private PlayerData readPlayer(Connection conn, UUID uuid) throws SQLException {
        PlayerData data;
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM " + t("players") + " WHERE uuid = ?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                data = new PlayerData(uuid, rs.getString("name"), rs.getInt("elo"));
                data.setWins(rs.getInt("wins"));
                data.setLosses(rs.getInt("losses"));
                data.setDraws(rs.getInt("draws"));
                data.setKills(rs.getInt("kills"));
                data.setDeaths(rs.getInt("deaths"));
                data.setWinstreak(rs.getInt("winstreak"));
                data.setBestWinstreak(rs.getInt("best_winstreak"));
                data.setMatches(rs.getInt("matches"));
                data.setAllowRequests(rs.getInt("allow_requests") != 0);
                data.setAllowPartyInvites(rs.getInt("allow_party") != 0);
                data.setAllowSpectators(rs.getInt("allow_spectators") != 0);
                data.setShowScoreboard(rs.getInt("show_scoreboard") != 0);
                data.setLastSeen(rs.getLong("last_seen"));
            }
        }
        try (PreparedStatement ps = conn.prepareStatement("SELECT kit, elo, wins, losses FROM " + t("kit_stats") + " WHERE uuid = ?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    data.putKitStats(rs.getString(1), new KitStats(rs.getInt(2), rs.getInt(3), rs.getInt(4)));
                }
            }
        }
        try (PreparedStatement ps = conn.prepareStatement("SELECT kit, data FROM " + t("layouts") + " WHERE uuid = ?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    data.setLayout(rs.getString(1), rs.getString(2));
                }
            }
        }
        data.clearDirty();
        return data;
    }

    @Override
    public CompletableFuture<Void> savePlayer(final PlayerData data) {
        data.clearDirty();
        return async(conn -> {
            boolean autoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                writePlayer(conn, data);
                conn.commit();
            } catch (SQLException e) {
                conn.rollback();
                data.markDirty();
                throw e;
            } finally {
                conn.setAutoCommit(autoCommit);
            }
            return null;
        });
    }

    private void writePlayer(Connection conn, PlayerData data) throws SQLException {
        String uuid = data.getUuid().toString();
        String sql = upsert("players",
                "uuid, name, elo, wins, losses, draws, kills, deaths, winstreak, best_winstreak, matches, allow_requests, allow_party, allow_spectators, show_scoreboard, last_seen",
                "?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?", "uuid",
                new String[]{"name", "elo", "wins", "losses", "draws", "kills", "deaths", "winstreak", "best_winstreak",
                        "matches", "allow_requests", "allow_party", "allow_spectators", "show_scoreboard", "last_seen"});
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, uuid);
            ps.setString(2, data.getName());
            ps.setInt(3, data.getElo());
            ps.setInt(4, data.getWins());
            ps.setInt(5, data.getLosses());
            ps.setInt(6, data.getDraws());
            ps.setInt(7, data.getKills());
            ps.setInt(8, data.getDeaths());
            ps.setInt(9, data.getWinstreak());
            ps.setInt(10, data.getBestWinstreak());
            ps.setInt(11, data.getMatches());
            ps.setInt(12, data.isAllowRequests() ? 1 : 0);
            ps.setInt(13, data.isAllowPartyInvites() ? 1 : 0);
            ps.setInt(14, data.isAllowSpectators() ? 1 : 0);
            ps.setInt(15, data.isShowScoreboard() ? 1 : 0);
            ps.setLong(16, data.getLastSeen());
            ps.executeUpdate();
        }
        try (PreparedStatement del = conn.prepareStatement("DELETE FROM " + t("kit_stats") + " WHERE uuid = ?")) {
            del.setString(1, uuid);
            del.executeUpdate();
        }
        Map<String, KitStats> kits = data.getAllKitStats();
        if (!kits.isEmpty()) {
            try (PreparedStatement ps = conn.prepareStatement("INSERT INTO " + t("kit_stats") + " (uuid, kit, elo, wins, losses) VALUES (?, ?, ?, ?, ?)")) {
                for (Map.Entry<String, KitStats> entry : kits.entrySet()) {
                    ps.setString(1, uuid);
                    ps.setString(2, entry.getKey());
                    ps.setInt(3, entry.getValue().getElo());
                    ps.setInt(4, entry.getValue().getWins());
                    ps.setInt(5, entry.getValue().getLosses());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
        }
        try (PreparedStatement del = conn.prepareStatement("DELETE FROM " + t("layouts") + " WHERE uuid = ?")) {
            del.setString(1, uuid);
            del.executeUpdate();
        }
        Map<String, String> layouts = data.getLayouts();
        if (!layouts.isEmpty()) {
            try (PreparedStatement ps = conn.prepareStatement("INSERT INTO " + t("layouts") + " (uuid, kit, data) VALUES (?, ?, ?)")) {
                for (Map.Entry<String, String> entry : layouts.entrySet()) {
                    ps.setString(1, uuid);
                    ps.setString(2, entry.getKey());
                    ps.setString(3, entry.getValue());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
        }
    }

    @Override
    public CompletableFuture<List<LeaderboardEntry>> getTop(final StatType type, final int limit) {
        return async(conn -> {
            String column = type.getKey();
            String where = type == StatType.ELO ? "matches > 0" : column + " > 0";
            List<LeaderboardEntry> result = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement("SELECT uuid, name, " + column + " FROM " + t("players")
                    + " WHERE " + where + " ORDER BY " + column + " DESC LIMIT ?")) {
                ps.setInt(1, limit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        result.add(new LeaderboardEntry(UUID.fromString(rs.getString(1)), rs.getString(2), rs.getInt(3)));
                    }
                }
            }
            return result;
        });
    }

    @Override
    public CompletableFuture<List<LeaderboardEntry>> getTopKitElo(final String kit, final int limit) {
        return async(conn -> {
            List<LeaderboardEntry> result = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement("SELECT k.uuid, p.name, k.elo FROM " + t("kit_stats") + " k LEFT JOIN "
                    + t("players") + " p ON p.uuid = k.uuid WHERE k.kit = ? AND (k.wins + k.losses) > 0 ORDER BY k.elo DESC LIMIT ?")) {
                ps.setString(1, kit.toLowerCase(Locale.ROOT));
                ps.setInt(2, limit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        result.add(new LeaderboardEntry(UUID.fromString(rs.getString(1)), rs.getString(2), rs.getInt(3)));
                    }
                }
            }
            return result;
        });
    }

    @Override
    public CompletableFuture<Void> saveMatch(final MatchRecord record) {
        return async(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("INSERT INTO " + t("matches")
                    + " (id, ts, kit, arena, type, ranked, winners, losers, winner_names, loser_names, elo_change, duration)"
                    + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
                ps.setString(1, record.getId());
                ps.setLong(2, record.getTimestamp());
                ps.setString(3, record.getKit());
                ps.setString(4, record.getArena());
                ps.setString(5, record.getType());
                ps.setInt(6, record.isRanked() ? 1 : 0);
                ps.setString(7, MatchRecord.joinUuids(record.getWinners()));
                ps.setString(8, MatchRecord.joinUuids(record.getLosers()));
                ps.setString(9, record.getWinnerNames());
                ps.setString(10, record.getLoserNames());
                ps.setInt(11, record.getEloChange());
                ps.setLong(12, record.getDurationSeconds());
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement("INSERT INTO " + t("match_players") + " (match_id, uuid) VALUES (?, ?)")) {
                List<UUID> all = new ArrayList<>(record.getWinners());
                all.addAll(record.getLosers());
                for (UUID uuid : all) {
                    ps.setString(1, record.getId());
                    ps.setString(2, uuid.toString());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            return null;
        });
    }

    @Override
    public CompletableFuture<List<MatchRecord>> getRecentMatches(final UUID uuid, final int limit) {
        return async(conn -> {
            List<MatchRecord> result = new ArrayList<>();
            try (PreparedStatement ps = conn.prepareStatement("SELECT m.* FROM " + t("matches") + " m JOIN " + t("match_players")
                    + " mp ON mp.match_id = m.id WHERE mp.uuid = ? ORDER BY m.ts DESC LIMIT ?")) {
                ps.setString(1, uuid.toString());
                ps.setInt(2, limit);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        result.add(new MatchRecord(rs.getString("id"), rs.getLong("ts"), rs.getString("kit"), rs.getString("arena"),
                                rs.getString("type"), rs.getInt("ranked") != 0,
                                MatchRecord.splitUuids(rs.getString("winners")), MatchRecord.splitUuids(rs.getString("losers")),
                                rs.getString("winner_names"), rs.getString("loser_names"),
                                rs.getInt("elo_change"), rs.getLong("duration")));
                    }
                }
            }
            return result;
        });
    }

    @Override
    public CompletableFuture<List<PlayerData>> getAllPlayers() {
        return async(conn -> {
            List<UUID> uuids = new ArrayList<>();
            try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery("SELECT uuid FROM " + t("players"))) {
                while (rs.next()) {
                    uuids.add(UUID.fromString(rs.getString(1)));
                }
            }
            List<PlayerData> result = new ArrayList<>();
            for (UUID uuid : uuids) {
                PlayerData data = readPlayer(conn, uuid);
                if (data != null) result.add(data);
            }
            return result;
        });
    }

    @Override
    public CompletableFuture<Void> deleteKitData(final String kit) {
        return async(conn -> {
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM " + t("kit_stats") + " WHERE kit = ?")) {
                ps.setString(1, kit.toLowerCase(Locale.ROOT));
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM " + t("layouts") + " WHERE kit = ?")) {
                ps.setString(1, kit.toLowerCase(Locale.ROOT));
                ps.executeUpdate();
            }
            return null;
        });
    }
}

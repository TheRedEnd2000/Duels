package de.theredend2000.duels;

import de.theredend2000.duels.arena.ArenaManager;
import de.theredend2000.duels.arena.SelectionManager;
import de.theredend2000.duels.arena.regen.RegenService;
import de.theredend2000.duels.commands.DuelCommand;
import de.theredend2000.duels.commands.DuelsAdminCommand;
import de.theredend2000.duels.data.DataRepository;
import de.theredend2000.duels.data.MigrationService;
import de.theredend2000.duels.data.SqlRepository;
import de.theredend2000.duels.data.YamlRepository;
import de.theredend2000.duels.hooks.DuelsExpansion;
import de.theredend2000.duels.hooks.EconomyHook;
import de.theredend2000.duels.kit.KitEditorManager;
import de.theredend2000.duels.kit.KitManager;
import de.theredend2000.duels.listeners.ArenaListener;
import de.theredend2000.duels.listeners.ChatInputListener;
import de.theredend2000.duels.listeners.ItemListener;
import de.theredend2000.duels.listeners.MatchListener;
import de.theredend2000.duels.listeners.MenuListener;
import de.theredend2000.duels.listeners.PlayerConnectionListener;
import de.theredend2000.duels.listeners.RestrictionListener;
import de.theredend2000.duels.listeners.SignListener;
import de.theredend2000.duels.managers.ItemManager;
import de.theredend2000.duels.managers.LeaderboardManager;
import de.theredend2000.duels.managers.LobbyItemManager;
import de.theredend2000.duels.managers.LobbyManager;
import de.theredend2000.duels.managers.MessageManager;
import de.theredend2000.duels.managers.PlayerDataManager;
import de.theredend2000.duels.managers.RewardManager;
import de.theredend2000.duels.managers.ScoreboardManager;
import de.theredend2000.duels.match.MatchManager;
import de.theredend2000.duels.menu.MenuOpener;
import de.theredend2000.duels.migration.LegacyMigrator;
import de.theredend2000.duels.party.PartyManager;
import de.theredend2000.duels.platform.PlatformAccess;
import de.theredend2000.duels.player.PlayerStateManager;
import de.theredend2000.duels.queue.QueueManager;
import de.theredend2000.duels.request.RequestManager;
import de.theredend2000.duels.spectate.SpectateManager;
import de.theredend2000.duels.util.ConfigMigrationHandler;
import de.theredend2000.duels.util.ConfigUpdater;
import de.theredend2000.duels.util.UpdateChecker;
import net.kyori.adventure.platform.bukkit.BukkitAudiences;
import org.bstats.bukkit.Metrics;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.Locale;
import java.util.logging.Level;

public final class Main extends JavaPlugin {
    private static Main instance;

    private de.theredend2000.duels.replay.ReplayManager replayManager;
    private BukkitAudiences adventure;
    private MessageManager messageManager;
    private DataRepository dataRepository;
    private PlayerDataManager playerDataManager;
    private PlayerStateManager playerStateManager;
    private LobbyManager lobbyManager;
    private ItemManager itemManager;
    private LobbyItemManager lobbyItemManager;
    private RegenService regenService;
    private ArenaManager arenaManager;
    private KitManager kitManager;
    private SelectionManager selectionManager;
    private MatchManager matchManager;
    private QueueManager queueManager;
    private RequestManager requestManager;
    private PartyManager partyManager;
    private SpectateManager spectateManager;
    private KitEditorManager kitEditorManager;
    private ScoreboardManager scoreboardManager;
    private RewardManager rewardManager;
    private LeaderboardManager leaderboardManager;
    private EconomyHook economy;
    private ChatInputListener chatInput;
    private MenuOpener menuOpener;
    private MigrationService migrationService;
    private UpdateChecker updateChecker;

    @Override
    public void onEnable() {
        instance = this;
        long start = System.currentTimeMillis();

        LegacyMigrator legacy = new LegacyMigrator(this);
        boolean migrateLegacy = legacy.isNeeded();
        if (migrateLegacy) legacy.backup();

        saveDefaultConfig();
        ConfigUpdater.update(this, "config.yml", new File(getDataFolder(), "config.yml"), ConfigMigrationHandler::migrateConfig);
        reloadConfig();

        getLogger().info("Platform: " + PlatformAccess.get().getName());
        adventure = BukkitAudiences.create(this);
        messageManager = new MessageManager(this);

        dataRepository = createRepository(getConfig().getString("storage.type", "SQLITE"));
        if (dataRepository == null) {
            getLogger().warning("Unknown storage.type, falling back to SQLITE.");
            dataRepository = createRepository("SQLITE");
        }
        try {
            dataRepository.init();
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "Could not connect to the " + dataRepository.getType() + " storage, falling back to YAML", e);
            dataRepository = createRepository("YAML");
            dataRepository.init();
        }

        playerDataManager = new PlayerDataManager(this, dataRepository);
        playerStateManager = new PlayerStateManager(this);
        lobbyManager = new LobbyManager(this);
        itemManager = new ItemManager(this);
        lobbyItemManager = new LobbyItemManager(this);
        regenService = new RegenService(this);
        arenaManager = new ArenaManager(this);
        kitManager = new KitManager(this);
        selectionManager = new SelectionManager();
        matchManager = new MatchManager(this);
        queueManager = new QueueManager(this);
        requestManager = new RequestManager(this);
        partyManager = new PartyManager(this);
        de.theredend2000.duels.api.DuelsAPI.init(this);
        spectateManager = new SpectateManager(this);
        kitEditorManager = new KitEditorManager(this);
        scoreboardManager = new ScoreboardManager(this);
        rewardManager = new RewardManager(this);
        leaderboardManager = new LeaderboardManager(this);
        economy = new EconomyHook(this);
        chatInput = new ChatInputListener(this);
        menuOpener = new MenuOpener(this);
        migrationService = new MigrationService(this);
        updateChecker = new UpdateChecker(this);

        if (Bukkit.getPluginManager().getPlugin("packetevents") != null) {
            try {
                replayManager = new de.theredend2000.duels.replay.ReplayManager(this);
                getLogger().info("PacketEvents found - replays are enabled.");
            } catch (Throwable t) {
                replayManager = null;
                getLogger().log(Level.WARNING, "PacketEvents found, but replays could not be enabled", t);
            }
        } else {
            getLogger().info("PacketEvents not installed - replays are disabled.");
        }

        regenService.start();
        arenaManager.load();
        kitManager.load();

        if (migrateLegacy) {
            legacy.migrate(dataRepository);
        }

        partyManager.setupExternal();
        Bukkit.getPluginManager().registerEvents(new MenuListener(), this);
        Bukkit.getPluginManager().registerEvents(chatInput, this);
        Bukkit.getPluginManager().registerEvents(new PlayerConnectionListener(this), this);
        Bukkit.getPluginManager().registerEvents(new MatchListener(this), this);
        Bukkit.getPluginManager().registerEvents(new ArenaListener(this), this);
        Bukkit.getPluginManager().registerEvents(new RestrictionListener(this), this);
        Bukkit.getPluginManager().registerEvents(new ItemListener(this), this);
        Bukkit.getPluginManager().registerEvents(new SignListener(this), this);
        if (replayManager != null) {
            Bukkit.getPluginManager().registerEvents(new de.theredend2000.duels.replay.ReplayListener(this, replayManager), this);
            replayManager.start();
        }

        registerCommand("duel", new DuelCommand(this));
        registerCommand("duels", new DuelsAdminCommand(this));

        playerDataManager.start();
        queueManager.start();
        requestManager.start();
        scoreboardManager.start();
        leaderboardManager.start();

        Bukkit.getScheduler().runTask(this, () -> {
            economy.hook();
            if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
                new DuelsExpansion(this).register();
                getLogger().info("PlaceholderAPI found - %duels_...% placeholders registered.");
            }
            updateChecker.check();
        });

        try {
            new Metrics(this, 19494);
        } catch (Throwable ignored) {
        }
        getLogger().info("Duels " + getDescription().getVersion() + " enabled in " + (System.currentTimeMillis() - start)
                + "ms (" + arenaManager.getArenas().size() + " arenas, " + kitManager.getKits().size() + " kits, storage "
                + dataRepository.getType() + ").");
    }

    @Override
    public void onDisable() {
        try {
            if (matchManager != null) matchManager.shutdown();
            if (replayManager != null) replayManager.shutdown();
            if (spectateManager != null) spectateManager.stopAll();
            if (kitEditorManager != null) kitEditorManager.stopAll();
            if (queueManager != null) queueManager.stop();
            if (requestManager != null) requestManager.stop();
            if (scoreboardManager != null) scoreboardManager.stop();
            if (leaderboardManager != null) leaderboardManager.stop();
            if (regenService != null) regenService.stop();
            if (playerDataManager != null) playerDataManager.stop();
            if (playerStateManager != null) playerStateManager.shutdown();
        } catch (Throwable t) {
            getLogger().log(Level.SEVERE, "Error while shutting down Duels", t);
        }
        if (dataRepository != null) dataRepository.shutdown();
        if (adventure != null) {
            adventure.close();
            adventure = null;
        }
        instance = null;
    }

    private void registerCommand(String name, Object executor) {
        PluginCommand command = getCommand(name);
        if (command == null) {
            getLogger().severe("Command /" + name + " is missing in plugin.yml");
            return;
        }
        command.setExecutor((org.bukkit.command.CommandExecutor) executor);
        command.setTabCompleter((org.bukkit.command.TabCompleter) executor);
    }

    public DataRepository createRepository(String type) {
        String normalized = type == null ? "SQLITE" : type.trim().toUpperCase(Locale.ROOT);
        int defaultElo = getConfig().getInt("ranked.default-elo", 1000);
        String prefix = getConfig().getString("storage.table-prefix", "duels_");
        switch (normalized) {
            case "YAML":
                return new YamlRepository(this, defaultElo, getConfig().getInt("stats.match-history-size", 280));
            case "SQLITE":
                return new SqlRepository(this, SqlRepository.Dialect.SQLITE, getConfig().getConfigurationSection("storage.mysql"), prefix, defaultElo);
            case "MYSQL":
                return new SqlRepository(this, SqlRepository.Dialect.MYSQL, getConfig().getConfigurationSection("storage.mysql"), prefix, defaultElo);
            case "MARIADB":
                return new SqlRepository(this, SqlRepository.Dialect.MARIADB, getConfig().getConfigurationSection("storage.mysql"), prefix, defaultElo);
            default:
                return null;
        }
    }

    public void reload() {
        reloadConfig();
        messageManager.load();
        lobbyItemManager.load();
        lobbyManager.load();
        if (matchManager.getMatches().isEmpty()) {
            arenaManager.load();
            kitManager.load();
        } else {
            getLogger().info("Arenas and kits were not reloaded because matches are running.");
        }
        leaderboardManager.refresh();
    }

    public boolean isDisabledWorld(World world) {
        return world != null && getConfig().getStringList("restrictions.disabled-worlds").contains(world.getName());
    }

    public static Main getInstance() {
        return instance;
    }

    public BukkitAudiences getAdventure() {
        return adventure;
    }

    public de.theredend2000.duels.replay.ReplayManager getReplayManager() {
        return replayManager;
    }

    public MessageManager getMessageManager() {
        return messageManager;
    }

    public DataRepository getDataRepository() {
        return dataRepository;
    }

    public PlayerDataManager getPlayerDataManager() {
        return playerDataManager;
    }

    public PlayerStateManager getPlayerStateManager() {
        return playerStateManager;
    }

    public LobbyManager getLobbyManager() {
        return lobbyManager;
    }

    public ItemManager getItemManager() {
        return itemManager;
    }

    public LobbyItemManager getLobbyItemManager() {
        return lobbyItemManager;
    }

    public RegenService getRegenService() {
        return regenService;
    }

    public ArenaManager getArenaManager() {
        return arenaManager;
    }

    public KitManager getKitManager() {
        return kitManager;
    }

    public SelectionManager getSelectionManager() {
        return selectionManager;
    }

    public MatchManager getMatchManager() {
        return matchManager;
    }

    public QueueManager getQueueManager() {
        return queueManager;
    }

    public RequestManager getRequestManager() {
        return requestManager;
    }

    public PartyManager getPartyManager() {
        return partyManager;
    }

    public SpectateManager getSpectateManager() {
        return spectateManager;
    }

    public KitEditorManager getKitEditorManager() {
        return kitEditorManager;
    }

    public ScoreboardManager getScoreboardManager() {
        return scoreboardManager;
    }

    public RewardManager getRewardManager() {
        return rewardManager;
    }

    public LeaderboardManager getLeaderboardManager() {
        return leaderboardManager;
    }

    public EconomyHook getEconomy() {
        return economy;
    }

    public ChatInputListener getChatInput() {
        return chatInput;
    }

    public MenuOpener getMenuOpener() {
        return menuOpener;
    }

    public MigrationService getMigrationService() {
        return migrationService;
    }

    public UpdateChecker getUpdateChecker() {
        return updateChecker;
    }
}

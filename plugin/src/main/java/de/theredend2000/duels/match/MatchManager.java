package de.theredend2000.duels.match;

import com.cryptomorin.xseries.XMaterial;
import de.theredend2000.duels.Main;
import de.theredend2000.duels.api.MatchEndEvent;
import de.theredend2000.duels.api.MatchStartEvent;
import de.theredend2000.duels.arena.Arena;
import de.theredend2000.duels.arena.ArenaState;
import de.theredend2000.duels.arena.regen.BlockTracker;
import de.theredend2000.duels.data.model.KitStats;
import de.theredend2000.duels.data.model.MatchRecord;
import de.theredend2000.duels.data.model.PlayerData;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.kit.KitRule;
import de.theredend2000.duels.managers.ItemManager;
import de.theredend2000.duels.managers.MessageManager;
import de.theredend2000.duels.platform.PlatformAccess;
import de.theredend2000.duels.platform.PlatformAdapter;
import de.theredend2000.duels.player.PlayerState;
import de.theredend2000.duels.util.ItemSerializer;
import de.theredend2000.duels.util.Materials;
import de.theredend2000.duels.util.Text;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public class MatchManager {
    private final Main plugin;
    private final Map<String, Match> matches = new ConcurrentHashMap<>();
    private final Map<UUID, Match> byPlayer = new ConcurrentHashMap<>();
    private final Map<String, Map<UUID, PostMatchInventory>> recentInventories = new ConcurrentHashMap<>();
    private final Map<String, Long> recentInventoryTimes = new ConcurrentHashMap<>();

    public MatchManager(Main plugin) {
        this.plugin = plugin;
    }

    private MessageManager msg() {
        return plugin.getMessageManager();
    }

    public Match getMatch(Player player) {
        return player == null ? null : byPlayer.get(player.getUniqueId());
    }

    public Match getMatch(UUID uuid) {
        return byPlayer.get(uuid);
    }

    public Match getMatchById(String id) {
        return matches.get(id);
    }

    public Collection<Match> getMatches() {
        return Collections.unmodifiableCollection(matches.values());
    }

    public boolean isInMatch(Player player) {
        return byPlayer.containsKey(player.getUniqueId());
    }

    public boolean isBusy(Player player) {
        return isInMatch(player)
                || plugin.getSpectateManager().isSpectating(player)
                || (plugin.getReplayManager() != null && plugin.getReplayManager().isWatching(player))
                || plugin.getKitEditorManager().isEditing(player);
    }

    public int countPlayersInMatches(Kit kit, MatchType type) {
        int count = 0;
        for (Match match : matches.values()) {
            if ((kit == null || match.getKit() == kit) && (type == null || match.getType() == type)) {
                count += match.getTeamA().size() + match.getTeamB().size();
            }
        }
        return count;
    }

    public PostMatchInventory getInventory(String matchId, UUID uuid) {
        Match running = matches.get(matchId);
        if (running != null && running.getInventories().containsKey(uuid)) {
            return running.getInventories().get(uuid);
        }
        Map<UUID, PostMatchInventory> map = recentInventories.get(matchId);
        return map == null ? null : map.get(uuid);
    }

    public PostMatchInventory getInventory(String matchId, String name) {
        Match running = matches.get(matchId);
        Map<UUID, PostMatchInventory> map = running != null ? running.getInventories() : recentInventories.get(matchId);
        if (map == null) return null;
        for (PostMatchInventory inventory : map.values()) {
            if (inventory.getName().equalsIgnoreCase(name)) return inventory;
        }
        return null;
    }

    public Match start(MatchType type, Kit kit, Arena preferredArena, List<Player> teamA, List<Player> teamB, double bet) {
        List<Player> all = new ArrayList<>(teamA);
        all.addAll(teamB);
        if (teamA.isEmpty() || teamB.isEmpty()) return null;
        for (Player player : all) {
            if (!player.isOnline()) return null;
            if (isBusy(player)) {
                sendAll(all, "match.start-failed.player-busy", "%player%", player.getName());
                return null;
            }
            if (plugin.isDisabledWorld(player.getWorld())) {
                sendAll(all, "match.start-failed.disabled-world", "%player%", player.getName());
                return null;
            }
        }
        if (kit == null || !kit.isEnabled()) {
            sendAll(all, "match.start-failed.kit-unavailable");
            return null;
        }

        Arena arena = preferredArena != null && preferredArena.isAvailable() && preferredArena.allowsKit(kit)
                ? preferredArena : plugin.getArenaManager().findFree(kit);
        if (arena == null) {
            sendAll(all, "match.start-failed.no-arena");
            return null;
        }

        if (bet > 0) {
            if (!plugin.getEconomy().isEnabled()) {
                bet = 0;
            } else {
                for (Player player : all) {
                    if (!plugin.getEconomy().has(player, bet)) {
                        sendAll(all, "bets.not-enough-money", "%player%", player.getName(),
                                "%amount%", plugin.getEconomy().format(bet));
                        return null;
                    }
                }
                List<Player> paid = new ArrayList<>();
                for (Player player : all) {
                    if (plugin.getEconomy().withdraw(player, bet)) {
                        paid.add(player);
                    } else {
                        for (Player refund : paid) plugin.getEconomy().deposit(refund, bet);
                        sendAll(all, "bets.not-enough-money", "%player%", player.getName(),
                                "%amount%", plugin.getEconomy().format(bet));
                        return null;
                    }
                }
            }
        }

        Match match = new Match(type, kit, arena, teamA, teamB, bet);
        arena.setState(ArenaState.IN_USE);
        arena.setMatch(match);
        arena.setTracker(new BlockTracker());
        matches.put(match.getId(), match);

        Location spawnA = arena.getSpawnA().toLocation();
        Location spawnB = arena.getSpawnB().toLocation();
        for (Player player : all) {
            byPlayer.put(player.getUniqueId(), match);
            plugin.getQueueManager().leave(player, true);
            plugin.getRequestManager().cancelAll(player);
            player.closeInventory();
            plugin.getPlayerStateManager().save(player);
        }
        int offset = 0;
        for (Player player : teamA) {
            preparePlayer(player, match, spread(spawnA, offset++));
        }
        offset = 0;
        for (Player player : teamB) {
            preparePlayer(player, match, spread(spawnB, offset++));
        }
        PlatformAdapter adapter = PlatformAccess.get();
        for (Player a : all) {
            for (Player b : all) {
                if (a != b) adapter.showPlayer(plugin, a, b);
            }
        }

        int countdown = kit.value(KitRule.COUNTDOWN) >= 0 ? kit.value(KitRule.COUNTDOWN)
                : plugin.getConfig().getInt("match.countdown.seconds", 5);
        match.setCountdown(countdown);
        sendStartMessages(match);
        for (Player player : all) {
            plugin.getScoreboardManager().refresh(player);
        }
        match.setTask(Bukkit.getScheduler().runTaskTimer(plugin, () -> tick(match), 0L, 20L));
        if (plugin.getReplayManager() != null) plugin.getReplayManager().startRecording(match);
        Bukkit.getPluginManager().callEvent(new MatchStartEvent(match));
        return match;
    }

    private static Location spread(Location base, int index) {
        if (index == 0) return base.clone();
        Location location = base.clone();
        double angle = Math.toRadians(location.getYaw() + 90);
        int side = index % 2 == 0 ? 1 : -1;
        double distance = 1.2D * ((index + 1) / 2);
        location.add(Math.cos(angle) * distance * side, 0, Math.sin(angle) * distance * side);
        return location;
    }

    private void preparePlayer(Player player, Match match, Location spawn) {
        PlatformAdapter adapter = PlatformAccess.get();
        Kit kit = match.getKit();
        player.teleport(spawn);
        PlayerState.clear(player);
        player.setGameMode(GameMode.SURVIVAL);
        player.setAllowFlight(false);
        player.setFlying(false);
        adapter.setMaxHealth(player, kit.value(KitRule.MAX_HEALTH));
        player.setHealth(adapter.getMaxHealth(player));
        kit.apply(player, getLayout(player, kit));
        kit.applyEffects(player);
        if (kit.getMode() == de.theredend2000.duels.kit.KitMode.COMBO) {
            player.setMaximumNoDamageTicks(plugin.getConfig().getInt("rules.combo-no-damage-ticks", 3));
        }
        if (kit.is(KitRule.LEGACY_COMBAT)) {
            adapter.setAttackSpeed(player, 1024);
        }
    }

    private ItemStack[] getLayout(Player player, Kit kit) {
        if (!kit.isEditable()) return null;
        PlayerData data = plugin.getPlayerDataManager().get(player);
        String raw = data.getLayout(kit.getName());
        if (raw == null) return null;
        try {
            ItemStack[] layout = ItemSerializer.resize(ItemSerializer.fromBase64(raw), 36);
            return kit.isValidLayout(layout) ? layout : null;
        } catch (Exception e) {
            return null;
        }
    }

    private void sendStartMessages(Match match) {
        for (Player player : match.getPlayers()) {
            MatchTeam own = match.getTeam(player.getUniqueId());
            MatchTeam other = match.getOther(own);
            String opponentElo = "";
            String ownElo = "";
            if (match.getType().isRanked()) {
                UUID opponent = match.getOpponent(player.getUniqueId());
                ownElo = String.valueOf(kitElo(player.getUniqueId(), match.getKit()));
                opponentElo = opponent == null ? "" : String.valueOf(kitElo(opponent, match.getKit()));
            }
            msg().sendList(player, match.getType().isRanked() ? "match.start-message-ranked" : "match.start-message",
                    "%opponents%", match.getTeamNames(other),
                    "%team%", match.getTeamNames(own),
                    "%kit%", Text.color(match.getKit().getDisplayName()),
                    "%arena%", Text.color(match.getArena().getDisplayName()),
                    "%elo%", ownElo,
                    "%opponent_elo%", opponentElo,
                    "%bet%", match.getBet() > 0 ? plugin.getEconomy().format(match.getBet()) : "-",
                    "%type%", msg().plain("types." + match.getType().getKey()));
        }
    }

    private int kitElo(UUID uuid, Kit kit) {
        PlayerData data = plugin.getPlayerDataManager().getCached(uuid);
        if (data == null) return plugin.getPlayerDataManager().getDefaultElo();
        return data.getKitStats(kit.getName(), plugin.getPlayerDataManager().getDefaultElo()).getElo();
    }

    private void tick(Match match) {
        switch (match.getState()) {
            case STARTING:
                tickCountdown(match);
                break;
            case RUNNING:
                tickRunning(match);
                break;
            case ENDING:
                match.setCountdown(match.getCountdown() - 1);
                if (match.getCountdown() <= 0) {
                    finish(match);
                }
                break;
            default:
                break;
        }
    }

    private void tickCountdown(Match match) {
        int seconds = match.getCountdown();
        boolean titles = plugin.getConfig().getBoolean("match.countdown.title", true);
        boolean chat = plugin.getConfig().getBoolean("match.countdown.chat", false);
        if (seconds > 0) {
            for (Player player : getActivePlayers(match)) {
                if (titles) {
                    Text.title(player, msg().plain("match.countdown.title", "%seconds%", String.valueOf(seconds)),
                            msg().plain("match.countdown.subtitle", "%seconds%", String.valueOf(seconds)), 0, 22, 0);
                }
                if (chat) msg().send(player, "match.countdown.chat", "%seconds%", String.valueOf(seconds));
                Materials.play(player, plugin.getConfig().getString("sounds.countdown", "BLOCK_NOTE_BLOCK_HAT"), 1f, 1f);
            }
            match.setCountdown(seconds - 1);
            return;
        }
        match.setState(MatchState.RUNNING);
        match.setStartedAt(System.currentTimeMillis());
        for (Player player : getActivePlayers(match)) {
            if (titles) {
                Text.title(player, msg().plain("match.started.title"), msg().plain("match.started.subtitle"), 0, 25, 10);
            }
            msg().send(player, "match.started.chat");
            Materials.play(player, plugin.getConfig().getString("sounds.match-start", "ENTITY_ENDER_DRAGON_GROWL"), 0.6f, 1.2f);
        }
    }

    private void tickRunning(Match match) {
        int maxDuration = plugin.getConfig().getInt("match.max-duration", 600);
        if (maxDuration > 0 && match.getDurationSeconds() >= maxDuration) {
            end(match, null, "timeout");
            return;
        }
        Arena arena = match.getArena();
        for (Player player : getActivePlayers(match)) {
            if (!match.isAlive(player.getUniqueId())) continue;
            Location location = player.getLocation();
            Location spawn = arena.getSpawnA().toLocation();
            if (spawn != null && !location.getWorld().equals(spawn.getWorld())) {
                eliminate(match, player, match.getLastDamager(player.getUniqueId()), "left-arena", false);
            }
        }
        if (match.getState() == MatchState.RUNNING) {
            for (Player player : getActivePlayers(match)) {
                plugin.getScoreboardManager().refresh(player);
            }
        }
    }

    public void eliminate(Match match, Player player, UUID killer, String causeKey, boolean leaving) {
        UUID uuid = player.getUniqueId();
        if (!match.isAlive(uuid) || match.getState() == MatchState.ENDING || match.getState() == MatchState.FINISHED) {
            if (leaving) leaveSingle(match, player);
            return;
        }
        MatchTeam team = match.getTeam(uuid);
        team.eliminate(uuid);
        if (plugin.getReplayManager() != null) plugin.getReplayManager().eliminated(match, player);
        match.getInventories().put(uuid, new PostMatchInventory(player, match.getStats(uuid), true));

        PlayerData victimData = plugin.getPlayerDataManager().get(player);
        victimData.setDeaths(victimData.getDeaths() + 1);
        victimData.markDirty();
        Player killerPlayer = killer == null ? null : Bukkit.getPlayer(killer);
        if (killer != null && match.isParticipant(killer)) {
            match.getStats(killer).kill();
            PlayerData killerData = plugin.getPlayerDataManager().getCached(killer);
            if (killerData != null) {
                killerData.setKills(killerData.getKills() + 1);
                killerData.markDirty();
            }
        }

        String message;
        if (killerPlayer != null && !"quit".equals(causeKey) && !"forfeit".equals(causeKey)) {
            message = msg().get("match.death.killed-by", "%player%", coloredName(match, uuid),
                    "%killer%", coloredName(match, killer), "%health%", Text.hearts(killerPlayer.getHealth()));
        } else {
            message = msg().get("match.death." + causeKey, "%player%", coloredName(match, uuid));
        }
        for (Player viewer : match.getAudience()) {
            viewer.sendMessage(message);
        }

        if (leaving) {
            leaveSingle(match, player);
        } else {
            makeDeadSpectator(match, player);
        }

        if (team.isEliminated()) {
            end(match, match.getOther(team), "eliminated");
        }
    }

    private String coloredName(Match match, UUID uuid) {
        MatchTeam team = match.getTeam(uuid);
        return Text.color((team == null ? "&7" : team.getColor()) + match.getName(uuid));
    }

    private void makeDeadSpectator(Match match, Player player) {
        PlatformAdapter adapter = PlatformAccess.get();
        PlayerState.clear(player);
        player.setGameMode(GameMode.SURVIVAL);
        player.setAllowFlight(true);
        player.setFlying(true);
        for (Player other : getActivePlayers(match)) {
            if (other != player && match.isAlive(other.getUniqueId())) {
                adapter.hidePlayer(plugin, other, player);
            }
        }
        if (player.getLocation().getY() < match.getArena().getVoidY() + 2) {
            Location spectator = match.getArena().getSpectatorLocation();
            if (spectator != null) player.teleport(spectator);
        }
        plugin.getItemManager().give(player, ItemManager.LEAVE_MATCH);
    }

    public void end(Match match, MatchTeam winner, String reason) {
        if (match.getState() == MatchState.ENDING || match.getState() == MatchState.FINISHED) return;
        match.setState(MatchState.ENDING);
        match.setEndedAt(System.currentTimeMillis());
        match.setWinner(winner);

        for (Player player : getActivePlayers(match)) {
            if (!match.isAlive(player.getUniqueId())) continue;
            if (!match.getInventories().containsKey(player.getUniqueId())) {
                match.getInventories().put(player.getUniqueId(), new PostMatchInventory(player, match.getStats(player.getUniqueId()), false));
            }
        }

        updateStats(match);
        handleBets(match);
        if (winner != null) {
            plugin.getRewardManager().reward(match);
        }
        saveRecord(match);
        sendSummary(match, reason);

        int ending = plugin.getConfig().getInt("match.ending.seconds", 15);
        match.setCountdown(Math.max(1, ending));
        PlatformAdapter adapter = PlatformAccess.get();
        boolean rematch = match.getType().isRematchAllowed() && match.isSolo()
                && plugin.getConfig().getBoolean("match.rematch.enabled", true);
        List<Player> active = getActivePlayers(match);
        for (Player player : active) {
            boolean won = winner != null && winner.contains(player.getUniqueId());
            if (winner == null) {
                Text.title(player, msg().plain("match.end.draw-title"), msg().plain("match.end.draw-subtitle"), 5, 50, 15);
            } else if (won) {
                Text.title(player, msg().plain("match.end.victory-title"), msg().plain("match.end.victory-subtitle"), 5, 50, 15);
                Materials.play(player, plugin.getConfig().getString("sounds.victory", "UI_TOAST_CHALLENGE_COMPLETE"), 1f, 1f);
            } else {
                Text.title(player, msg().plain("match.end.defeat-title"),
                        msg().plain("match.end.defeat-subtitle", "%winner%", match.getTeamNames(winner)), 5, 50, 15);
                Materials.play(player, plugin.getConfig().getString("sounds.defeat", "ENTITY_VILLAGER_NO"), 1f, 1f);
            }
            PlayerState.clear(player);
            player.setAllowFlight(true);
            for (Player other : active) {
                adapter.showPlayer(plugin, player, other);
            }
            if (rematch) plugin.getItemManager().give(player, ItemManager.REMATCH);
            plugin.getItemManager().give(player, ItemManager.LEAVE_MATCH);
            if (won) launchFireworks(match, player);
        }
        Bukkit.getPluginManager().callEvent(new MatchEndEvent(match, winner, reason));
        if (active.isEmpty()) {
            finish(match);
        }
    }

    private void updateStats(Match match) {
        MatchTeam winner = match.getWinner();
        int defaultElo = plugin.getPlayerDataManager().getDefaultElo();
        Kit kit = match.getKit();

        if (match.getType().isRanked() && winner != null && match.isSolo()) {
            MatchTeam loser = match.getOther(winner);
            PlayerData winnerData = data(winner.getMembers().iterator().next());
            PlayerData loserData = data(loser.getMembers().iterator().next());
            if (winnerData != null && loserData != null) {
                KitStats winnerKit = winnerData.getKitStats(kit.getName(), defaultElo);
                KitStats loserKit = loserData.getKitStats(kit.getName(), defaultElo);
                int k = plugin.getConfig().getInt("ranked.k-factor", 32);
                int min = plugin.getConfig().getInt("ranked.min-change", 1);
                int max = plugin.getConfig().getInt("ranked.max-change", 50);
                int change = EloCalculator.change(winnerKit.getElo(), loserKit.getElo(), k, min, max);
                int globalChange = EloCalculator.change(winnerData.getElo(), loserData.getElo(), k, min, max);
                winnerKit.setElo(winnerKit.getElo() + change);
                loserKit.setElo(loserKit.getElo() - change);
                winnerData.setElo(winnerData.getElo() + globalChange);
                loserData.setElo(loserData.getElo() - globalChange);
                match.setEloChange(change);
            }
        }

        for (UUID uuid : allMembers(match)) {
            PlayerData data = data(uuid);
            if (data == null) continue;
            KitStats kitStats = data.getKitStats(kit.getName(), defaultElo);
            data.setMatches(data.getMatches() + 1);
            if (winner == null) {
                data.setDraws(data.getDraws() + 1);
            } else if (winner.contains(uuid)) {
                data.setWins(data.getWins() + 1);
                data.setWinstreak(data.getWinstreak() + 1);
                data.setBestWinstreak(Math.max(data.getBestWinstreak(), data.getWinstreak()));
                kitStats.setWins(kitStats.getWins() + 1);
            } else {
                data.setLosses(data.getLosses() + 1);
                data.setWinstreak(0);
                kitStats.setLosses(kitStats.getLosses() + 1);
            }
            data.markDirty();
            plugin.getPlayerDataManager().save(data);
        }
    }

    private PlayerData data(UUID uuid) {
        Player player = Bukkit.getPlayer(uuid);
        if (player != null) return plugin.getPlayerDataManager().get(player);
        return plugin.getPlayerDataManager().getCached(uuid);
    }

    public List<Player> getActivePlayers(Match match) {
        List<Player> list = new ArrayList<>();
        for (Player player : match.getPlayers()) {
            if (byPlayer.get(player.getUniqueId()) == match) list.add(player);
        }
        return list;
    }

    private static List<UUID> allMembers(Match match) {
        List<UUID> list = new ArrayList<>(match.getTeamA().getMembers());
        list.addAll(match.getTeamB().getMembers());
        return list;
    }

    private void handleBets(Match match) {
        if (match.getBet() <= 0 || match.isBetsPaid()) return;
        match.setBetsPaid(true);
        List<UUID> all = allMembers(match);
        MatchTeam winner = match.getWinner();
        if (winner == null) {
            for (UUID uuid : all) {
                plugin.getEconomy().deposit(Bukkit.getOfflinePlayer(uuid), match.getBet());
            }
            broadcast(match, "bets.refunded", "%amount%", plugin.getEconomy().format(match.getBet()));
            return;
        }
        double pot = match.getBet() * all.size();
        double tax = Math.max(0, Math.min(100, plugin.getConfig().getDouble("bets.tax-percent", 0))) / 100.0D;
        double perWinner = pot * (1 - tax) / winner.size();
        for (UUID uuid : winner.getMembers()) {
            plugin.getEconomy().deposit(Bukkit.getOfflinePlayer(uuid), perWinner);
        }
        broadcast(match, "bets.won", "%winner%", match.getTeamNames(winner),
                "%amount%", plugin.getEconomy().format(perWinner));
    }

    private void refundBets(Match match) {
        if (match.getBet() <= 0 || match.isBetsPaid()) return;
        match.setBetsPaid(true);
        for (UUID uuid : allMembers(match)) {
            plugin.getEconomy().deposit(Bukkit.getOfflinePlayer(uuid), match.getBet());
        }
    }

    private void saveRecord(Match match) {
        MatchTeam winner = match.getWinner();
        List<UUID> winners = winner == null ? new ArrayList<UUID>() : new ArrayList<>(winner.getMembers());
        List<UUID> losers = new ArrayList<>();
        String winnerNames = winner == null ? "" : match.getTeamNames(winner);
        String loserNames;
        if (winner == null) {
            losers.addAll(allMembers(match));
            loserNames = match.getTeamNames(match.getTeamA()) + " / " + match.getTeamNames(match.getTeamB());
        } else {
            MatchTeam loser = match.getOther(winner);
            losers.addAll(loser.getMembers());
            loserNames = match.getTeamNames(loser);
        }
        plugin.getDataRepository().saveMatch(new MatchRecord(match.getId(), System.currentTimeMillis(),
                match.getKit().getName(), match.getArena().getName(), match.getType().name(), match.getType().isRanked(),
                winners, losers, winnerNames, loserNames, match.getEloChange(), match.getDurationSeconds()));
    }

    private void sendSummary(Match match, String reason) {
        MatchTeam winner = match.getWinner();
        String duration = Text.formatDuration(match.getDurationSeconds());
        for (Player viewer : match.getAudience()) {
            msg().sendList(viewer, "match.end.header",
                    "%kit%", Text.color(match.getKit().getDisplayName()),
                    "%arena%", Text.color(match.getArena().getDisplayName()),
                    "%duration%", duration,
                    "%type%", msg().plain("types." + match.getType().getKey()));
            if (winner == null) {
                msg().send(viewer, "match.end.draw-line", "%reason%", msg().plain("match.end.reasons." + reason));
            } else {
                viewer.spigot().sendMessage(buildTeamLine(match, winner, "match.end.winner-line"));
                viewer.spigot().sendMessage(buildTeamLine(match, match.getOther(winner), "match.end.loser-line"));
            }
            if (match.getType().isRanked() && match.getEloChange() > 0 && winner != null) {
                MatchTeam loser = match.getOther(winner);
                msg().send(viewer, "match.end.elo-line",
                        "%winner%", match.getTeamNames(winner),
                        "%loser%", match.getTeamNames(loser),
                        "%change%", String.valueOf(match.getEloChange()),
                        "%winner_elo%", String.valueOf(kitElo(winner.getMembers().iterator().next(), match.getKit())),
                        "%loser_elo%", String.valueOf(kitElo(loser.getMembers().iterator().next(), match.getKit())));
            }
            msg().sendList(viewer, "match.end.footer");
        }
    }

    private BaseComponent[] buildTeamLine(Match match, MatchTeam team, String key) {
        List<BaseComponent> parts = new ArrayList<>();
        String label = msg().get(key);
        for (BaseComponent component : TextComponent.fromLegacyText(label)) {
            parts.add(component);
        }
        boolean first = true;
        for (UUID uuid : team.getMembers()) {
            if (!first) {
                for (BaseComponent c : TextComponent.fromLegacyText(Text.color("&7, "))) parts.add(c);
            }
            first = false;
            String name = match.getName(uuid);
            TextComponent component = new TextComponent(TextComponent.fromLegacyText(Text.color(team.getColor() + name)));
            component.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/duel inventory " + match.getId() + " " + name));
            parts.add(component);
        }
        return parts.toArray(new BaseComponent[0]);
    }

    private void launchFireworks(final Match match, final Player player) {
        if (!plugin.getConfig().getBoolean("match.ending.fireworks.enabled", true)) return;
        final int amount = Math.max(1, plugin.getConfig().getInt("match.ending.fireworks.amount", 4));
        final long interval = Math.max(5, plugin.getConfig().getInt("match.ending.fireworks.interval", 15));
        final Color[] colors = {Color.AQUA, Color.LIME, Color.ORANGE, Color.FUCHSIA, Color.YELLOW, Color.RED, Color.BLUE, Color.WHITE};
        final FireworkEffect.Type[] types = {FireworkEffect.Type.BALL_LARGE, FireworkEffect.Type.STAR, FireworkEffect.Type.BURST, FireworkEffect.Type.BALL};
        new BukkitRunnable() {
            private int wave;

            @Override
            public void run() {
                if (!player.isOnline() || match.getState() != MatchState.ENDING || byPlayer.get(player.getUniqueId()) != match) {
                    cancel();
                    return;
                }
                ThreadLocalRandom random = ThreadLocalRandom.current();
                double offset = random.nextDouble(Math.PI * 2);
                double radius = 2.5 + (wave % 3) * 1.2;
                for (int i = 0; i < amount; i++) {
                    double angle = offset + Math.PI * 2 * i / amount;
                    Location location = player.getLocation().clone().add(Math.cos(angle) * radius, 0.3, Math.sin(angle) * radius);
                    spawnFirework(location, FireworkEffect.builder()
                            .with(types[(wave + i) % types.length])
                            .withColor(colors[random.nextInt(colors.length)], colors[random.nextInt(colors.length)])
                            .withFade(Color.WHITE).flicker(random.nextBoolean()).trail(true).build(),
                            null, 1 + random.nextInt(2));
                }
                if (wave % 4 == 3) {
                    spawnFirework(player.getLocation().clone().add(0, 1, 0),
                            FireworkEffect.builder().with(FireworkEffect.Type.BALL_LARGE)
                                    .withColor(Color.YELLOW, Color.ORANGE).withFade(Color.WHITE).flicker(true).trail(true).build(),
                            FireworkEffect.builder().with(FireworkEffect.Type.STAR)
                                    .withColor(Color.WHITE).withFade(Color.YELLOW).flicker(true).build(), 2);
                }
                wave++;
            }
        }.runTaskTimer(plugin, 0L, interval);
    }

    private void spawnFirework(Location location, FireworkEffect effect, FireworkEffect extra, int power) {
        Firework firework = location.getWorld().spawn(location, Firework.class);
        FireworkMeta meta = firework.getFireworkMeta();
        meta.addEffect(effect);
        if (extra != null) meta.addEffect(extra);
        meta.setPower(power);
        firework.setFireworkMeta(meta);
    }

    private void broadcast(Match match, String key, String... placeholders) {
        for (Player player : match.getAudience()) {
            msg().send(player, key, placeholders);
        }
    }

    private void sendAll(List<Player> players, String key, String... placeholders) {
        for (Player player : players) {
            msg().send(player, key, placeholders);
        }
    }

    public void finish(Match match) {
        finish(match, false);
    }

    private void finish(Match match, boolean shutdown) {
        if (match.getState() == MatchState.FINISHED) return;
        match.setState(MatchState.FINISHED);
        match.setTask(null);
        if (plugin.getReplayManager() != null) plugin.getReplayManager().stopRecording(match);

        for (UUID spectator : new ArrayList<>(match.getSpectators())) {
            Player player = Bukkit.getPlayer(spectator);
            if (player != null) plugin.getSpectateManager().stop(player, true);
        }
        match.getSpectators().clear();

        List<Player> players = getActivePlayers(match);
        boolean rematch = !shutdown && match.getRematchVotes().size() >= 2 && players.size() == 2;
        for (Player player : players) {
            restorePlayer(match, player);
        }

        recentInventories.put(match.getId(), new HashMap<>(match.getInventories()));
        recentInventoryTimes.put(match.getId(), System.currentTimeMillis());
        cleanupInventories();

        Arena arena = match.getArena();
        arena.setMatch(null);
        matches.remove(match.getId());
        plugin.getRegenService().regenerate(arena, () -> {
            if (!shutdown) plugin.getQueueManager().tryMatchAll();
        }, shutdown);

        if (rematch) {
            startRematch(match, players);
        }
    }

    private void restorePlayer(Match match, Player player) {
        byPlayer.remove(player.getUniqueId());
        PlatformAdapter adapter = PlatformAccess.get();
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online != player && !plugin.getSpectateManager().isSpectating(online)) {
                adapter.showPlayer(plugin, player, online);
                adapter.showPlayer(plugin, online, player);
            }
        }
        player.setFallDistance(0);
        Location lobby = plugin.getLobbyManager().getLobby(match.getArena(), null);
        Location target = plugin.getLobbyManager().isReturnToPrevious() ? null : lobby;
        if (!plugin.getPlayerStateManager().restore(player, target) && lobby != null) {
            player.teleport(lobby);
        }
        plugin.getScoreboardManager().refresh(player);
        plugin.getLobbyItemManager().give(player);
    }

    public void leave(Player player) {
        Match match = getMatch(player);
        if (match == null) return;
        if (match.isAlive(player.getUniqueId()) && (match.getState() == MatchState.RUNNING || match.getState() == MatchState.STARTING)) {
            eliminate(match, player, match.getLastDamager(player.getUniqueId()), "forfeit", true);
        } else {
            leaveSingle(match, player);
        }
    }

    public void handleQuit(Player player) {
        Match match = getMatch(player);
        if (match == null) return;
        if (match.isAlive(player.getUniqueId()) && (match.getState() == MatchState.RUNNING || match.getState() == MatchState.STARTING)) {
            eliminate(match, player, match.getLastDamager(player.getUniqueId()), "quit", true);
        } else {
            leaveSingle(match, player);
        }
    }

    private void leaveSingle(Match match, Player player) {
        if (byPlayer.get(player.getUniqueId()) != match) return;
        match.getRematchVotes().remove(player.getUniqueId());
        restorePlayer(match, player);
        boolean anyoneLeft = !getActivePlayers(match).isEmpty();
        if (!anyoneLeft && match.getState() == MatchState.ENDING) {
            finish(match);
        }
    }

    public void voteRematch(Player player) {
        Match match = getMatch(player);
        if (match == null || match.getState() != MatchState.ENDING || !match.getType().isRematchAllowed() || !match.isSolo()) {
            return;
        }
        UUID opponentId = match.getOpponent(player.getUniqueId());
        Player opponent = opponentId == null ? null : Bukkit.getPlayer(opponentId);
        if (opponent == null || getMatch(opponent) != match) {
            msg().send(player, "match.rematch.opponent-left");
            return;
        }
        if (!match.getRematchVotes().add(player.getUniqueId())) {
            msg().send(player, "match.rematch.already-voted");
            return;
        }
        if (match.getRematchVotes().size() >= 2) {
            finish(match);
            return;
        }
        msg().send(player, "match.rematch.sent", "%player%", opponent.getName());
        msg().send(opponent, "match.rematch.received", "%player%", player.getName());
    }

    private void startRematch(Match previous, List<Player> players) {
        if (players.size() != 2) return;
        Player a = players.get(0);
        Player b = players.get(1);
        if (!a.isOnline() || !b.isOnline()) return;
        MatchType type = previous.getType();
        if (type == MatchType.RANKED && !plugin.getConfig().getBoolean("match.rematch.ranked-stays-ranked", false)) {
            type = MatchType.UNRANKED;
        }
        Arena arena = plugin.getConfig().getBoolean("match.rematch.same-arena", false) ? previous.getArena() : null;
        final MatchType finalType = type;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (a.isOnline() && b.isOnline()) {
                start(finalType, previous.getKit(), arena, Collections.singletonList(a), Collections.singletonList(b), 0);
            }
        }, arena == null ? 2L : 20L);
    }

    public void forceEnd(Match match) {
        if (match.getState() == MatchState.STARTING || match.getState() == MatchState.RUNNING) {
            refundBets(match);
            match.setBetsPaid(true);
            end(match, null, "forced");
        }
        finish(match);
    }

    public void shutdown() {
        for (Match match : new ArrayList<>(matches.values())) {
            refundBets(match);
            if (match.getState() == MatchState.STARTING || match.getState() == MatchState.RUNNING) {
                match.setState(MatchState.ENDING);
            }
            finish(match, true);
        }
        matches.clear();
        byPlayer.clear();
    }

    private void cleanupInventories() {
        long expiry = System.currentTimeMillis() - plugin.getConfig().getLong("match.inventory-view-minutes", 5) * 60000L;
        Iterator<Map.Entry<String, Long>> iterator = recentInventoryTimes.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, Long> entry = iterator.next();
            if (entry.getValue() < expiry) {
                recentInventories.remove(entry.getKey());
                iterator.remove();
            }
        }
    }

    public static final String[] POTION_TYPES = {"POTION", "SPLASH_POTION", "LINGERING_POTION"};

    public static boolean isTotem(ItemStack item) {
        return item != null && XMaterial.TOTEM_OF_UNDYING.isSupported() && XMaterial.TOTEM_OF_UNDYING.isSimilar(item);
    }
}

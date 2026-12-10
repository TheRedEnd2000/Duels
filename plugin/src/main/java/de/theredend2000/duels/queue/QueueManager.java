package de.theredend2000.duels.queue;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.kit.Kit;
import de.theredend2000.duels.managers.ItemManager;
import de.theredend2000.duels.managers.MessageManager;
import de.theredend2000.duels.match.Match;
import de.theredend2000.duels.match.MatchType;
import de.theredend2000.duels.party.Party;
import de.theredend2000.duels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class QueueManager {
    private final Main plugin;
    private final Map<String, Queue> queues = new HashMap<>();
    private final Map<UUID, Queue> byPlayer = new HashMap<>();
    private BukkitTask task;

    public QueueManager(Main plugin) {
        this.plugin = plugin;
    }

    private MessageManager msg() {
        return plugin.getMessageManager();
    }

    public void start() {
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public void stop() {
        if (task != null) task.cancel();
        for (UUID uuid : new ArrayList<>(byPlayer.keySet())) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) leave(player, true);
        }
        queues.clear();
        byPlayer.clear();
    }

    public Queue getQueue(Kit kit, MatchType type) {
        String key = Queue.key(kit, type);
        Queue queue = queues.get(key);
        if (queue == null) {
            queue = new Queue(kit, type, type == MatchType.PARTY_QUEUE ? getPartyQueueSize() : 1);
            queues.put(key, queue);
        }
        return queue;
    }

    public Queue getQueue(Player player) {
        return byPlayer.get(player.getUniqueId());
    }

    public boolean isQueued(Player player) {
        return byPlayer.containsKey(player.getUniqueId());
    }

    public int countQueued(Kit kit, MatchType type) {
        Queue queue = queues.get(Queue.key(kit, type));
        return queue == null ? 0 : queue.countPlayers();
    }

    public int countAllQueued() {
        return byPlayer.size();
    }

    public int getPartyQueueSize() {
        return Math.max(2, plugin.getConfig().getInt("party.queue-team-size", 2));
    }

    public void join(Player player, Kit kit, MatchType type) {
        if (plugin.isDisabledWorld(player.getWorld())) {
            msg().send(player, "general.disabled-world");
            return;
        }
        if (plugin.getMatchManager().isBusy(player)) {
            msg().send(player, "general.busy");
            return;
        }
        Queue current = getQueue(player);
        if (current != null) {
            boolean same = current.getKit() == kit && current.getType() == type;
            leave(player, false);
            if (same) return;
        }
        if (kit == null || !kit.isEnabled()) {
            msg().send(player, "queue.kit-unavailable");
            return;
        }
        if (!kit.canUse(player)) {
            msg().send(player, "general.no-permission");
            return;
        }
        if (!plugin.getArenaManager().hasReadyArena(kit)) {
            msg().send(player, "queue.no-arena", "%kit%", Text.color(kit.getDisplayName()));
            return;
        }
        if (type == MatchType.RANKED) {
            if (!kit.isRanked()) {
                msg().send(player, "queue.not-ranked");
                return;
            }
            if (!player.hasPermission("duels.queue.ranked")) {
                msg().send(player, "general.no-permission");
                return;
            }
            int required = plugin.getConfig().getInt("ranked.required-unranked-wins", 0);
            if (required > 0 && plugin.getPlayerDataManager().get(player).getWins() < required) {
                msg().send(player, "queue.ranked-locked", "%wins%", String.valueOf(required));
                return;
            }
        } else if (!kit.isUnranked()) {
            msg().send(player, "queue.not-unranked");
            return;
        }

        Party party = plugin.getPartyManager().getParty(player);
        List<UUID> members;
        if (type == MatchType.PARTY_QUEUE) {
            if (party == null) {
                msg().send(player, "party.not-in-party");
                return;
            }
            if (!party.isLeader(player.getUniqueId())) {
                msg().send(player, "party.only-leader");
                return;
            }
            if (party.size() != getPartyQueueSize()) {
                msg().send(player, "queue.party-size", "%size%", String.valueOf(getPartyQueueSize()));
                return;
            }
            for (Player member : party.getOnlineMembers()) {
                if (plugin.getMatchManager().isBusy(member) || isQueued(member)) {
                    msg().send(player, "party.member-busy", "%player%", member.getName());
                    return;
                }
            }
            members = new ArrayList<>(party.getMembers());
        } else {
            if (party != null && !plugin.getConfig().getBoolean("party.allow-solo-queue", false)) {
                msg().send(player, "queue.leave-party-first");
                return;
            }
            members = Collections.singletonList(player.getUniqueId());
        }

        int elo = type == MatchType.RANKED
                ? plugin.getPlayerDataManager().get(player).getKitStats(kit.getName(), plugin.getPlayerDataManager().getDefaultElo()).getElo()
                : 0;
        Queue queue = getQueue(kit, type);
        QueueEntry entry = new QueueEntry(player.getUniqueId(), members, elo);
        queue.getEntries().add(entry);
        for (Player member : entry.getOnlinePlayers()) {
            byPlayer.put(member.getUniqueId(), queue);
            msg().send(member, "queue.joined", "%kit%", Text.color(kit.getDisplayName()),
                    "%type%", msg().plain("types." + type.getKey()));
            /*if (plugin.getConfig().getBoolean("queue.give-leave-item", true)) {
                plugin.getItemManager().give(member, ItemManager.QUEUE_LEAVE);
            }*/ //Maybe think about this again can be put into chests and should not be obtainable (is it worth it)
            plugin.getScoreboardManager().refresh(member);
        }
        tryMatch(queue);
    }

    public void leave(Player player, boolean silent) {
        Queue queue = byPlayer.get(player.getUniqueId());
        if (queue == null) return;
        QueueEntry entry = queue.find(player.getUniqueId());
        if (entry != null) {
            queue.getEntries().remove(entry);
            for (UUID uuid : entry.getMembers()) {
                byPlayer.remove(uuid);
                Player member = Bukkit.getPlayer(uuid);
                if (member == null) continue;
                removeLeaveItem(member);
                if (!silent) {
                    msg().send(member, "queue.left", "%kit%", Text.color(queue.getKit().getDisplayName()));
                }
                plugin.getScoreboardManager().refresh(member);
            }
        } else {
            byPlayer.remove(player.getUniqueId());
            removeLeaveItem(player);
        }
    }

    private void removeLeaveItem(Player player) {
        ItemStack[] contents = player.getInventory().getContents();
        for (int i = 0; i < contents.length; i++) {
            if (plugin.getItemManager().matches(contents[i], ItemManager.QUEUE_LEAVE)) {
                player.getInventory().setItem(i, null);
            }
        }
    }

    public void clearKit(Kit kit) {
        for (MatchType type : MatchType.values()) {
            Queue queue = queues.remove(Queue.key(kit, type));
            if (queue == null) continue;
            for (QueueEntry entry : queue.snapshot()) {
                for (Player player : entry.getOnlinePlayers()) {
                    byPlayer.remove(player.getUniqueId());
                    removeLeaveItem(player);
                    msg().send(player, "queue.kit-unavailable");
                }
            }
        }
    }

    private void tick() {
        for (Queue queue : new ArrayList<>(queues.values())) {
            tryMatch(queue);
        }
        if (!plugin.getConfig().getBoolean("queue.action-bar", true)) return;
        for (Map.Entry<UUID, Queue> entry : byPlayer.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            Queue queue = entry.getValue();
            QueueEntry queueEntry = queue.find(entry.getKey());
            if (player == null || queueEntry == null) continue;
            String key = queue.getType() == MatchType.RANKED ? "queue.action-bar-ranked" : "queue.action-bar";
            Text.actionBar(player, msg().plain(key,
                    "%kit%", Text.color(queue.getKit().getDisplayName()),
                    "%time%", Text.formatDuration(queueEntry.getWaitingSeconds()),
                    "%range%", String.valueOf(getRange(queueEntry)),
                    "%elo%", String.valueOf(queueEntry.getElo()),
                    "%players%", String.valueOf(queue.countPlayers())));
        }
    }

    public void tryMatchAll() {
        for (Queue queue : new ArrayList<>(queues.values())) {
            tryMatch(queue);
        }
    }

    public int getRange(QueueEntry entry) {
        int base = plugin.getConfig().getInt("ranked.elo-range.start", 100);
        int growth = plugin.getConfig().getInt("ranked.elo-range.increase", 50);
        int interval = Math.max(1, plugin.getConfig().getInt("ranked.elo-range.every-seconds", 5));
        int max = plugin.getConfig().getInt("ranked.elo-range.max", 1000);
        return (int) Math.min(max, base + growth * (entry.getWaitingSeconds() / interval));
    }

    private void tryMatch(Queue queue) {
        List<QueueEntry> entries = queue.getEntries();
        for (QueueEntry entry : new ArrayList<>(entries)) {
            if (!entry.isComplete()) {
                entries.remove(entry);
                for (UUID uuid : entry.getMembers()) {
                    byPlayer.remove(uuid);
                    Player member = Bukkit.getPlayer(uuid);
                    if (member != null) {
                        removeLeaveItem(member);
                        msg().send(member, "queue.member-left");
                    }
                }
            }
        }
        while (entries.size() >= 2) {
            QueueEntry[] pair = queue.getType() == MatchType.RANKED ? findRankedPair(entries) : new QueueEntry[]{entries.get(0), entries.get(1)};
            if (pair == null) return;
            if (plugin.getArenaManager().countAvailable(queue.getKit()) == 0) {
                for (QueueEntry entry : pair) {
                    if (!entry.isNoArenaNotified()) {
                        entry.setNoArenaNotified(true);
                        for (Player player : entry.getOnlinePlayers()) msg().send(player, "queue.waiting-for-arena");
                    }
                }
                return;
            }
            entries.remove(pair[0]);
            entries.remove(pair[1]);
            for (QueueEntry entry : pair) {
                for (UUID uuid : entry.getMembers()) {
                    byPlayer.remove(uuid);
                }
            }
            List<Player> teamA = pair[0].getOnlinePlayers();
            List<Player> teamB = pair[1].getOnlinePlayers();
            for (Player player : teamA) {
                removeLeaveItem(player);
                msg().send(player, "queue.found", "%opponent%", names(teamB));
            }
            for (Player player : teamB) {
                removeLeaveItem(player);
                msg().send(player, "queue.found", "%opponent%", names(teamA));
            }
            Match match = plugin.getMatchManager().start(queue.getType(), queue.getKit(), null, teamA, teamB, 0);
            if (match == null) {
                for (Player player : teamA) plugin.getScoreboardManager().refresh(player);
                for (Player player : teamB) plugin.getScoreboardManager().refresh(player);
            }
        }
    }

    private QueueEntry[] findRankedPair(List<QueueEntry> entries) {
        QueueEntry[] best = null;
        int bestDiff = Integer.MAX_VALUE;
        for (int i = 0; i < entries.size(); i++) {
            QueueEntry a = entries.get(i);
            for (int j = i + 1; j < entries.size(); j++) {
                QueueEntry b = entries.get(j);
                int diff = Math.abs(a.getElo() - b.getElo());
                if (diff <= Math.min(getRange(a), getRange(b)) && diff < bestDiff) {
                    bestDiff = diff;
                    best = new QueueEntry[]{a, b};
                }
            }
        }
        return best;
    }

    private static String names(List<Player> players) {
        StringBuilder sb = new StringBuilder();
        for (Player player : players) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(player.getName());
        }
        return sb.toString();
    }
}

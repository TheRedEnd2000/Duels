package de.theredend2000.duels.listeners;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.arena.Arena;
import de.theredend2000.duels.arena.ArenaState;
import de.theredend2000.duels.arena.Cuboid;
import de.theredend2000.duels.arena.regen.BlockTracker;
import de.theredend2000.duels.kit.KitRule;
import de.theredend2000.duels.match.Match;
import de.theredend2000.duels.match.MatchState;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockFormEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockMultiPlaceEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.block.BlockSpreadEvent;
import org.bukkit.event.block.LeavesDecayEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.player.PlayerBucketEmptyEvent;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.vehicle.VehicleCreateEvent;

import java.util.Iterator;
import java.util.List;

public class ArenaListener implements Listener {
    private final Main plugin;

    public ArenaListener(Main plugin) {
        this.plugin = plugin;
    }

    private Arena activeArena(Block block) {
        return plugin.getArenaManager().getActiveArenaAt(block.getLocation());
    }

    private static void record(Arena arena, Block block) {
        BlockTracker tracker = arena == null ? null : arena.getTracker();
        if (tracker != null) tracker.record(block);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        Player player = event.getPlayer();
        if (plugin.getSpectateManager().isSpectating(player) || plugin.getKitEditorManager().isEditing(player)) {
            event.setCancelled(true);
            return;
        }
        Match match = plugin.getMatchManager().getMatch(player);
        if (match == null) return;
        Cuboid region = match.getArena().getRegion();
        if (match.getState() != MatchState.RUNNING || !match.isAlive(player.getUniqueId())
                || !match.getKit().is(KitRule.BUILD) || region == null) {
            event.setCancelled(true);
            return;
        }
        if (!region.contains(event.getBlockPlaced())) {
            event.setCancelled(true);
            plugin.getMessageManager().send(player, "match.build-outside");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlaceMonitor(BlockPlaceEvent event) {
        Arena arena = activeArena(event.getBlockPlaced());
        if (arena == null || arena.getTracker() == null) return;
        BlockTracker tracker = arena.getTracker();
        if (event instanceof BlockMultiPlaceEvent) {
            for (BlockState state : ((BlockMultiPlaceEvent) event).getReplacedBlockStates()) {
                tracker.record(state);
                tracker.markPlaced(state.getBlock());
            }
        } else {
            tracker.record(event.getBlockReplacedState());
        }
        tracker.markPlaced(event.getBlockPlaced());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (plugin.getSpectateManager().isSpectating(player) || plugin.getKitEditorManager().isEditing(player)) {
            event.setCancelled(true);
            return;
        }
        Match match = plugin.getMatchManager().getMatch(player);
        if (match == null) return;
        Arena arena = match.getArena();
        Cuboid region = arena.getRegion();
        BlockTracker tracker = arena.getTracker();
        if (match.getState() != MatchState.RUNNING || !match.isAlive(player.getUniqueId())
                || !match.getKit().is(KitRule.BUILD) || region == null || tracker == null
                || !region.contains(event.getBlock())) {
            event.setCancelled(true);
            return;
        }
        if (!match.getKit().is(KitRule.BREAK_ALL_BLOCKS) && !tracker.isPlaced(event.getBlock())) {
            event.setCancelled(true);
            plugin.getMessageManager().send(player, "match.break-only-placed");
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreakMonitor(BlockBreakEvent event) {
        Arena arena = activeArena(event.getBlock());
        if (arena == null || arena.getTracker() == null) return;
        arena.getTracker().record(event.getBlock());
        arena.getTracker().unmarkPlaced(event.getBlock());
        record(arena, event.getBlock().getRelative(0, 1, 0));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketEmpty(PlayerBucketEmptyEvent event) {
        Block target = event.getBlockClicked().getRelative(event.getBlockFace());
        Match match = plugin.getMatchManager().getMatch(event.getPlayer());
        if (plugin.getSpectateManager().isSpectating(event.getPlayer())) {
            event.setCancelled(true);
            return;
        }
        if (match != null) {
            Cuboid region = match.getArena().getRegion();
            if (match.getState() != MatchState.RUNNING || !match.getKit().is(KitRule.BUILD) || region == null || !region.contains(target)) {
                event.setCancelled(true);
                return;
            }
        }
        Arena arena = activeArena(target);
        if (arena != null && arena.getTracker() != null) {
            arena.getTracker().record(target);
            arena.getTracker().markPlaced(target);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBucketFill(PlayerBucketFillEvent event) {
        Block target = event.getBlockClicked();
        Match match = plugin.getMatchManager().getMatch(event.getPlayer());
        if (plugin.getSpectateManager().isSpectating(event.getPlayer())) {
            event.setCancelled(true);
            return;
        }
        if (match != null) {
            Cuboid region = match.getArena().getRegion();
            if (match.getState() != MatchState.RUNNING || !match.getKit().is(KitRule.BUILD) || region == null || !region.contains(target)) {
                event.setCancelled(true);
                return;
            }
        }
        record(activeArena(target), target);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFlow(BlockFromToEvent event) {
        Arena from = plugin.getArenaManager().getActiveArenaAt(event.getBlock().getLocation());
        Arena to = activeArena(event.getToBlock());
        if (from != null && from.getState() == ArenaState.RESETTING || to != null && to.getState() == ArenaState.RESETTING) {
            event.setCancelled(true);
            return;
        }
        if (from != null && to == null) {
            event.setCancelled(true);
            return;
        }
        record(to, event.getToBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        record(activeArena(event.getBlock()), event.getBlock());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onIgnite(BlockIgniteEvent event) {
        Arena arena = activeArena(event.getBlock());
        if (arena == null) return;
        if (arena.getState() == ArenaState.RESETTING) {
            event.setCancelled(true);
            return;
        }
        record(arena, event.getBlock());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpread(BlockSpreadEvent event) {
        Arena arena = activeArena(event.getBlock());
        if (arena == null) return;
        if (arena.getState() == ArenaState.RESETTING) {
            event.setCancelled(true);
            return;
        }
        record(arena, event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFade(BlockFadeEvent event) {
        record(activeArena(event.getBlock()), event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onForm(BlockFormEvent event) {
        record(activeArena(event.getBlock()), event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDecay(LeavesDecayEvent event) {
        record(activeArena(event.getBlock()), event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEntityChangeBlock(EntityChangeBlockEvent event) {
        record(activeArena(event.getBlock()), event.getBlock());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        Arena arena = activeArena(event.getBlock());
        if (arena == null) return;
        record(arena, event.getBlock());
        record(arena, event.getBlock().getRelative(event.getDirection()));
        for (Block block : event.getBlocks()) {
            record(arena, block);
            record(arena, block.getRelative(event.getDirection()));
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        Arena arena = activeArena(event.getBlock());
        if (arena == null) return;
        record(arena, event.getBlock());
        record(arena, event.getBlock().getRelative(event.getDirection().getOppositeFace()));
        for (Block block : event.getBlocks()) {
            record(arena, block);
            record(arena, block.getRelative(event.getDirection()));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        handleExplosion(event.getLocation().getBlock(), event.blockList());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        handleExplosion(event.getBlock(), event.blockList());
    }

    private void handleExplosion(Block origin, List<Block> blocks) {
        Arena arena = activeArena(origin);
        if (arena == null) {
            Iterator<Block> iterator = blocks.iterator();
            while (iterator.hasNext()) {
                Arena inside = plugin.getArenaManager().getArenaAt(iterator.next().getLocation());
                if (inside != null) iterator.remove();
            }
            return;
        }
        BlockTracker tracker = arena.getTracker();
        Match match = arena.getMatch();
        boolean breakAll = match != null && match.getKit().is(KitRule.BUILD) && match.getKit().is(KitRule.BREAK_ALL_BLOCKS);
        Cuboid region = arena.getRegion();
        Iterator<Block> iterator = blocks.iterator();
        while (iterator.hasNext()) {
            Block block = iterator.next();
            if (tracker == null || region == null || !region.contains(block) || (!breakAll && !tracker.isPlaced(block))) {
                iterator.remove();
                continue;
            }
            tracker.record(block);
            tracker.unmarkPlaced(block);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        String reason = event.getSpawnReason().name();
        if (!reason.equals("SPAWNER_EGG") && !reason.equals("DISPENSE_EGG") && !reason.equals("BUILD_IRONGOLEM")
                && !reason.equals("BUILD_SNOWMAN") && !reason.equals("BUILD_WITHER") && !reason.equals("EGG")) {
            return;
        }
        Arena arena = plugin.getArenaManager().getActiveArenaAt(event.getLocation());
        if (arena != null && arena.getTracker() != null) arena.getTracker().trackEntity(event.getEntity());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onVehicle(VehicleCreateEvent event) {
        Arena arena = plugin.getArenaManager().getActiveArenaAt(event.getVehicle().getLocation());
        if (arena != null && arena.getTracker() != null) arena.getTracker().trackEntity(event.getVehicle());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHanging(HangingPlaceEvent event) {
        Arena arena = plugin.getArenaManager().getActiveArenaAt(event.getEntity().getLocation());
        if (arena != null && arena.getTracker() != null) arena.getTracker().trackEntity(event.getEntity());
    }
}

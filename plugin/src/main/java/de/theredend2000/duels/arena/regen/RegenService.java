package de.theredend2000.duels.arena.regen;

import de.theredend2000.duels.Main;
import de.theredend2000.duels.arena.Arena;
import de.theredend2000.duels.arena.ArenaState;
import de.theredend2000.duels.arena.Cuboid;
import de.theredend2000.duels.util.Text;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ExperienceOrb;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;

public class RegenService {
    private interface Job {
        boolean step(long deadlineNanos);

        void finish();
    }

    private final Main plugin;
    private final Deque<Job> jobs = new ArrayDeque<>();
    private BukkitTask task;

    public RegenService(Main plugin) {
        this.plugin = plugin;
    }

    public void start() {
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    public void stop() {
        if (task != null) task.cancel();
        while (!jobs.isEmpty()) {
            Job job = jobs.peek();
            while (!job.step(Long.MAX_VALUE)) {
            }
            jobs.poll();
            job.finish();
        }
    }

    private void tick() {
        if (jobs.isEmpty()) return;
        long budget = Math.max(1L, plugin.getConfig().getLong("regeneration.max-ms-per-tick", 15L)) * 1_000_000L;
        long deadline = System.nanoTime() + budget;
        while (!jobs.isEmpty() && System.nanoTime() < deadline) {
            Job job = jobs.peek();
            boolean done;
            try {
                done = job.step(deadline);
            } catch (Throwable t) {
                plugin.getLogger().log(Level.SEVERE, "Arena regeneration job failed", t);
                done = true;
            }
            if (done) {
                jobs.poll();
                job.finish();
            }
        }
    }

    public boolean isBusy(Arena arena) {
        return arena.getState() == ArenaState.RESETTING;
    }

    public void regenerate(final Arena arena, final Runnable done, boolean immediately) {
        BlockTracker tracker = arena.getTracker();
        arena.setTracker(null);
        cleanupEntities(arena, tracker);
        if (tracker == null || tracker.size() == 0) {
            arena.setState(ArenaState.FREE);
            if (done != null) done.run();
            return;
        }
        arena.setState(ArenaState.RESETTING);
        final List<BlockState> states = tracker.drainOrdered();

        Job restore = new Job() {
            final Iterator<BlockState> iterator = states.iterator();

            @Override
            public boolean step(long deadline) {
                int count = 0;
                while (iterator.hasNext()) {
                    BlockState state = iterator.next();
                    state.update(true, false);
                    if ((++count & 63) == 0 && System.nanoTime() > deadline) return !iterator.hasNext();
                }
                return true;
            }

            @Override
            public void finish() {
                arena.setState(ArenaState.FREE);
                if (done != null) done.run();
            }
        };

        if (immediately) {
            while (!restore.step(Long.MAX_VALUE)) {
            }
            restore.finish();
        } else {
            jobs.add(restore);
        }
    }

    private void cleanupEntities(Arena arena, BlockTracker tracker) {
        Cuboid region = arena.getRegion();
        if (tracker != null) {
            for (UUID uuid : tracker.getEntities()) {
                Entity entity = findEntity(region, uuid);
                if (entity != null && !(entity instanceof Player)) entity.remove();
            }
        }
        if (region == null) return;
        World world = Bukkit.getWorld(region.getWorld());
        if (world == null) return;
        for (int cx = region.getMinX() >> 4; cx <= region.getMaxX() >> 4; cx++) {
            for (int cz = region.getMinZ() >> 4; cz <= region.getMaxZ() >> 4; cz++) {
                if (!world.isChunkLoaded(cx, cz)) continue;
                for (Entity entity : world.getChunkAt(cx, cz).getEntities()) {
                    if (!region.contains(entity.getLocation())) continue;
                    if (entity instanceof Item || entity instanceof Projectile || entity instanceof ExperienceOrb
                            || entity instanceof TNTPrimed || entity instanceof FallingBlock) {
                        entity.remove();
                    }
                }
            }
        }
    }

    private Entity findEntity(Cuboid region, UUID uuid) {
        if (region == null) return null;
        World world = Bukkit.getWorld(region.getWorld());
        if (world == null) return null;
        for (Entity entity : world.getEntities()) {
            if (entity.getUniqueId().equals(uuid)) return entity;
        }
        return null;
    }

    public String describeQueue() {
        return Text.color("&7Jobs: &e" + jobs.size());
    }
}

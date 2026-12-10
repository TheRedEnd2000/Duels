package de.theredend2000.duels.arena.regen;

import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Entity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class BlockTracker {
    private final Map<Long, BlockState> originals = new LinkedHashMap<>();
    private final Set<Long> placed = new HashSet<>();
    private final Set<UUID> entities = new HashSet<>();
    private java.util.function.Consumer<Block> watcher;

    public void setWatcher(java.util.function.Consumer<Block> watcher) {
        this.watcher = watcher;
    }

    public static long key(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) ((y + 2048) & 0xFFF) << 26) | (long) (z & 0x3FFFFFF);
    }

    public static long key(Block block) {
        return key(block.getX(), block.getY(), block.getZ());
    }

    public void record(Block block) {
        if (watcher != null) watcher.accept(block);
        long key = key(block);
        if (!originals.containsKey(key)) {
            originals.put(key, block.getState());
        }
    }

    public void record(BlockState original) {
        if (watcher != null) watcher.accept(original.getBlock());
        long key = key(original.getX(), original.getY(), original.getZ());
        if (!originals.containsKey(key)) {
            originals.put(key, original);
        }
    }

    public void markPlaced(Block block) {
        placed.add(key(block));
    }

    public void unmarkPlaced(Block block) {
        placed.remove(key(block));
    }

    public boolean isPlaced(Block block) {
        return placed.contains(key(block));
    }

    public void trackEntity(Entity entity) {
        entities.add(entity.getUniqueId());
    }

    public Set<UUID> getEntities() {
        return entities;
    }

    public int size() {
        return originals.size();
    }

    public List<BlockState> drainOrdered() {
        List<BlockState> solid = new ArrayList<>();
        List<BlockState> other = new ArrayList<>();
        for (BlockState state : originals.values()) {
            if (state.getType().isSolid()) {
                solid.add(state);
            } else {
                other.add(state);
            }
        }
        originals.clear();
        placed.clear();
        solid.addAll(other);
        return solid;
    }
}

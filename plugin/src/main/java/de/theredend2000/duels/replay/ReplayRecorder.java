package de.theredend2000.duels.replay;

import de.theredend2000.duels.match.Match;
import de.theredend2000.duels.platform.PlatformAccess;
import de.theredend2000.duels.platform.PlatformAdapter;
import de.theredend2000.duels.util.ItemSerializer;
import de.theredend2000.duels.util.Materials;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class ReplayRecorder {
    private static final int EQUIPMENT_CHECK_TICKS = 4;

    private final Match match;
    private final ReplayFile header = new ReplayFile();
    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream(64 * 1024);
    private final DataOutputStream out = new DataOutputStream(bytes);
    private final Map<UUID, Integer> indexes = new HashMap<>();
    private final Map<Integer, double[]> lastMove = new HashMap<>();
    private final Map<Integer, Boolean> lastSneak = new HashMap<>();
    private final Map<Integer, float[]> lastHealth = new HashMap<>();
    private final Map<Integer, String[]> lastEquipment = new HashMap<>();
    private final Set<Integer> eliminated = new LinkedHashSet<>();
    private final Map<Long, Block> dirtyBlocks = new LinkedHashMap<>();
    private final Map<Long, String> lastBlocks = new HashMap<>();
    private final Map<Integer, Entity> projectiles = new LinkedHashMap<>();
    private final int maxTicks;
    private int tick;
    private boolean stopped;
    private boolean failed;

    public ReplayRecorder(Match match, ReplayRenderer renderer, int maxTicks) {
        this.match = match;
        this.maxTicks = maxTicks;
        header.id = match.getId();
        header.kit = match.getKit().getName();
        header.arena = match.getArena().getName();
        header.matchType = match.getType().name();
        header.startedAt = System.currentTimeMillis();
        Location spawn = match.getArena().getSpawnA() == null ? null : match.getArena().getSpawnA().toLocation();
        header.world = spawn == null || spawn.getWorld() == null ? "" : spawn.getWorld().getName();
        int index = 0;
        for (Player player : match.getPlayers()) {
            String[] textures = renderer.getTextures(player);
            int team = match.getTeamA().contains(player.getUniqueId()) ? 0 : 1;
            header.participants.add(new ReplayFile.Participant(index, player.getUniqueId(), player.getName(), team,
                    textures == null ? "" : textures[0], textures == null ? "" : textures[1]));
            indexes.put(player.getUniqueId(), index);
            index++;
            if (index > 250) break;
        }
    }

    public String getId() {
        return header.id;
    }

    public Match getMatch() {
        return match;
    }

    public boolean isParticipant(UUID uuid) {
        return indexes.containsKey(uuid);
    }

    public boolean isStopped() {
        return stopped;
    }

    public void swing(Player player) {
        Integer index = indexes.get(player.getUniqueId());
        if (index == null || stopped || eliminated.contains(index)) return;
        try {
            out.writeByte(ReplayFile.SWING);
            out.writeByte(index);
        } catch (IOException e) {
            failed = true;
        }
    }

    public void hurt(Player player) {
        Integer index = indexes.get(player.getUniqueId());
        if (index == null || stopped || eliminated.contains(index)) return;
        try {
            out.writeByte(ReplayFile.HURT);
            out.writeByte(index);
        } catch (IOException e) {
            failed = true;
        }
    }

    public void eliminated(UUID uuid) {
        Integer index = indexes.get(uuid);
        if (index == null || stopped || !eliminated.add(index)) return;
        try {
            out.writeByte(ReplayFile.ELIMINATED);
            out.writeByte(index);
        } catch (IOException e) {
            failed = true;
        }
    }

    public void blockTouched(Block block) {
        if (stopped) return;
        dirtyBlocks.put(de.theredend2000.duels.arena.regen.BlockTracker.key(block), block);
    }

    public void projectileLaunched(Entity projectile) {
        if (stopped) return;
        int id = projectile.getEntityId();
        projectiles.put(id, projectile);
        Location location = projectile.getLocation();
        try {
            out.writeByte(ReplayFile.PROJECTILE_SPAWN);
            out.writeInt(id);
            out.writeUTF(projectile.getType().name());
            out.writeDouble(location.getX());
            out.writeDouble(location.getY());
            out.writeDouble(location.getZ());
        } catch (IOException e) {
            failed = true;
        }
    }

    public boolean tick() {
        if (stopped) return false;
        try {
            PlatformAdapter adapter = PlatformAccess.get();
            boolean full = tick == 0;
            for (Map.Entry<UUID, Integer> entry : indexes.entrySet()) {
                int index = entry.getValue();
                if (eliminated.contains(index)) continue;
                Player player = Bukkit.getPlayer(entry.getKey());
                if (player == null || !match.isAlive(entry.getKey())) continue;
                recordPlayer(player, index, full || tick % EQUIPMENT_CHECK_TICKS == 0, full, adapter);
            }
            for (Block block : dirtyBlocks.values()) {
                long key = de.theredend2000.duels.arena.regen.BlockTracker.key(block);
                String state = adapter.serializeBlock(block);
                if (state.equals(lastBlocks.get(key))) continue;
                lastBlocks.put(key, state);
                out.writeByte(ReplayFile.BLOCK);
                out.writeInt(block.getX());
                out.writeInt(block.getY());
                out.writeInt(block.getZ());
                out.writeUTF(state);
            }
            dirtyBlocks.clear();
            Iterator<Map.Entry<Integer, Entity>> iterator = projectiles.entrySet().iterator();
            while (iterator.hasNext()) {
                Map.Entry<Integer, Entity> entry = iterator.next();
                Entity entity = entry.getValue();
                if (!entity.isValid() || entity.isDead() || entity.isOnGround()) {
                    out.writeByte(ReplayFile.PROJECTILE_REMOVE);
                    out.writeInt(entry.getKey());
                    iterator.remove();
                    continue;
                }
                Location location = entity.getLocation();
                out.writeByte(ReplayFile.PROJECTILE_MOVE);
                out.writeInt(entry.getKey());
                out.writeDouble(location.getX());
                out.writeDouble(location.getY());
                out.writeDouble(location.getZ());
            }
            out.writeByte(ReplayFile.TICK);
        } catch (IOException e) {
            failed = true;
        }
        tick++;
        return tick < maxTicks;
    }

    private void recordPlayer(Player player, int index, boolean checkEquipment, boolean full, PlatformAdapter adapter) throws IOException {
        Location location = player.getLocation();
        double[] last = lastMove.get(index);
        if (full || last == null || Math.abs(last[0] - location.getX()) > 0.001 || Math.abs(last[1] - location.getY()) > 0.001
                || Math.abs(last[2] - location.getZ()) > 0.001 || Math.abs(last[3] - location.getYaw()) > 0.5
                || Math.abs(last[4] - location.getPitch()) > 0.5) {
            lastMove.put(index, new double[]{location.getX(), location.getY(), location.getZ(), location.getYaw(), location.getPitch()});
            out.writeByte(ReplayFile.MOVE);
            out.writeByte(index);
            out.writeDouble(location.getX());
            out.writeDouble(location.getY());
            out.writeDouble(location.getZ());
            out.writeFloat(location.getYaw());
            out.writeFloat(location.getPitch());
        }
        boolean sneaking = player.isSneaking();
        Boolean lastSneaking = lastSneak.get(index);
        if (full || lastSneaking == null || lastSneaking != sneaking) {
            lastSneak.put(index, sneaking);
            out.writeByte(ReplayFile.SNEAK);
            out.writeByte(index);
            out.writeBoolean(sneaking);
        }
        if (!checkEquipment) return;

        float health = (float) player.getHealth();
        float max = (float) adapter.getMaxHealth(player);
        float[] lastValues = lastHealth.get(index);
        if (full || lastValues == null || lastValues[0] != health || lastValues[1] != max) {
            lastHealth.put(index, new float[]{health, max});
            out.writeByte(ReplayFile.HEALTH);
            out.writeByte(index);
            out.writeFloat(health);
            out.writeFloat(max);
        }

        PlayerInventory inventory = player.getInventory();
        ItemStack[] current = new ItemStack[ReplayFile.SLOTS];
        current[ReplayFile.SLOT_MAIN_HAND] = adapter.getItemInMainHand(player);
        current[ReplayFile.SLOT_OFF_HAND] = adapter.hasOffHand() ? adapter.getOffHand(inventory) : null;
        current[ReplayFile.SLOT_BOOTS] = inventory.getBoots();
        current[ReplayFile.SLOT_LEGGINGS] = inventory.getLeggings();
        current[ReplayFile.SLOT_CHEST] = inventory.getChestplate();
        current[ReplayFile.SLOT_HELMET] = inventory.getHelmet();
        String[] previous = lastEquipment.get(index);
        if (previous == null) {
            previous = new String[ReplayFile.SLOTS];
            lastEquipment.put(index, previous);
        }
        for (int slot = 0; slot < ReplayFile.SLOTS; slot++) {
            String serialized = serialize(current[slot]);
            if (!full && serialized.equals(previous[slot])) continue;
            previous[slot] = serialized;
            out.writeByte(ReplayFile.EQUIP);
            out.writeByte(index);
            out.writeByte(slot);
            out.writeUTF(serialized);
        }
    }

    private static String serialize(ItemStack item) {
        if (Materials.isAir(item)) return "";
        ItemStack copy = item.clone();
        copy.setAmount(1);
        String base64 = ItemSerializer.itemToBase64(copy);
        return base64.length() > 30000 ? ItemSerializer.itemToBase64(new ItemStack(item.getType())) : base64;
    }

    public Result stop() {
        stopped = true;
        projectiles.clear();
        dirtyBlocks.clear();
        if (failed) return null;
        header.lengthTicks = tick;
        if (match.getWinner() != null) {
            header.winnerTeam = match.getWinner() == match.getTeamA() ? 0 : 1;
        }
        try {
            out.flush();
        } catch (IOException e) {
            return null;
        }
        return new Result(header, bytes.toByteArray());
    }

    public static final class Result {
        public final ReplayFile header;
        public final byte[] body;

        Result(ReplayFile header, byte[] body) {
            this.header = header;
            this.body = body;
        }
    }
}

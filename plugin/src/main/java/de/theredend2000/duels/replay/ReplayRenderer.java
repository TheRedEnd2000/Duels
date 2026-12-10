package de.theredend2000.duels.replay;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;

public interface ReplayRenderer {
    String[] getTextures(Player player);

    int newEntityId();

    void spawnPlayer(Player viewer, int entityId, UUID fakeUuid, String name, String textureValue, String textureSignature,
                     double x, double y, double z, float yaw, float pitch);

    void removeProfile(Player viewer, UUID fakeUuid);

    void move(Player viewer, int entityId, double x, double y, double z, float yaw, float pitch);

    void sneak(Player viewer, int entityId, boolean sneaking);

    void swing(Player viewer, int entityId);

    void hurt(Player viewer, int entityId);

    void equip(Player viewer, int entityId, int slot, ItemStack item);

    boolean spawnProjectile(Player viewer, int entityId, String bukkitType, double x, double y, double z);

    void moveProjectile(Player viewer, int entityId, double x, double y, double z);

    void destroy(Player viewer, int... entityIds);
}

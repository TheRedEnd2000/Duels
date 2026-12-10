package de.theredend2000.duels.replay.packet;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.manager.server.ServerVersion;
import com.github.retrooper.packetevents.protocol.entity.data.EntityData;
import com.github.retrooper.packetevents.protocol.entity.data.EntityDataTypes;
import com.github.retrooper.packetevents.protocol.entity.pose.EntityPose;
import com.github.retrooper.packetevents.protocol.entity.type.EntityType;
import com.github.retrooper.packetevents.protocol.entity.type.EntityTypes;
import com.github.retrooper.packetevents.protocol.player.Equipment;
import com.github.retrooper.packetevents.protocol.player.EquipmentSlot;
import com.github.retrooper.packetevents.protocol.player.GameMode;
import com.github.retrooper.packetevents.protocol.player.TextureProperty;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.protocol.world.Location;
import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerDestroyEntities;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityAnimation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityEquipment;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityHeadLook;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityMetadata;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityTeleport;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerHurtAnimation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfo;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoRemove;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnPlayer;
import de.theredend2000.duels.replay.ReplayFile;
import de.theredend2000.duels.replay.ReplayRenderer;
import de.theredend2000.duels.util.Materials;
import io.github.retrooper.packetevents.util.SpigotConversionUtil;
import io.github.retrooper.packetevents.util.SpigotReflectionUtil;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;

public class PacketEventsRenderer implements ReplayRenderer {
    private final Logger logger;
    private final ServerVersion version;
    private boolean warnedSwing;

    public PacketEventsRenderer(Logger logger) {
        this.logger = logger;
        this.version = PacketEvents.getAPI().getServerManager().getVersion();
    }

    private void send(Player viewer, PacketWrapper<?> packet) {
        PacketEvents.getAPI().getPlayerManager().sendPacket(viewer, packet);
    }

    @Override
    public String[] getTextures(Player player) {
        try {
            List<TextureProperty> properties = SpigotReflectionUtil.getUserProfile(player);
            if (properties != null) {
                for (TextureProperty property : properties) {
                    if ("textures".equals(property.getName())) {
                        return new String[]{property.getValue(), property.getSignature() == null ? "" : property.getSignature()};
                    }
                }
            }
        } catch (Throwable t) {
            logger.fine("Could not read the skin of " + player.getName() + ": " + t);
        }
        return null;
    }

    @Override
    public int newEntityId() {
        return SpigotReflectionUtil.generateEntityId();
    }

    @Override
    public void spawnPlayer(Player viewer, int entityId, UUID fakeUuid, String name, String textureValue, String textureSignature,
                            double x, double y, double z, float yaw, float pitch) {
        List<TextureProperty> textures = new ArrayList<>();
        if (textureValue != null && !textureValue.isEmpty()) {
            textures.add(new TextureProperty("textures", textureValue,
                    textureSignature == null || textureSignature.isEmpty() ? null : textureSignature));
        }
        String profileName = name.length() > 16 ? name.substring(0, 16) : name;
        UserProfile profile = new UserProfile(fakeUuid, profileName, textures);

        if (version.isNewerThanOrEquals(ServerVersion.V_1_19_3)) {
            send(viewer, new WrapperPlayServerPlayerInfoUpdate(WrapperPlayServerPlayerInfoUpdate.Action.ADD_PLAYER,
                    new WrapperPlayServerPlayerInfoUpdate.PlayerInfo(profile)));
        } else {
            Object data = legacyPlayerData(profile);
            if (data != null) {
                send(viewer, new WrapperPlayServerPlayerInfo(WrapperPlayServerPlayerInfo.Action.ADD_PLAYER,
                        (WrapperPlayServerPlayerInfo.PlayerData) data));
            }
        }

        if (version.isNewerThanOrEquals(ServerVersion.V_1_20_2)) {
            send(viewer, new WrapperPlayServerSpawnEntity(entityId, Optional.of(fakeUuid), EntityTypes.PLAYER,
                    new Vector3d(x, y, z), pitch, yaw, yaw, 0, Optional.<Vector3d>empty()));
        } else {
            send(viewer, new WrapperPlayServerSpawnPlayer(entityId, fakeUuid, new Location(x, y, z, yaw, pitch),
                    new ArrayList<EntityData<?>>()));
        }
        send(viewer, new WrapperPlayServerEntityHeadLook(entityId, yaw));

        int skinIndex = skinLayerIndex();
        if (skinIndex >= 0) {
            List<EntityData<?>> metadata = new ArrayList<>();
            metadata.add(new EntityData<>(skinIndex, EntityDataTypes.BYTE, (byte) 0x7F));
            send(viewer, new WrapperPlayServerEntityMetadata(entityId, metadata));
        }
    }

    private Object legacyPlayerData(UserProfile profile) {
        try {
            for (Constructor<?> constructor : WrapperPlayServerPlayerInfo.PlayerData.class.getConstructors()) {
                Class<?>[] types = constructor.getParameterTypes();
                if (types.length == 4 && types[1] == UserProfile.class && types[2] == GameMode.class && types[3] == int.class) {
                    return constructor.newInstance(null, profile, GameMode.SURVIVAL, 0);
                }
            }
        } catch (Throwable t) {
            logger.warning("Could not create the replay player profile: " + t);
        }
        return null;
    }

    private int skinLayerIndex() {
        if (version.isOlderThan(ServerVersion.V_1_9)) return 10;
        if (version.isOlderThan(ServerVersion.V_1_10)) return 12;
        if (version.isOlderThan(ServerVersion.V_1_14)) return 13;
        if (version.isOlderThan(ServerVersion.V_1_15)) return 15;
        if (version.isOlderThan(ServerVersion.V_1_17)) return 16;
        if (version.isOlderThan(ServerVersion.V_1_21_9)) return 17;
        return -1;
    }

    @Override
    public void removeProfile(Player viewer, UUID fakeUuid) {
        if (version.isNewerThanOrEquals(ServerVersion.V_1_19_3)) {
            send(viewer, new WrapperPlayServerPlayerInfoRemove(fakeUuid));
            return;
        }
        UserProfile profile = new UserProfile(fakeUuid, "");
        Object data = legacyPlayerData(profile);
        if (data != null) {
            send(viewer, new WrapperPlayServerPlayerInfo(WrapperPlayServerPlayerInfo.Action.REMOVE_PLAYER,
                    (WrapperPlayServerPlayerInfo.PlayerData) data));
        }
    }

    @Override
    public void move(Player viewer, int entityId, double x, double y, double z, float yaw, float pitch) {
        send(viewer, new WrapperPlayServerEntityTeleport(entityId, new Vector3d(x, y, z), yaw, pitch, true));
        send(viewer, new WrapperPlayServerEntityHeadLook(entityId, yaw));
    }

    @Override
    public void sneak(Player viewer, int entityId, boolean sneaking) {
        List<EntityData<?>> metadata = new ArrayList<>();
        metadata.add(new EntityData<>(0, EntityDataTypes.BYTE, (byte) (sneaking ? 0x02 : 0)));
        if (version.isNewerThanOrEquals(ServerVersion.V_1_14)) {
            metadata.add(new EntityData<>(6, EntityDataTypes.ENTITY_POSE, sneaking ? EntityPose.CROUCHING : EntityPose.STANDING));
        }
        send(viewer, new WrapperPlayServerEntityMetadata(entityId, metadata));
    }

    @Override
    public void swing(Player viewer, int entityId) {
        try {
            send(viewer, new WrapperPlayServerEntityAnimation(entityId, WrapperPlayServerEntityAnimation.EntityAnimationType.SWING_MAIN_ARM));
        } catch (Throwable t) {
            if (!warnedSwing) {
                warnedSwing = true;
                logger.info("Arm swings can't be shown in replays on this version: " + t);
            }
        }
    }

    @Override
    public void hurt(Player viewer, int entityId) {
        if (version.isNewerThanOrEquals(ServerVersion.V_1_19_4)) {
            send(viewer, new WrapperPlayServerHurtAnimation(entityId, 0f));
        } else {
            send(viewer, new WrapperPlayServerEntityAnimation(entityId, WrapperPlayServerEntityAnimation.EntityAnimationType.HURT));
        }
    }

    @Override
    public void equip(Player viewer, int entityId, int slot, ItemStack item) {
        EquipmentSlot target;
        switch (slot) {
            case ReplayFile.SLOT_MAIN_HAND:
                target = EquipmentSlot.MAIN_HAND;
                break;
            case ReplayFile.SLOT_OFF_HAND:
                if (version.isOlderThan(ServerVersion.V_1_9)) return;
                target = EquipmentSlot.OFF_HAND;
                break;
            case ReplayFile.SLOT_BOOTS:
                target = EquipmentSlot.BOOTS;
                break;
            case ReplayFile.SLOT_LEGGINGS:
                target = EquipmentSlot.LEGGINGS;
                break;
            case ReplayFile.SLOT_CHEST:
                target = EquipmentSlot.CHEST_PLATE;
                break;
            default:
                target = EquipmentSlot.HELMET;
                break;
        }
        com.github.retrooper.packetevents.protocol.item.ItemStack converted = Materials.isAir(item)
                ? com.github.retrooper.packetevents.protocol.item.ItemStack.EMPTY
                : SpigotConversionUtil.fromBukkitItemStack(item);
        send(viewer, new WrapperPlayServerEntityEquipment(entityId, Collections.singletonList(new Equipment(target, converted))));
    }

    @Override
    public boolean spawnProjectile(Player viewer, int entityId, String bukkitType, double x, double y, double z) {
        EntityType type = projectileType(bukkitType);
        if (type == null) return false;
        send(viewer, new WrapperPlayServerSpawnEntity(entityId, Optional.of(UUID.randomUUID()), type,
                new Vector3d(x, y, z), 0f, 0f, 0f, 0, Optional.<Vector3d>empty()));
        return true;
    }

    private EntityType projectileType(String bukkitType) {
        String name = bukkitType.toLowerCase(Locale.ROOT);
        if (name.equals("splash_potion") || name.equals("thrown_potion")) {
            EntityType splash = EntityTypes.getByName("minecraft:splash_potion");
            return splash != null ? splash : EntityTypes.getByName("minecraft:potion");
        }
        if (name.equals("fishing_hook")) name = "fishing_bobber";
        if (name.equals("thrown_exp_bottle")) name = "experience_bottle";
        try {
            return EntityTypes.getByName("minecraft:" + name);
        } catch (Throwable t) {
            return null;
        }
    }

    @Override
    public void moveProjectile(Player viewer, int entityId, double x, double y, double z) {
        send(viewer, new WrapperPlayServerEntityTeleport(entityId, new Vector3d(x, y, z), 0f, 0f, false));
    }

    @Override
    public void destroy(Player viewer, int... entityIds) {
        if (entityIds.length == 0) return;
        send(viewer, new WrapperPlayServerDestroyEntities(entityIds));
    }
}

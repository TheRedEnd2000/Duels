package de.theredend2000.duels.replay;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

public class ReplayFile {
    public static final String MAGIC = "DUELSREPLAY";
    public static final int VERSION = 1;

    public static final byte TICK = 0;
    public static final byte MOVE = 1;
    public static final byte SNEAK = 2;
    public static final byte SWING = 3;
    public static final byte HURT = 4;
    public static final byte EQUIP = 5;
    public static final byte HEALTH = 6;
    public static final byte ELIMINATED = 7;
    public static final byte BLOCK = 8;
    public static final byte PROJECTILE_SPAWN = 9;
    public static final byte PROJECTILE_MOVE = 10;
    public static final byte PROJECTILE_REMOVE = 11;

    public static final int SLOT_MAIN_HAND = 0;
    public static final int SLOT_OFF_HAND = 1;
    public static final int SLOT_BOOTS = 2;
    public static final int SLOT_LEGGINGS = 3;
    public static final int SLOT_CHEST = 4;
    public static final int SLOT_HELMET = 5;
    public static final int SLOTS = 6;

    public static final class Participant {
        public final int index;
        public final UUID uuid;
        public final String name;
        public final int team;
        public final String textureValue;
        public final String textureSignature;

        public Participant(int index, UUID uuid, String name, int team, String textureValue, String textureSignature) {
            this.index = index;
            this.uuid = uuid;
            this.name = name;
            this.team = team;
            this.textureValue = textureValue == null ? "" : textureValue;
            this.textureSignature = textureSignature == null ? "" : textureSignature;
        }
    }

    public static final class Action {
        public byte type;
        public int id;
        public double x;
        public double y;
        public double z;
        public float yaw;
        public float pitch;
        public float value;
        public float value2;
        public boolean flag;
        public String text;
    }

    public String id;
    public String kit;
    public String arena;
    public String world;
    public String matchType;
    public long startedAt;
    public int lengthTicks;
    public int winnerTeam = -1;
    public final List<Participant> participants = new ArrayList<>();
    public List<List<Action>> ticks = new ArrayList<>();

    public Participant getParticipant(int index) {
        for (Participant participant : participants) {
            if (participant.index == index) return participant;
        }
        return null;
    }

    public static void write(File file, ReplayFile header, byte[] body) throws IOException {
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) parent.mkdirs();
        File temp = new File(file.getPath() + ".tmp");
        try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(new FileOutputStream(temp)))) {
            out.writeUTF(MAGIC);
            out.writeInt(VERSION);
            out.writeUTF(header.id);
            out.writeUTF(header.kit);
            out.writeUTF(header.arena);
            out.writeUTF(header.world);
            out.writeUTF(header.matchType);
            out.writeLong(header.startedAt);
            out.writeInt(header.lengthTicks);
            out.writeInt(header.winnerTeam);
            out.writeByte(header.participants.size());
            for (Participant participant : header.participants) {
                out.writeByte(participant.index);
                out.writeLong(participant.uuid.getMostSignificantBits());
                out.writeLong(participant.uuid.getLeastSignificantBits());
                out.writeUTF(participant.name);
                out.writeByte(participant.team);
                out.writeUTF(participant.textureValue);
                out.writeUTF(participant.textureSignature);
            }
            out.writeInt(body.length);
            out.write(body);
        }
        if (file.exists() && !file.delete()) throw new IOException("Could not replace " + file.getName());
        if (!temp.renameTo(file)) throw new IOException("Could not rename " + temp.getName());
    }

    public static ReplayFile read(File file) throws IOException {
        try (DataInputStream in = new DataInputStream(new GZIPInputStream(new FileInputStream(file)))) {
            if (!MAGIC.equals(in.readUTF())) throw new IOException("Not a Duels replay: " + file.getName());
            int version = in.readInt();
            if (version > VERSION) throw new IOException("Replay was made by a newer Duels version");
            ReplayFile replay = new ReplayFile();
            replay.id = in.readUTF();
            replay.kit = in.readUTF();
            replay.arena = in.readUTF();
            replay.world = in.readUTF();
            replay.matchType = in.readUTF();
            replay.startedAt = in.readLong();
            replay.lengthTicks = in.readInt();
            replay.winnerTeam = in.readInt();
            int count = in.readUnsignedByte();
            for (int i = 0; i < count; i++) {
                int index = in.readUnsignedByte();
                UUID uuid = new UUID(in.readLong(), in.readLong());
                String name = in.readUTF();
                int team = in.readUnsignedByte();
                String value = in.readUTF();
                String signature = in.readUTF();
                replay.participants.add(new Participant(index, uuid, name, team, value, signature));
            }
            byte[] body = new byte[in.readInt()];
            in.readFully(body);
            replay.ticks = parseBody(body);
            replay.lengthTicks = Math.max(replay.lengthTicks, replay.ticks.size());
            return replay;
        }
    }

    private static List<List<Action>> parseBody(byte[] body) throws IOException {
        List<List<Action>> ticks = new ArrayList<>();
        List<Action> current = new ArrayList<>();
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(body));
        try {
            while (true) {
                byte type = in.readByte();
                if (type == TICK) {
                    ticks.add(current.isEmpty() ? Collections.<Action>emptyList() : current);
                    current = new ArrayList<>();
                    continue;
                }
                Action action = new Action();
                action.type = type;
                switch (type) {
                    case MOVE:
                        action.id = in.readUnsignedByte();
                        action.x = in.readDouble();
                        action.y = in.readDouble();
                        action.z = in.readDouble();
                        action.yaw = in.readFloat();
                        action.pitch = in.readFloat();
                        break;
                    case SNEAK:
                        action.id = in.readUnsignedByte();
                        action.flag = in.readBoolean();
                        break;
                    case SWING:
                    case HURT:
                    case ELIMINATED:
                        action.id = in.readUnsignedByte();
                        break;
                    case EQUIP:
                        action.id = in.readUnsignedByte();
                        action.value = in.readUnsignedByte();
                        action.text = in.readUTF();
                        break;
                    case HEALTH:
                        action.id = in.readUnsignedByte();
                        action.value = in.readFloat();
                        action.value2 = in.readFloat();
                        break;
                    case BLOCK:
                        action.x = in.readInt();
                        action.y = in.readInt();
                        action.z = in.readInt();
                        action.text = in.readUTF();
                        break;
                    case PROJECTILE_SPAWN:
                        action.id = in.readInt();
                        action.text = in.readUTF();
                        action.x = in.readDouble();
                        action.y = in.readDouble();
                        action.z = in.readDouble();
                        break;
                    case PROJECTILE_MOVE:
                        action.id = in.readInt();
                        action.x = in.readDouble();
                        action.y = in.readDouble();
                        action.z = in.readDouble();
                        break;
                    case PROJECTILE_REMOVE:
                        action.id = in.readInt();
                        break;
                    default:
                        throw new IOException("Unknown replay action " + type);
                }
                current.add(action);
            }
        } catch (EOFException end) {
            if (!current.isEmpty()) ticks.add(current);
        }
        return ticks;
    }
}

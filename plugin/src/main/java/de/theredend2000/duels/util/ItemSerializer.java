package de.theredend2000.duels.util;

import org.bukkit.inventory.ItemStack;
import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;

public final class ItemSerializer {
    private ItemSerializer() {
    }

    public static String toBase64(ItemStack[] items) {
        if (items == null) items = new ItemStack[0];
        try (ByteArrayOutputStream out = new ByteArrayOutputStream();
             BukkitObjectOutputStream data = new BukkitObjectOutputStream(out)) {
            data.writeInt(items.length);
            for (ItemStack item : items) {
                data.writeObject(item);
            }
            data.flush();
            return Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (IOException e) {
            throw new IllegalStateException("Unable to serialise items", e);
        }
    }

    public static ItemStack[] fromBase64(String base64) {
        if (base64 == null || base64.trim().isEmpty()) return new ItemStack[0];
        try (ByteArrayInputStream in = new ByteArrayInputStream(Base64.getMimeDecoder().decode(base64.trim()));
             BukkitObjectInputStream data = new BukkitObjectInputStream(in)) {
            ItemStack[] items = new ItemStack[data.readInt()];
            for (int i = 0; i < items.length; i++) {
                items[i] = (ItemStack) data.readObject();
            }
            return items;
        } catch (IOException | ClassNotFoundException | IllegalArgumentException e) {
            throw new IllegalStateException("Unable to deserialise items", e);
        }
    }

    public static String itemToBase64(ItemStack item) {
        return toBase64(new ItemStack[]{item});
    }

    public static ItemStack itemFromBase64(String base64) {
        ItemStack[] items = fromBase64(base64);
        return items.length == 0 ? null : items[0];
    }

    public static ItemStack[] resize(ItemStack[] items, int size) {
        ItemStack[] result = new ItemStack[size];
        if (items != null) {
            System.arraycopy(items, 0, result, 0, Math.min(size, items.length));
        }
        return result;
    }
}

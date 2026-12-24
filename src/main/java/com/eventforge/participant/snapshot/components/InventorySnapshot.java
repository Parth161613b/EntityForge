package com.eventforge.participant.snapshot.components;

import org.bukkit.inventory.ItemStack;

import java.util.*;
import java.util.Base64;

/**
 * Immutable inventory snapshot for player state persistence.
 * <p>
 * Stores armor contents, main inventory contents, offhand item, and
 * selected hotbar slot. ItemStacks are serialized using Paper's
 * ItemStack serialization to preserve metadata (enchantments, damage,
 * custom names, lore, potion data, persistent data container, etc.).
 * <p>
 * Does not hold live Bukkit ItemStack objects.
 */
public record InventorySnapshot(
        Map<Integer, byte[]> armorContents,
        Map<Integer, byte[]> storageContents,
        byte[] offhand,
        int selectedHotbarSlot,
        Map<Integer, byte[]> enderChestContents,
        boolean enderChestCaptured
) {

    public InventorySnapshot {
        Objects.requireNonNull(armorContents, "Armor contents cannot be null");
        Objects.requireNonNull(storageContents, "Storage contents cannot be null");
        Objects.requireNonNull(offhand, "Offhand cannot be null (use empty byte array for empty)");
        // enderChestContents may be null if not captured
    }

    /**
     * Creates an inventory snapshot without ender chest capture.
     * <p>
     * Ender chest contents will be null and enderChestCaptured will be false.
     * This is the default - ender chest is not captured unless explicitly
     * requested.
     */
    public InventorySnapshot(
            Map<Integer, byte[]> armorContents,
            Map<Integer, byte[]> storageContents,
            byte[] offhand,
            int selectedHotbarSlot
    ) {
        this(armorContents, storageContents, offhand, selectedHotbarSlot, null, false);
    }

    /**
     * Returns whether the ender chest was explicitly captured.
     */
    public boolean isEnderChestCaptured() {
        return enderChestCaptured;
    }

    /**
     * Returns the ender chest contents, or null if not captured.
     */
    public Map<Integer, byte[]> getEnderChestContents() {
        return enderChestContents;
    }

    /**
     * Returns the ender chest item at the given slot, or null if not
     * captured or empty.
     */
    public ItemStack getEnderChest(int slot) {
        if (!enderChestCaptured || enderChestContents == null) {
            return null;
        }
        byte[] data = enderChestContents.get(slot);
        return data != null ? deserializeItemStack(data) : null;
    }

    /**
     * Serializes an ItemStack to a byte array using Paper's serialization.
     */
    public static byte[] serializeItemStack(ItemStack item) {
        if (item == null) {
            return new byte[0];
        }
        try {
            var map = item.serialize();
            return serializeMap(map);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to serialize item stack: " + ex.getMessage(), ex);
        }
    }

    /**
     * Deserializes an ItemStack from a byte array.
     */
    @SuppressWarnings("unchecked")
    public static ItemStack deserializeItemStack(byte[] data) {
        if (data == null || data.length == 0) {
            return null;
        }
        try {
            var map = deserializeMap(data);
            return ItemStack.deserialize(map);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to deserialize item stack: " + ex.getMessage(), ex);
        }
    }

    /**
     * Serializes a Map<String, Object> to a byte array using Base64 encoding
     * of a simple recursive serialization format.
     */
    private static byte[] serializeMap(Map<String, Object> map) {
        StringBuilder sb = new StringBuilder();
        serializeMapValue(sb, map);
        return Base64.getEncoder().encode(sb.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    @SuppressWarnings("unchecked")
    private static void serializeMapValue(StringBuilder sb, Object value) {
        if (value == null) {
            sb.append("n");
        } else if (value instanceof String s) {
            sb.append("s:").append(s.length()).append(":").append(s);
        } else if (value instanceof Integer i) {
            sb.append("i:").append(i);
        } else if (value instanceof Long l) {
            sb.append("l:").append(l);
        } else if (value instanceof Double d) {
            sb.append("d:").append(d);
        } else if (value instanceof Boolean b) {
            sb.append("b:").append(b);
        } else if (value instanceof Map<?, ?> m) {
            sb.append("M:").append(m.size()).append(":");
            for (var entry : m.entrySet()) {
                serializeMapValue(sb, entry.getKey());
                serializeMapValue(sb, entry.getValue());
            }
        } else if (value instanceof List<?> l) {
            sb.append("L:").append(l.size()).append(":");
            for (var item : l) {
                serializeMapValue(sb, item);
            }
        } else if (value instanceof byte[] b) {
            sb.append("B:").append(b.length).append(":");
            sb.append(Base64.getEncoder().encodeToString(b));
        } else {
            sb.append("s:").append(value.toString().length()).append(":").append(value);
        }
    }

    /**
     * Deserializes a Map<String, Object> from a byte array.
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> deserializeMap(byte[] data) {
        String str = new String(Base64.getDecoder().decode(data), java.nio.charset.StandardCharsets.UTF_8);
        int[] pos = {0};
        return deserializeMapValue(str, pos);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> deserializeMapValue(String str, int[] pos) {
        char type = str.charAt(pos[0]++);
        switch (type) {
            case 'n':
                pos[0]++;
                return null;
            case 'M': {
                int len = readInt(str, pos);
                pos[0]++; // skip ':'
                Map<String, Object> map = new LinkedHashMap<>();
                for (int i = 0; i < len; i++) {
                    String key = readStringKey(str, pos);
                    Object val = deserializeMapValue(str, pos);
                    map.put(key, val);
                }
                return map;
            }
            default:
                throw new IllegalStateException("Expected map, got type: " + type);
        }
    }

    private static int readInt(String str, int[] pos) {
        int start = pos[0];
        while (pos[0] < str.length() && str.charAt(pos[0]) != ':') {
            pos[0]++;
        }
        return Integer.parseInt(str.substring(start, pos[0]));
    }

    private static String readStringKey(String str, int[] pos) {
        // Keys are always strings in format "s:length:value"
        if (pos[0] >= str.length() || str.charAt(pos[0]) != 's') {
            throw new IllegalStateException("Expected string key");
        }
        pos[0]++; // skip 's'
        int len = readInt(str, pos);
        pos[0]++; // skip ':'
        String key = str.substring(pos[0], pos[0] + len);
        pos[0] += len;
        return key;
    }
}
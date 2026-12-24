package com.eventforge.participant.snapshot;

import com.eventforge.participant.snapshot.components.*;

import org.bukkit.GameMode;

import java.io.*;
import java.time.Instant;
import java.util.*;
import java.util.UUID;

public class PlayerSnapshotSerializer {

    private static final int SCHEMA_VERSION = 1;

    public byte[] serialize(PlayerSnapshot snapshot) {
        try (ByteArrayOutputStream bos = new ByteArrayOutputStream();
             DataOutputStream dos = new DataOutputStream(bos)) {

            dos.writeInt(SCHEMA_VERSION);

            writeUUID(dos, snapshot.id().value());
            writeUUID(dos, snapshot.sessionId());
            writeUUID(dos, snapshot.playerUuid());
            writeString(dos, snapshot.playerName());

            dos.writeInt(snapshot.snapshotVersion());

            serializeLocation(dos, snapshot.location());
            serializeInventory(dos, snapshot.inventory());

            dos.writeDouble(snapshot.health().health());
            dos.writeDouble(snapshot.health().absorption());

            dos.writeInt(snapshot.hunger().foodLevel());
            dos.writeFloat(snapshot.hunger().saturation());
            dos.writeFloat(snapshot.hunger().exhaustion());

            dos.writeInt(snapshot.experience().level());
            dos.writeFloat(snapshot.experience().progress());
            dos.writeInt(snapshot.experience().totalExperience());

            dos.writeUTF(snapshot.gameMode().gameMode().name());
            dos.writeBoolean(snapshot.gameMode().allowFlight());
            dos.writeBoolean(snapshot.gameMode().flying());
            dos.writeFloat(snapshot.gameMode().walkSpeed());
            dos.writeFloat(snapshot.gameMode().flySpeed());

            dos.writeInt(snapshot.potionEffects().effects().size());
            for (PotionEffectsSnapshot.PotionEffectData effect : snapshot.potionEffects().effects()) {
                writeString(dos, effect.effectType());
                dos.writeInt(effect.duration());
                dos.writeInt(effect.amplifier());
                dos.writeBoolean(effect.ambient());
                dos.writeBoolean(effect.hasParticles());
                dos.writeBoolean(effect.hasIcon());
            }

            dos.writeInt(snapshot.environment().fireTicks());
            dos.writeInt(snapshot.environment().freezeTicks());
            dos.writeFloat(snapshot.environment().fallDistance());

            dos.writeLong(snapshot.capturedAt().toEpochMilli());
            writeString(dos, snapshot.status().name());

            dos.flush();
            return bos.toByteArray();

        } catch (IOException ex) {
            throw new IllegalStateException("Failed to serialize player snapshot: " + ex.getMessage(), ex);
        }
    }

    public PlayerSnapshot deserialize(byte[] data) {
        try (ByteArrayInputStream bis = new ByteArrayInputStream(data);
             DataInputStream dis = new DataInputStream(bis)) {

            int schemaVersion = dis.readInt();
            if (schemaVersion != PlayerSnapshot.CURRENT_VERSION) {
                throw new IllegalStateException("Unsupported snapshot schema version: " + schemaVersion);
            }

            UUID id = readUUID(dis);
            UUID sessionId = readUUID(dis);
            UUID playerUuid = readUUID(dis);
            String playerName = readString(dis);

            int version = dis.readInt();

            LocationSnapshot location = deserializeLocation(dis);
            InventorySnapshot inventory = deserializeInventory(dis);
            HealthSnapshot health = new HealthSnapshot(dis.readDouble(), dis.readDouble());
            HungerSnapshot hunger = new HungerSnapshot(dis.readInt(), dis.readFloat(), dis.readFloat());
            ExperienceSnapshot experience = new ExperienceSnapshot(dis.readInt(), dis.readFloat(), dis.readInt());

            GameMode gameMode = GameMode.valueOf(dis.readUTF());
            boolean allowFlight = dis.readBoolean();
            boolean flying = dis.readBoolean();
            float walkSpeed = dis.readFloat();
            float flySpeed = dis.readFloat();
            GameModeSnapshot gmSnapshot = new GameModeSnapshot(gameMode, allowFlight, flying, walkSpeed, flySpeed);

            int effectCount = dis.readInt();
            List<PotionEffectsSnapshot.PotionEffectData> effects = new ArrayList<>();
            for (int i = 0; i < effectCount; i++) {
                String effectType = readString(dis);
                int duration = dis.readInt();
                int amplifier = dis.readInt();
                boolean ambient = dis.readBoolean();
                boolean hasParticles = dis.readBoolean();
                boolean hasIcon = dis.readBoolean();
                effects.add(new PotionEffectsSnapshot.PotionEffectData(effectType, duration, amplifier, ambient, hasParticles, hasIcon));
            }
            PotionEffectsSnapshot potionEffects = new PotionEffectsSnapshot(effects);

            int fireTicks = dis.readInt();
            int freezeTicks = dis.readInt();
            float fallDistance = dis.readFloat();
            EnvironmentSnapshot environment = new EnvironmentSnapshot(fireTicks, freezeTicks, fallDistance);

            long capturedAtMillis = dis.readLong();
            Instant capturedAt = Instant.ofEpochMilli(capturedAtMillis);
            SnapshotStatus status = SnapshotStatus.valueOf(readString(dis));

            return new PlayerSnapshot(
                    new PlayerSnapshotId(id), sessionId, playerUuid, playerName,
                    version, location, inventory, health, hunger, experience,
                    gmSnapshot, potionEffects, environment,
                    capturedAt, status
            );

        } catch (IOException ex) {
            throw new IllegalStateException("Failed to deserialize player snapshot: " + ex.getMessage(), ex);
        }
    }

    private UUID readUUID(DataInputStream dis) throws IOException {
        return new UUID(dis.readLong(), dis.readLong());
    }

    private String readString(DataInputStream dis) throws IOException {
        int len = dis.readInt();
        if (len < 0) return null;
        byte[] bytes = new byte[len];
        dis.readFully(bytes);
        return new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
    }

    private LocationSnapshot deserializeLocation(DataInputStream dis) throws IOException {
        UUID worldUuid = readUUID(dis);
        String worldName = readString(dis);
        double x = dis.readDouble();
        double y = dis.readDouble();
        double z = dis.readDouble();
        float yaw = dis.readFloat();
        float pitch = dis.readFloat();
        return new LocationSnapshot(worldUuid, worldName, x, y, z, yaw, pitch);
    }

    private InventorySnapshot deserializeInventory(DataInputStream dis) throws IOException {
        Map<Integer, byte[]> armor = new LinkedHashMap<>();
        int armorCount = dis.readInt();
        for (int i = 0; i < armorCount; i++) {
            int slot = dis.readInt();
            int len = dis.readInt();
            byte[] data = new byte[len];
            dis.readFully(data);
            armor.put(slot, data);
        }

        Map<Integer, byte[]> storage = new LinkedHashMap<>();
        int storageCount = dis.readInt();
        for (int i = 0; i < storageCount; i++) {
            int slot = dis.readInt();
            int len = dis.readInt();
            byte[] data = new byte[len];
            dis.readFully(data);
            storage.put(slot, data);
        }

        int offhandLen = dis.readInt();
        byte[] offhand = new byte[offhandLen];
        dis.readFully(offhand);

        int selectedSlot = dis.readInt();

        // Ender chest (optional)
        boolean enderChestCaptured = dis.readBoolean();
        Map<Integer, byte[]> enderChestContents = null;
        if (enderChestCaptured) {
            int ecCount = dis.readInt();
            enderChestContents = new LinkedHashMap<>();
            for (int i = 0; i < ecCount; i++) {
                int slot = dis.readInt();
                int len = dis.readInt();
                byte[] data = new byte[len];
                dis.readFully(data);
                enderChestContents.put(slot, data);
            }
        }

        return new InventorySnapshot(armor, storage, offhand, selectedSlot, enderChestContents, enderChestCaptured);
    }

    private void writeUUID(DataOutputStream dos, UUID uuid) throws IOException {
        dos.writeLong(uuid.getMostSignificantBits());
        dos.writeLong(uuid.getLeastSignificantBits());
    }

    private void writeString(DataOutputStream dos, String s) throws IOException {
        if (s == null) {
            dos.writeInt(-1);
        } else {
            byte[] bytes = s.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            dos.writeInt(bytes.length);
            dos.write(bytes);
        }
    }

    private void serializeLocation(DataOutputStream dos, LocationSnapshot loc) throws IOException {
        writeUUID(dos, loc.worldUuid());
        writeString(dos, loc.worldName());
        dos.writeDouble(loc.x());
        dos.writeDouble(loc.y());
        dos.writeDouble(loc.z());
        dos.writeFloat(loc.yaw());
        dos.writeFloat(loc.pitch());
    }

    private void serializeInventory(DataOutputStream dos, InventorySnapshot inv) throws IOException {
        dos.writeInt(inv.armorContents().size());
        for (Map.Entry<Integer, byte[]> entry : inv.armorContents().entrySet()) {
            dos.writeInt(entry.getKey());
            dos.writeInt(entry.getValue().length);
            dos.write(entry.getValue());
        }

        dos.writeInt(inv.storageContents().size());
        for (Map.Entry<Integer, byte[]> entry : inv.storageContents().entrySet()) {
            dos.writeInt(entry.getKey());
            dos.writeInt(entry.getValue().length);
            dos.write(entry.getValue());
        }

        dos.writeInt(inv.offhand().length);
        dos.write(inv.offhand());

        dos.writeInt(inv.selectedHotbarSlot());

        // Ender chest (optional)
        dos.writeBoolean(inv.isEnderChestCaptured());
        if (inv.isEnderChestCaptured()) {
            Map<Integer, byte[]> ec = inv.getEnderChestContents();
            dos.writeInt(ec != null ? ec.size() : 0);
            if (ec != null) {
                for (Map.Entry<Integer, byte[]> entry : ec.entrySet()) {
                    dos.writeInt(entry.getKey());
                    dos.writeInt(entry.getValue().length);
                    dos.write(entry.getValue());
                }
            }
        }
    }

}
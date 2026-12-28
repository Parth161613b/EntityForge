package com.eventforge.boss;

import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class BossSummonSubCommandTest {

    private static BossConfig makeConfig(String id, EntityType type, boolean enabled) {
        return new BossConfig(
            1, BossId.of(id), enabled, "<red>Test", true,
            "test", type, 100.0, java.util.List.of()
        );
    }

    // Fake ownership marker for tests
    static class FakeOwnershipMarker implements BossOwnershipMarker {
        @Override
        public void mark(Entity entity, BossId bossId) {}
        @Override
        public boolean isMarked(Entity entity) { return false; }
        @Override
        public void clear(Entity entity) {}
    }

    // ---- Mock Player ----
    private static Player mockPlayer(String name, World world, Location loc) {
        return (Player) Proxy.newProxyInstance(
            Player.class.getClassLoader(),
            new Class<?>[]{ Player.class },
            (proxy, method, args) -> {
                String n = method.getName();
                switch (n) {
                    case "getName": return name;
                    case "getLocation": return loc;
                    case "getWorld": return world;
                    case "hasPermission":
                        String perm = (String) args[0];
                        return perm.equals("eventforge.boss.summon");
                    case "sendMessage": return null;
                    case "teleport": return null;
                    default:
                        Class<?> rt = method.getReturnType();
                        if (rt == boolean.class || rt == Boolean.class) return false;
                        if (rt == int.class || rt == Integer.class) return 0;
                        if (rt == double.class || rt == Double.class) return 0.0;
                        if (rt == float.class || rt == Float.class) return 0.0f;
                        if (rt == long.class || rt == Long.class) return 0L;
                        if (rt == void.class) return null;
                        return null;
                }
            }
        );
    }

    // ---- Mock CommandSender (console, no permission) ----
    private static CommandSender mockConsoleSender() {
        return (CommandSender) Proxy.newProxyInstance(
            CommandSender.class.getClassLoader(),
            new Class<?>[]{ CommandSender.class },
            (proxy, method, args) -> {
                String n = method.getName();
                switch (n) {
                    case "hasPermission": return false;
                    case "sendMessage": return null;
                    default:
                        Class<?> rt = method.getReturnType();
                        if (rt == boolean.class || rt == Boolean.class) return false;
                        if (rt == void.class) return null;
                        return null;
                }
            }
        );
    }

    // ---- Mock CommandSender with permission ----
    private static CommandSender mockSenderWithPermission() {
        return (CommandSender) Proxy.newProxyInstance(
            CommandSender.class.getClassLoader(),
            new Class<?>[]{ CommandSender.class },
            (proxy, method, args) -> {
                String n = method.getName();
                switch (n) {
                    case "hasPermission":
                        String perm = (String) args[0];
                        return perm.equals("eventforge.boss.summon");
                    case "sendMessage": return null;
                    default:
                        Class<?> rt = method.getReturnType();
                        if (rt == boolean.class || rt == Boolean.class) return false;
                        if (rt == void.class) return null;
                        return null;
                }
            }
        );
    }

    // ---- Mock World ----
    private static World mockWorld(String name) {
        return (World) Proxy.newProxyInstance(
            World.class.getClassLoader(),
            new Class<?>[]{ World.class },
            (proxy, method, args) -> {
                String n = method.getName();
                switch (n) {
                    case "getName": return name;
                    default:
                        Class<?> rt = method.getReturnType();
                        if (rt == boolean.class || rt == Boolean.class) return false;
                        if (rt == void.class) return null;
                        return null;
                }
            }
        );
    }

    // ---- Mock Mob ----
    private static Mob mockMob(UUID uuid, Location location, boolean[] valid) {
        return (Mob) Proxy.newProxyInstance(
            Mob.class.getClassLoader(),
            new Class<?>[]{ Mob.class },
            (proxy, method, args) -> {
                String name = method.getName();
                switch (name) {
                    case "getUniqueId": return uuid;
                    case "isValid": return valid[0];
                    case "isDead": return !valid[0];
                    case "getLocation": return location;
                    case "getWorld": return location.getWorld();
                    case "getType": return EntityType.ZOMBIE;
                    case "getHealth": return 20.0;
                    case "getMaxHealth": return 20.0;
                    case "remove": valid[0] = false; return null;
                    default:
                        Class<?> rt = method.getReturnType();
                        if (rt == boolean.class || rt == Boolean.class) return false;
                        if (rt == int.class || rt == Integer.class) return 0;
                        if (rt == double.class || rt == Double.class) return 0.0;
                        if (rt == float.class || rt == Float.class) return 0.0f;
                        if (rt == long.class || rt == Long.class) return 0L;
                        if (rt == void.class) return null;
                        return null;
                }
            }
        );
    }

    // ---- Tests ----

    @Test
    void testCommandName() {
        BossSummonSubCommand cmd = new CommandStub();
        assertEquals("summon", cmd.getName());
    }

    @Test
    void testPermission() {
        BossSummonSubCommand cmd = new CommandStub();
        assertEquals("eventforge.boss.summon", cmd.getPermission());
    }

    @Test
    void testPlayerOnly() {
        BossSummonSubCommand cmd = new CommandStub();
        assertTrue(cmd.isPlayerOnly());
    }

    @Test
    void testMinArgs() {
        BossSummonSubCommand cmd = new CommandStub();
        assertEquals(1, cmd.getMinArgs());
    }

    @Test
    void testUsage() {
        BossSummonSubCommand cmd = new CommandStub();
        assertEquals("summon <boss_name>", cmd.getUsage());
    }

    @Test
    void testConsoleSenderRejected() throws Exception {
        BossConfigRegistry registry = new BossConfigRegistry();
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        registry.register(config);

        java.util.concurrent.atomic.AtomicInteger spawnCount = new java.util.concurrent.atomic.AtomicInteger(0);
        BossSpawnOperation spawnOp = (c, l) -> { spawnCount.incrementAndGet(); return null; };
        BossOwnershipMarker marker = new FakeOwnershipMarker();
        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, () -> true, () -> java.util.List.of());

        BossSummonSubCommand cmd = new BossSummonSubCommand(null, registry, manager,
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()));

        cmd.execute(mockConsoleSender(), new String[]{"test_boss"});

        assertEquals(0, spawnCount.get(), "Console should not trigger spawn");
    }

    @Test
    void testNoArgumentRejected() throws Exception {
        BossConfigRegistry registry = new BossConfigRegistry();
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        registry.register(config);

        java.util.concurrent.atomic.AtomicInteger spawnCount = new java.util.concurrent.atomic.AtomicInteger(0);
        BossSpawnOperation spawnOp = (c, l) -> { spawnCount.incrementAndGet(); return null; };
        BossOwnershipMarker marker = new FakeOwnershipMarker();
        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, () -> true, () -> java.util.List.of());

        BossSummonSubCommand cmd = new BossSummonSubCommand(null, registry, manager,
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()));

        Player player = mockPlayer("test", mockWorld("w"), new Location(null, 0, 0, 0));
        cmd.execute(player, new String[]{});

        assertEquals(0, spawnCount.get(), "No args should not trigger spawn");
    }

    @Test
    void testExtraArgumentsRejected() throws Exception {
        BossConfigRegistry registry = new BossConfigRegistry();
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        registry.register(config);

        java.util.concurrent.atomic.AtomicInteger spawnCount = new java.util.concurrent.atomic.AtomicInteger(0);
        BossSpawnOperation spawnOp = (c, l) -> { spawnCount.incrementAndGet(); return null; };
        BossOwnershipMarker marker = new FakeOwnershipMarker();
        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, () -> true, () -> java.util.List.of());

        BossSummonSubCommand cmd = new BossSummonSubCommand(null, registry, manager,
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()));

        Player player = mockPlayer("test", mockWorld("w"), new Location(null, 0, 0, 0));
        cmd.execute(player, new String[]{"test_boss", "extra"});

        assertEquals(0, spawnCount.get(), "Extra args should not trigger spawn");
    }

    @Test
    void testInvalidBossIdRejected() throws Exception {
        BossConfigRegistry registry = new BossConfigRegistry();
        java.util.concurrent.atomic.AtomicInteger spawnCount = new java.util.concurrent.atomic.AtomicInteger(0);
        BossSpawnOperation spawnOp = (c, l) -> { spawnCount.incrementAndGet(); return null; };
        BossOwnershipMarker marker = new FakeOwnershipMarker();
        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, () -> true, () -> java.util.List.of());

        BossSummonSubCommand cmd = new BossSummonSubCommand(null, registry, manager,
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()));

        Player player = mockPlayer("test", mockWorld("w"), new Location(null, 0, 0, 0));
        cmd.execute(player, new String[]{"INVALID!!ID"});

        assertEquals(0, spawnCount.get(), "Invalid ID should not trigger spawn");
    }

    @Test
    void testUnknownBossRejected() throws Exception {
        BossConfigRegistry registry = new BossConfigRegistry();
        java.util.concurrent.atomic.AtomicInteger spawnCount = new java.util.concurrent.atomic.AtomicInteger(0);
        BossSpawnOperation spawnOp = (c, l) -> { spawnCount.incrementAndGet(); return null; };
        BossOwnershipMarker marker = new FakeOwnershipMarker();
        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, () -> true, () -> java.util.List.of());

        BossSummonSubCommand cmd = new BossSummonSubCommand(null, registry, manager,
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()));

        Player player = mockPlayer("test", mockWorld("w"), new Location(null, 0, 0, 0));
        cmd.execute(player, new String[]{"nonexistent_boss"});

        assertEquals(0, spawnCount.get(), "Unknown boss should not trigger spawn");
    }

    @Test
    void testDisabledBossRejected() throws Exception {
        BossConfigRegistry registry = new BossConfigRegistry();
        BossConfig disabled = makeConfig("disabled_boss", EntityType.ZOMBIE, false);
        registry.register(disabled);
        java.util.concurrent.atomic.AtomicInteger spawnCount = new java.util.concurrent.atomic.AtomicInteger(0);
        BossSpawnOperation spawnOp = (c, l) -> { spawnCount.incrementAndGet(); return null; };
        BossOwnershipMarker marker = new FakeOwnershipMarker();
        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, () -> true, () -> java.util.List.of());

        BossSummonSubCommand cmd = new BossSummonSubCommand(null, registry, manager,
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()));

        Player player = mockPlayer("test", mockWorld("w"), new Location(null, 0, 0, 0));
        cmd.execute(player, new String[]{"disabled_boss"});

        assertEquals(0, spawnCount.get(), "Disabled boss should not trigger spawn");
    }

    @Test
    void testValidBossSpawned() throws Exception {
        BossConfigRegistry registry = new BossConfigRegistry();
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        registry.register(config);

        UUID uuid = UUID.randomUUID();
        Location playerLoc = new Location(mockWorld("test_world"), 100, 64, 100);
        boolean[] valid = { true };
        Mob mob = mockMob(uuid, playerLoc, valid);
        BossInstance instance = new BossInstance(uuid, config.id(), config, mob, playerLoc);

        java.util.concurrent.atomic.AtomicInteger spawnCount = new java.util.concurrent.atomic.AtomicInteger(0);
        java.util.concurrent.atomic.AtomicReference<BossConfig> lastConfig = new java.util.concurrent.atomic.AtomicReference<>();
        java.util.concurrent.atomic.AtomicReference<Location> lastLocation = new java.util.concurrent.atomic.AtomicReference<>();
        BossSpawnOperation spawnOp = (c, l) -> {
            spawnCount.incrementAndGet();
            lastConfig.set(c);
            lastLocation.set(l);
            return instance.entity();
        };

        java.util.concurrent.atomic.AtomicInteger teleportCount = new java.util.concurrent.atomic.AtomicInteger(0);
        java.util.List<String> sentMessages = new java.util.ArrayList<>();
        World world = mockWorld("test_world");
        Player player = (Player) Proxy.newProxyInstance(
            Player.class.getClassLoader(),
            new Class<?>[]{ Player.class },
            (proxy, method, args) -> {
                String n = method.getName();
                switch (n) {
                    case "getName": return "test";
                    case "getLocation": return playerLoc;
                    case "getWorld": return world;
                    case "hasPermission":
                        String perm = (String) args[0];
                        return perm.equals("eventforge.boss.summon");
                    case "sendMessage":
                        if (args != null && args.length > 0) {
                            sentMessages.add(args[0].toString());
                        }
                        return null;
                    case "teleport":
                        teleportCount.incrementAndGet();
                        return null;
                    default:
                        Class<?> rt = method.getReturnType();
                        if (rt == boolean.class || rt == Boolean.class) return false;
                        if (rt == int.class || rt == Integer.class) return 0;
                        if (rt == double.class || rt == Double.class) return 0.0;
                        if (rt == float.class || rt == Float.class) return 0.0f;
                        if (rt == long.class || rt == Long.class) return 0L;
                        if (rt == void.class) return null;
                        return null;
                }
            }
        );

        BossOwnershipMarker marker = new FakeOwnershipMarker();
        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, () -> true, () -> java.util.List.of());

        BossSummonSubCommand cmd = new BossSummonSubCommand(null, registry, manager,
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()));

        cmd.execute(player, new String[]{"test_boss"});

        assertEquals(1, spawnCount.get());
        assertEquals(config.id().value(), lastConfig.get().id().value());
        assertNotNull(lastLocation.get());
        assertEquals(world.getName(), lastLocation.get().getWorld().getName());
        assertNotNull(manager.getInstance(uuid));
        assertEquals(uuid, manager.getInstance(uuid).entityUuid());
        Location expectedSpawn = lastLocation.get();
        assertEquals(100.0, expectedSpawn.getX(), 0.001);
        assertEquals(64.0, expectedSpawn.getY(), 0.001);
        assertEquals(102.0, expectedSpawn.getZ(), 0.001);
        assertEquals(0, teleportCount.get(), "Player should not be teleported");
        assertTrue(sentMessages.stream().anyMatch(m -> m.contains("Summoned boss")),
            "Success message should be sent");
        assertTrue(sentMessages.stream().anyMatch(m -> m.contains(uuid.toString())),
            "Instance UUID should be in response");
    }

    @Test
    void testSpawnFailureProducesFailureResponse() throws Exception {
        BossConfigRegistry registry = new BossConfigRegistry();
        BossConfig config = makeConfig("test_boss", EntityType.ZOMBIE, true);
        registry.register(config);

        java.util.concurrent.atomic.AtomicInteger spawnCount = new java.util.concurrent.atomic.AtomicInteger(0);
        BossSpawnOperation spawnOp = (c, l) -> { spawnCount.incrementAndGet(); throw new RuntimeException("Spawn failed"); };
        BossOwnershipMarker marker = new FakeOwnershipMarker();
        BossManager manager = new BossManager(
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()),
            spawnOp, marker, () -> true, () -> java.util.List.of());

        BossSummonSubCommand cmd = new BossSummonSubCommand(null, registry, manager,
            new com.eventforge.util.EventForgeLogger(java.util.logging.Logger.getGlobal()));

        World world = mockWorld("test_world");
        List<String> sentMessages = new java.util.ArrayList<>();
        Player player = (Player) Proxy.newProxyInstance(
            Player.class.getClassLoader(),
            new Class<?>[]{ Player.class },
            (proxy, method, args) -> {
                String n = method.getName();
                switch (n) {
                    case "getName": return "test";
                    case "getLocation": return new Location(world, 100, 64, 100);
                    case "getWorld": return world;
                    case "hasPermission":
                        String perm = (String) args[0];
                        return perm.equals("eventforge.boss.summon");
                    case "sendMessage":
                        if (args != null && args.length > 0) {
                            sentMessages.add(args[0].toString());
                        }
                        return null;
                    default:
                        Class<?> rt = method.getReturnType();
                        if (rt == boolean.class || rt == Boolean.class) return false;
                        if (rt == int.class || rt == Integer.class) return 0;
                        if (rt == double.class || rt == Double.class) return 0.0;
                        if (rt == float.class || rt == Float.class) return 0.0f;
                        if (rt == long.class || rt == Long.class) return 0L;
                        if (rt == void.class) return null;
                        return null;
                }
            }
        );

        cmd.execute(player, new String[]{"test_boss"});

        // Spawn operation invoked exactly once
        assertEquals(1, spawnCount.get(), "Spawn operation should be invoked exactly once");
        // A failure response is sent
        assertFalse(sentMessages.isEmpty(), "Failure response should be sent");
        // The response identifies the requested boss
        assertTrue(sentMessages.stream().anyMatch(m -> m.contains("test_boss")),
            "Failure response should mention the boss name");
        // No success message is sent
        assertFalse(sentMessages.stream().anyMatch(m -> m.contains("Summoned boss")),
            "No success message should be sent");
        // No BossInstance is registered
        assertNull(manager.getInstance(UUID.randomUUID()), "No instance should be registered after failure");
        assertEquals(0, manager.getActiveCount(), "No active instances after failure");
    }

    @Test
    void testTabCompletionRequiresPermission() {
        BossConfigRegistry registry = new BossConfigRegistry();
        BossConfig config = makeConfig("zombie_boss", EntityType.ZOMBIE, true);
        registry.register(config);
        BossSummonSubCommand cmd = new CommandStub(registry);

        // Sender without permission
        var result = cmd.tabComplete(mockConsoleSender(), new String[]{"z"});
        assertTrue(result.isEmpty(), "Tab completion should be empty without permission");

        // Sender with permission
        var result2 = cmd.tabComplete(mockSenderWithPermission(), new String[]{"z"});
        assertTrue(result2.contains("zombie_boss"), "Tab completion should suggest with permission");
    }

    @Test
    void testTabCompletionFiltersByPrefix() {
        BossConfigRegistry registry = new BossConfigRegistry();
        BossConfig c1 = makeConfig("zombie_boss", EntityType.ZOMBIE, true);
        BossConfig c2 = makeConfig("skeleton_boss", EntityType.SKELETON, true);
        registry.register(c1);
        registry.register(c2);
        BossSummonSubCommand cmd = new CommandStub(registry);

        var result = cmd.tabComplete(mockSenderWithPermission(), new String[]{"zom"});
        assertTrue(result.contains("zombie_boss"));
        assertFalse(result.contains("skeleton_boss"));
    }

    @Test
    void testTabCompletionExcludesDisabled() {
        BossConfigRegistry registry = new BossConfigRegistry();
        BossConfig enabled = makeConfig("enabled_boss", EntityType.ZOMBIE, true);
        BossConfig disabled = makeConfig("disabled_boss", EntityType.ZOMBIE, false);
        registry.register(enabled);
        registry.register(disabled);
        BossSummonSubCommand cmd = new CommandStub(registry);

        var result = cmd.tabComplete(mockSenderWithPermission(), new String[]{"dis"});
        assertFalse(result.contains("disabled_boss"), "Disabled boss should not be suggested");
    }

    @Test
    void testNullSenderTabCompletionReturnsEmpty() {
        BossConfigRegistry registry = new BossConfigRegistry();
        BossConfig config = makeConfig("zombie_boss", EntityType.ZOMBIE, true);
        registry.register(config);
        BossSummonSubCommand cmd = new CommandStub(registry);

        var result = cmd.tabComplete(null, new String[]{"z"});
        assertTrue(result.isEmpty(), "Null sender should not get suggestions");
    }

    static class CommandStub extends BossSummonSubCommand {
        CommandStub() {
            this(new BossConfigRegistry());
        }

        CommandStub(BossConfigRegistry registry) {
            super(null, registry, null, new com.eventforge.util.EventForgeLogger(
                java.util.logging.Logger.getGlobal()));
        }
    }
}
package com.eventforge.boss;

import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BossSummonSubCommandTest {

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
    void testTabCompletionEmptyArgs() {
        BossSummonSubCommand cmd = new CommandStub();
        var result = cmd.tabComplete(null, new String[]{});
        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void testTabCompletionWithPrefix() {
        BossConfigRegistry registry = new BossConfigRegistry();
        BossConfig config = makeConfig("zombie_boss", EntityType.ZOMBIE, true);
        registry.register(config);
        BossSummonSubCommand cmd = new CommandStub(registry);
        var result = cmd.tabComplete(null, new String[]{"z"});
        assertNotNull(result);
        assertTrue(result.contains("zombie_boss"));
    }

    @Test
    void testTabCompletionExcludesDisabled() {
        BossConfigRegistry registry = new BossConfigRegistry();
        BossConfig disabled = makeConfig("disabled_boss", EntityType.ZOMBIE, false);
        registry.register(disabled);
        BossSummonSubCommand cmd = new CommandStub(registry);
        var result = cmd.tabComplete(null, new String[]{"dis"});
        assertNotNull(result);
        assertFalse(result.contains("disabled_boss"));
    }

    private static BossConfig makeConfig(String id, EntityType type, boolean enabled) {
        return new BossConfig(
            1, BossId.of(id), enabled, "<red>Test", true,
            "test", type, 100.0, java.util.List.of()
        );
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
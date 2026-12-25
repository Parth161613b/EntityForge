package com.eventforge.boss;

import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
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
    void testTabCompletion() {
        BossSummonSubCommand cmd = new CommandStub();
        // Empty args returns empty list without touching registry
        var result = cmd.tabComplete(null, new String[]{});
        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    // Stub classes
    static class CommandStub extends BossSummonSubCommand {
        CommandStub() {
            super(null, null, null, new com.eventforge.util.EventForgeLogger(
                java.util.logging.Logger.getGlobal()));
        }
    }
}
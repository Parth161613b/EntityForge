package com.eventforge.boss;

import com.eventforge.command.EventForgeCommand;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.eventforge.util.EventForgeLogger;

import java.nio.file.Files;
import java.util.List;
import java.nio.file.Path;
import java.nio.file.LinkOption;

import static org.junit.jupiter.api.Assertions.*;

class BossCreateSubCommandTest {

    @TempDir
    Path tempDir;

    private BossConfigLoader loader;
    private BossConfigRegistry registry;
    private BossCommand bossCommand;
    private BossCreateSubCommand createCommand;
    private TestCommandSender sender;

    @BeforeEach
    void setUp() {
        Path bossDir = tempDir.resolve("EntityForge").resolve("Boss");
        loader = new BossConfigLoader(bossDir,
                new EventForgeLogger(java.util.logging.Logger.getGlobal()));
        registry = new BossConfigRegistry();
        bossCommand = new BossCommand(null, loader, registry,
                new EventForgeLogger(java.util.logging.Logger.getGlobal()));
        createCommand = new BossCreateSubCommand(bossCommand);
        sender = new TestCommandSender();
    }

    // ========== COMMAND BEHAVIOR ==========

    @Test
    void testValidBossCreation() throws Exception {
        sender.setHasPermission("eventforge.boss.admin", true);
        createCommand.execute(sender, new String[]{"test_boss"});
        assertTrue(sender.getMessages().stream()
                .anyMatch(m -> m.contains("created successfully")));
        assertTrue(registry.contains(BossId.of("test_boss")));
    }

    @Test
    void testUppercaseNormalization() throws Exception {
        sender.setHasPermission("eventforge.boss.admin", true);
        createCommand.execute(sender, new String[]{"AncientGuardian"});
        assertTrue(registry.contains(BossId.of("ancientguardian")));
    }

    @Test
    void testMissingArgument() throws Exception {
        sender.setHasPermission("eventforge.boss.admin", true);
        createCommand.execute(sender, new String[]{});
        assertTrue(sender.getMessages().stream()
                .anyMatch(m -> m.contains("Usage")));
    }

    @Test
    void testExtraArguments() throws Exception {
        sender.setHasPermission("eventforge.boss.admin", true);
        createCommand.execute(sender, new String[]{"boss1", "boss2"});
        assertTrue(sender.getMessages().stream()
                .anyMatch(m -> m.contains("Usage")));
    }

    @Test
    void testInvalidName() throws Exception {
        sender.setHasPermission("eventforge.boss.admin", true);
        createCommand.execute(sender, new String[]{"invalid name"});
        assertTrue(sender.getMessages().stream()
                .anyMatch(m -> m.contains("Invalid")));
    }

    @Test
    void testPathTraversal() throws Exception {
        sender.setHasPermission("eventforge.boss.admin", true);
        createCommand.execute(sender, new String[]{"../boss"});
        assertTrue(sender.getMessages().stream()
                .anyMatch(m -> m.contains("Invalid")));
    }

    @Test
    void testDuplicateId() throws Exception {
        sender.setHasPermission("eventforge.boss.admin", true);
        createCommand.execute(sender, new String[]{"dup_boss"});
        createCommand.execute(sender, new String[]{"dup_boss"});
        assertTrue(sender.getMessages().stream()
                .anyMatch(m -> m.contains("already exists")));
    }

    @Test
    void testUnauthorized() throws Exception {
        createCommand.execute(sender, new String[]{"test_boss"});
        assertTrue(sender.getMessages().stream()
                .anyMatch(m -> m.contains("permission")));
    }

    // ========== DIRECT WRITER INPUT VALIDATION (via command) ==========

    @Test
    void testLeadingWhitespace() throws Exception {
        sender.setHasPermission("eventforge.boss.admin", true);
        createCommand.execute(sender, new String[]{" test"});
        assertTrue(sender.getMessages().stream()
                .anyMatch(m -> m.contains("whitespace")));
    }

    @Test
    void testTrailingWhitespace() throws Exception {
        sender.setHasPermission("eventforge.boss.admin", true);
        createCommand.execute(sender, new String[]{"test "});
        assertTrue(sender.getMessages().stream()
                .anyMatch(m -> m.contains("whitespace")));
    }

    @Test
    void testSlashInName() throws Exception {
        sender.setHasPermission("eventforge.boss.admin", true);
        createCommand.execute(sender, new String[]{"boss/name"});
        assertTrue(sender.getMessages().stream()
                .anyMatch(m -> m.contains("Invalid")));
    }

    @Test
    void testBackslashInName() throws Exception {
        sender.setHasPermission("eventforge.boss.admin", true);
        createCommand.execute(sender, new String[]{"boss\\name"});
        assertTrue(sender.getMessages().stream()
                .anyMatch(m -> m.contains("Invalid")));
    }

    @Test
    void testInvalidPunctuation() throws Exception {
        sender.setHasPermission("eventforge.boss.admin", true);
        createCommand.execute(sender, new String[]{"boss.name"});
        assertTrue(sender.getMessages().stream()
                .anyMatch(m -> m.contains("Invalid")));
    }

    @Test
    void testEmptyName() throws Exception {
        sender.setHasPermission("eventforge.boss.admin", true);
        createCommand.execute(sender, new String[]{""});
        assertTrue(sender.getMessages().stream()
                .anyMatch(m -> m.contains("Usage") || m.contains("Invalid")));
    }

    @Test
    void testOverLengthName() throws Exception {
        sender.setHasPermission("eventforge.boss.admin", true);
        String longName = "a".repeat(33);
        createCommand.execute(sender, new String[]{longName});
        assertTrue(sender.getMessages().stream()
                .anyMatch(m -> m.contains("Invalid")));
    }

    // ========== EXISTING FILE PROTECTION ==========

    @Test
    void testExistingFileRejected() throws Exception {
        sender.setHasPermission("eventforge.boss.admin", true);
        createCommand.execute(sender, new String[]{"existing_file"});
        assertTrue(registry.contains(BossId.of("existing_file")));

        // Try again - should be rejected
        createCommand.execute(sender, new String[]{"existing_file"});
        assertTrue(sender.getMessages().stream()
                .anyMatch(m -> m.contains("already exists")));
    }

    @Test
    void testExistingFileContentUnchanged() throws Exception {
        sender.setHasPermission("eventforge.boss.admin", true);
        createCommand.execute(sender, new String[]{"preserve_me"});

        Path file = loader.getBossDir().resolve("preserve_me.yml");
        List<String> original = Files.readAllLines(file);
        String originalContent = String.join("\n", original);

        // Try again
        createCommand.execute(sender, new String[]{"preserve_me"});

        List<String> after = Files.readAllLines(file);
        String afterContent = String.join("\n", after);
        assertEquals(originalContent, afterContent);
    }

    @Test
    void testConsoleSenderSupported() throws Exception {
        // isPlayerOnly returns false, so console can execute
        assertFalse(createCommand.isPlayerOnly());
        sender.setHasPermission("eventforge.boss.admin", true);
        createCommand.execute(sender, new String[]{"console_boss"});
        assertTrue(registry.contains(BossId.of("console_boss")));
    }

    @Test
    void testCorrectPermission() {
        assertEquals("eventforge.boss.admin", createCommand.getPermission());
    }

    @Test
    void testCommandMetadata() {
        assertEquals("create", createCommand.getName());
        assertEquals(1, createCommand.getMinArgs());
    }

    static class TestCommandSender implements CommandSender {
        private final java.util.List<String> messages = new java.util.ArrayList<>();
        private boolean hasPermission = false;

        @Override
        public void sendMessage(String message) { messages.add(message); }

        @Override
        public void sendMessage(String[] messages) {
            for (String m : messages) this.messages.add(m);
        }

        @Override
        public void sendMessage(java.util.UUID uuid, String message) {
            messages.add(message);
        }

        @Override
        public void sendMessage(java.util.UUID uuid, String... messages) {
            for (String m : messages) this.messages.add(m);
        }

        public java.util.List<String> getMessages() { return messages; }

        public void setHasPermission(String perm, boolean has) { this.hasPermission = has; }

        @Override
        public boolean hasPermission(String perm) { return hasPermission; }

        @Override
        public boolean hasPermission(org.bukkit.permissions.Permission perm) { return hasPermission; }

        @Override
        public boolean isOp() { return false; }

        @Override
        public void setOp(boolean op) { }

        public String getName() { return "TestSender"; }

        public org.bukkit.entity.Player getPlayer() { return null; }

        @Override
        public net.kyori.adventure.text.Component name() {
            return net.kyori.adventure.text.Component.text("TestSender");
        }

        @Override
        public org.bukkit.command.CommandSender.Spigot spigot() { return null; }

        @Override
        public org.bukkit.Server getServer() { return null; }

        @Override
        public java.util.Set<org.bukkit.permissions.PermissionAttachmentInfo> getEffectivePermissions() {
            return new java.util.HashSet<>();
        }

        @Override
        public void recalculatePermissions() { }

        @Override
        public void removeAttachment(org.bukkit.permissions.PermissionAttachment attachment) { }

        public org.bukkit.permissions.PermissionAttachment addAttachment(org.bukkit.plugin.Plugin plugin) { return null; }

        public org.bukkit.permissions.PermissionAttachment addAttachment(org.bukkit.plugin.Plugin plugin, String name, boolean value) { return null; }

        public org.bukkit.permissions.PermissionAttachment addAttachment(org.bukkit.plugin.Plugin plugin, String name, boolean value, int index) { return null; }

        public org.bukkit.permissions.PermissionAttachment addAttachment(org.bukkit.plugin.Plugin plugin, String name) { return null; }

        public org.bukkit.permissions.PermissionAttachment addAttachment(org.bukkit.plugin.Plugin plugin, int index) { return null; }

        public org.bukkit.permissions.PermissionAttachment addAttachment(String name, boolean value) { return null; }

        public org.bukkit.permissions.PermissionAttachment addAttachment(String name) { return null; }

        public void clearAttachments() { }

        public org.bukkit.permissions.PermissionAttachment getAttachment(org.bukkit.plugin.Plugin plugin, String name) { return null; }

        public java.util.Collection<org.bukkit.permissions.PermissionAttachment> getAttachments() { return new java.util.ArrayList<>(); }

        public boolean isPermissionSet(String name) { return false; }

        public boolean isPermissionSet(org.bukkit.permissions.Permission perm) { return false; }

        public void resetPermissions(String name) { }
    }
}

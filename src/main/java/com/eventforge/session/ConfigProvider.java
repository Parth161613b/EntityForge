package com.eventforge.session;

/**
 * Injectable provider for configuration values.
 * <p>
 * Production wraps {@link org.bukkit.plugin.java.JavaPlugin#getConfig()}.
 * Tests use a fake that returns controlled values.
 */
@FunctionalInterface
public interface ConfigProvider {
    int getGlobalSessionLimit();
}
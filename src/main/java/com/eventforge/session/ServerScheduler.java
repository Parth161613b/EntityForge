package com.eventforge.session;

/**
 * Injectable scheduler for running tasks on the Paper server thread.
 * <p>
 * Production wraps {@link org.bukkit.Bukkit#getScheduler()#runTask(org.bukkit.plugin.Plugin, Runnable)}.
 * Tests use a fake that executes synchronously for deterministic behavior.
 */
@FunctionalInterface
public interface ServerScheduler {
    void runTask(Runnable task);
}
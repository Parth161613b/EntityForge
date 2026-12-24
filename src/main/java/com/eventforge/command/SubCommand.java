package com.eventforge.command;

import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Base interface for all /ef subcommands.
 */
public interface SubCommand {

    /**
     * Returns the command name (e.g., "help", "version", "reload").
     *
     * @return command name
     */
    String getName();

    /**
     * Returns the permission required to use this command, or null if no permission is required.
     *
     * @return permission string or null
     */
    String getPermission();

    /**
     * Returns whether this command can only be executed by players.
     *
     * @return true if player-only
     */
    boolean isPlayerOnly();

    /**
     * Returns the minimum number of arguments required (after the subcommand name).
     *
     * @return minimum argument count
     */
    int getMinArgs();

    /**
     * Returns the usage string for this subcommand (after /ef <name>).
     *
     * @return usage string
     */
    String getUsage();

    /**
     * Executes the subcommand.
     *
     * @param sender command sender
     * @param args   arguments after the subcommand name
     * @throws Exception if execution fails
     */
    void execute(CommandSender sender, String[] args) throws Exception;

    /**
     * Provides tab completion suggestions.
     *
     * @param sender command sender
     * @param args   arguments after the subcommand name
     * @return list of suggestions
     */
    @NotNull
    List<String> tabComplete(CommandSender sender, String[] args);
}
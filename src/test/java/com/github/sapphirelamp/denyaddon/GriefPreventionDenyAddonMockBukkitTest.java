package com.github.sapphirelamp.denyaddon;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GriefPreventionDenyAddonMockBukkitTest
{
    @TempDir
    Path temporaryDirectory;

    private ServerMock server;
    private GriefPreventionDenyAddon plugin;
    private DenyTrustCommand commandHandler;

    @BeforeEach
    void setUp() throws Exception
    {
        server = MockBukkit.mock();
        plugin = MockBukkit.load(GriefPreventionDenyAddon.class);
        DenyTrustStore store = new DenyTrustStore(
                temporaryDirectory.resolve("denied-players.yml"),
                Logger.getLogger("mockbukkit-test"));
        commandHandler = new DenyTrustCommand(plugin, store);
    }

    @AfterEach
    void tearDown()
    {
        MockBukkit.unmock();
    }

    @Test
    void loadsAndDisablesWhenGriefPreventionIsMissing()
    {
        assertNotNull(plugin);
        assertFalse(plugin.isEnabled());
    }

    @Test
    void requiresAnInGameSender()
    {
        Command command = testCommand("denytrust");

        assertTrue(commandHandler.onCommand(server.getConsoleSender(), command, "denytrust", new String[]{"Steve"}));
    }

    @Test
    void returnsUsageForAnIncorrectArgumentCount()
    {
        PlayerMock player = server.addPlayer("Alex");

        assertFalse(commandHandler.onCommand(
                player,
                testCommand("denytrust"),
                "denytrust",
                new String[0]));
    }

    @Test
    void rejectsInvalidPlayerNamesBeforeLookingForAClaim()
    {
        PlayerMock player = server.addPlayer("Alex");

        assertTrue(commandHandler.onCommand(
                player,
                testCommand("denytrust"),
                "denytrust",
                new String[]{"invalid-name"}));
    }

    @Test
    void tabCompletesOnlinePlayerNames()
    {
        server.addPlayer("Steve");
        server.addPlayer("Steven");
        server.addPlayer("Alex");

        List<String> completions = commandHandler.onTabComplete(
                server.addPlayer("Owner"),
                testCommand("denytrust"),
                "denytrust",
                new String[]{"st"});

        assertTrue(completions.contains("Steve"));
        assertTrue(completions.contains("Steven"));
        assertFalse(completions.contains("Alex"));
    }

    private static Command testCommand(String name)
    {
        return new Command(name)
        {
            @Override
            public boolean execute(CommandSender sender, String commandLabel, String[] args)
            {
                return true;
            }
        };
    }
}

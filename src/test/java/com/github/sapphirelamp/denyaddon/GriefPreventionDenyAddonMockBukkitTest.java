package com.github.sapphirelamp.denyaddon;

import me.ryanhamshire.GriefPrevention.Claim;
import me.ryanhamshire.GriefPrevention.ClaimPermission;
import me.ryanhamshire.GriefPrevention.events.ClaimPermissionCheckEvent;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.bukkit.plugin.PluginDescriptionFile;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.jar.JarFile;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GriefPreventionDenyAddonMockBukkitTest
{
    @TempDir
    Path temporaryDirectory;

    private ServerMock server;
    private GriefPreventionDenyAddon plugin;
    private DenyTrustCommand commandHandler;
    private DenyTrustStore store;

    @BeforeEach
    void setUp() throws Exception
    {
        server = MockBukkit.mock();
        try (JarFile griefPreventionJar = new JarFile("target/test-plugins/GriefPrevention.jar"))
        {
            var pluginDescriptionEntry = griefPreventionJar.getEntry("plugin.yml");
            assertNotNull(pluginDescriptionEntry);
            try (InputStream pluginDescriptionStream = griefPreventionJar.getInputStream(pluginDescriptionEntry))
            {
                PluginDescriptionFile pluginDescription = new PluginDescriptionFile(pluginDescriptionStream);
                assertEquals("GriefPrevention", pluginDescription.getName());
                MockBukkit.createMockPlugin(pluginDescription.getName(), pluginDescription.getVersion());
            }
        }
        plugin = MockBukkit.load(GriefPreventionDenyAddon.class);
        store = new DenyTrustStore(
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
    void enablesWhenGriefPreventionIsInstalled()
    {
        assertNotNull(plugin);
        assertTrue(plugin.isEnabled());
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
                new String[]{"invalid name"}));
    }

    @Test
    void acceptsGeyserPlayerNamesWithSymbols()
    {
        assertTrue(DenyTrustCommand.isValidPlayerName(".Bedrock.Player"));
        assertTrue(DenyTrustCommand.isValidPlayerName("Bedrock-Player"));
        assertTrue(DenyTrustCommand.isValidPlayerName("0123456789abcdefghijklmnopqrstuv"));
        assertFalse(DenyTrustCommand.isValidPlayerName("invalid name"));
        assertFalse(DenyTrustCommand.isValidPlayerName("0123456789abcdefghijklmnopqrstuvw"));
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

    @Test
    void inheritsDenyFromAnyUnrestrictedAncestor() throws Exception
    {
        UUID deniedPlayer = UUID.randomUUID();
        Claim grandparent = testClaim(1L, null, false);
        Claim parent = testClaim(2L, grandparent, false);
        Claim subclaim = testClaim(3L, parent, false);
        store.add(grandparent.getID(), deniedPlayer);

        ClaimPermissionCheckEvent event = permissionCheck(subclaim, deniedPlayer);

        assertNotNull(event.getDenialReason());
    }

    @Test
    void restrictSubclaimStopsAncestorDenyButKeepsItsOwnDeny() throws Exception
    {
        UUID deniedPlayer = UUID.randomUUID();
        Claim parent = testClaim(4L, null, false);
        Claim subclaim = testClaim(5L, parent, true);
        store.add(parent.getID(), deniedPlayer);

        ClaimPermissionCheckEvent inheritedCheck = permissionCheck(subclaim, deniedPlayer);
        assertNull(inheritedCheck.getDenialReason());

        store.add(subclaim.getID(), deniedPlayer);
        ClaimPermissionCheckEvent localCheck = permissionCheck(subclaim, deniedPlayer);
        assertNotNull(localCheck.getDenialReason());
    }

    private ClaimPermissionCheckEvent permissionCheck(Claim claim, UUID playerId)
    {
        ClaimPermissionCheckEvent event = new ClaimPermissionCheckEvent(
                playerId, claim, ClaimPermission.Edit, null);
        new DenyTrustListener(plugin, store, Logger.getLogger("mockbukkit-test"), plugin.messages())
                .onClaimPermissionCheck(event);
        return event;
    }

    private static Claim testClaim(long id, Claim parent, boolean restrictSubclaims) throws Exception
    {
        var constructor = Claim.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        @SuppressWarnings("null")
        Claim claim = constructor.newInstance();

        Field idField = Claim.class.getDeclaredField("id");
        idField.setAccessible(true);
        idField.set(claim, id);

        claim.parent = parent;
        claim.setSubclaimRestrictions(restrictSubclaims);
        return claim;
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

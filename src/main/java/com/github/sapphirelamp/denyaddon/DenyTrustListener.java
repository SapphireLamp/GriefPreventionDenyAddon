package com.github.sapphirelamp.denyaddon;

import me.ryanhamshire.GriefPrevention.Claim;
import me.ryanhamshire.GriefPrevention.ClaimPermission;
import me.ryanhamshire.GriefPrevention.GriefPrevention;
import me.ryanhamshire.GriefPrevention.events.ClaimDeletedEvent;
import me.ryanhamshire.GriefPrevention.events.ClaimPermissionCheckEvent;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;

import java.io.IOException;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * Handles GriefPrevention events for claim deny-list enforcement and cleanup.
 */
final class DenyTrustListener implements Listener
{
    /** The owning plugin, used to schedule output after GriefPrevention handles a command. */
    private final GriefPreventionDenyAddon plugin;
    /** The deny-list data store. */
    private final DenyTrustStore store;
    /** The plugin logger. */
    private final Logger logger;
    /** The localized denial messages. */
    private final MessageManager messages;

    /**
     * Creates a deny-trust event listener.
     *
     * @param plugin the owning plugin
     * @param store the deny-list data store
     * @param logger the plugin logger
     * @param messages the localized message manager
     */
    DenyTrustListener(GriefPreventionDenyAddon plugin, DenyTrustStore store, Logger logger, MessageManager messages)
    {
        this.plugin = plugin;
        this.store = store;
        this.logger = logger;
        this.messages = messages;
    }

    /**
     * Appends this add-on's denied players after GriefPrevention handles {@code /trustlist}.
     *
     * @param event the player's command event
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerCommandPreprocess(PlayerCommandPreprocessEvent event)
    {
        String message = event.getMessage();
        if (!message.startsWith("/") || message.length() == 1)
        {
            return;
        }

        String commandName = message.substring(1).split("\\s+", 2)[0];
        int namespaceSeparator = commandName.lastIndexOf(':');
        if (namespaceSeparator >= 0)
        {
            commandName = commandName.substring(namespaceSeparator + 1);
        }
        if (!commandName.equalsIgnoreCase("trustlist"))
        {
            return;
        }

        Player player = event.getPlayer();
        Claim claim = GriefPrevention.instance.dataStore.getClaimAt(player.getLocation(), true, null);
        if (claim == null || claim.getID() == null
                || claim.checkPermission(player, ClaimPermission.Manage, null) != null)
        {
            return;
        }

        Long claimId = claim.getID();
        Bukkit.getScheduler().runTask(plugin, () -> sendDeniedPlayers(player, claimId));
    }

    /**
     * Sends denied player names for the claim, if it is still the player's current manageable claim.
     *
     * @param player the player who ran {@code /trustlist}
     * @param claimId the claim identifier captured when the command was run
     */
    private void sendDeniedPlayers(Player player, Long claimId)
    {
        if (!player.isOnline())
        {
            return;
        }

        Claim claim = GriefPrevention.instance.dataStore.getClaimAt(player.getLocation(), true, null);
        if (claim == null || !Objects.equals(claim.getID(), claimId)
                || claim.checkPermission(player, ClaimPermission.Manage, null) != null)
        {
            return;
        }

        Set<UUID> deniedPlayers = store.getDeniedPlayers(claimId);
        if (deniedPlayers.isEmpty())
        {
            return;
        }

        String playerNames = deniedPlayers.stream()
                .map(playerId ->
                {
                    String playerName = Bukkit.getOfflinePlayer(playerId).getName();
                    return playerName == null ? playerId.toString() : playerName;
                })
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .collect(Collectors.joining(" "));
        player.sendMessage(ChatColor.RED + messages.get("deny-list.players", playerNames));
        player.sendMessage(ChatColor.RED + messages.get("deny-list.label"));
    }

    /**
     * Applies deny-list restrictions to claim permission checks.
     *
     * @param event the claim permission check event
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onClaimPermissionCheck(ClaimPermissionCheckEvent event)
    {
        if (event.getDenialReason() != null)
        {
            return;
        }

        Claim claim = event.getClaim();
        UUID playerId = event.getCheckedUUID();
        Player player = event.getCheckedPlayer();
        if (isOwnerOrAdministratorBypass(claim, player, playerId, event.getRequiredPermission()))
        {
            return;
        }

        for (Claim currentClaim = claim; currentClaim != null; currentClaim = currentClaim.parent)
        {
            Long claimId = currentClaim.getID();
            if (claimId != null && store.contains(claimId, playerId))
            {
                event.setDenialReason(() -> messages.get("denial.reason"));
                return;
            }

            if (currentClaim.getSubclaimRestrictions())
            {
                return;
            }
        }
    }

    /**
     * Removes stored deny-list data when a claim is deleted.
     *
     * @param event the claim deletion event
     */
    @EventHandler
    public void onClaimDeleted(ClaimDeletedEvent event)
    {
        try
        {
            store.removeClaim(event.getClaim().getID());
        }
        catch (IOException exception)
        {
            logger.log(Level.SEVERE, "Could not remove deny data for deleted claim "
                    + event.getClaim().getID() + ".", exception);
        }
    }

    /**
     * Determines whether an owner or administrator bypasses deny-list restrictions.
     *
     * @param claim the claim being checked
     * @param player the player being checked, or {@code null} if no player is available
     * @param playerId the unique identifier of the player
     * @param permission the permission being checked
     * @return {@code true} if the player may bypass the deny list; otherwise {@code false}
     */
    private boolean isOwnerOrAdministratorBypass(
            Claim claim,
            Player player,
            UUID playerId,
            ClaimPermission permission)
    {
        if (playerId == null)
        {
            return false;
        }

        if (playerId.equals(claim.getOwnerID()))
        {
            return true;
        }

        if (player == null)
        {
            return false;
        }

        if (claim.isAdminClaim() && player.hasPermission("griefprevention.adminclaims"))
        {
            return true;
        }

        if (permission == ClaimPermission.Edit && player.hasPermission("griefprevention.deleteclaims"))
        {
            return true;
        }

        return player.hasPermission("griefprevention.ignoreclaims")
                && GriefPrevention.instance.dataStore.getPlayerData(playerId).ignoreClaims;
    }
}

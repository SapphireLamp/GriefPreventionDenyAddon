package com.github.sapphirelamp.denyaddon;

import me.ryanhamshire.GriefPrevention.Claim;
import me.ryanhamshire.GriefPrevention.ClaimPermission;
import me.ryanhamshire.GriefPrevention.GriefPrevention;
import me.ryanhamshire.GriefPrevention.events.ClaimDeletedEvent;
import me.ryanhamshire.GriefPrevention.events.ClaimPermissionCheckEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import java.io.IOException;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Handles GriefPrevention events for claim deny-list enforcement and cleanup.
 */
final class DenyTrustListener implements Listener
{
    /** The deny-list data store. */
    private final DenyTrustStore store;
    /** The plugin logger. */
    private final Logger logger;
    /** The localized denial messages. */
    private final MessageManager messages;

    /**
     * Creates a deny-trust event listener.
     *
     * @param store the deny-list data store
     * @param logger the plugin logger
     * @param messages the localized message manager
     */
    DenyTrustListener(DenyTrustStore store, Logger logger, MessageManager messages)
    {
        this.store = store;
        this.logger = logger;
        this.messages = messages;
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

        if (store.contains(claim.getID(), playerId))
        {
            event.setDenialReason(() -> messages.get("denial.reason"));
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

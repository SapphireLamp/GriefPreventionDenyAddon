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

final class DenyTrustListener implements Listener
{
    private final DenyTrustStore store;
    private final Logger logger;
    private final MessageManager messages;

    DenyTrustListener(DenyTrustStore store, Logger logger, MessageManager messages)
    {
        this.store = store;
        this.logger = logger;
        this.messages = messages;
    }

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

    private boolean isOwnerOrAdministratorBypass(
            Claim claim,
            Player player,
            UUID playerId,
            ClaimPermission permission)
    {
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

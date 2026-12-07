package com.github.sapphirelamp.denyaddon;

import me.ryanhamshire.GriefPrevention.Claim;
import me.ryanhamshire.GriefPrevention.ClaimPermission;
import me.ryanhamshire.GriefPrevention.GriefPrevention;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.profile.PlayerProfile;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.logging.Level;

final class DenyTrustCommand implements CommandExecutor, TabCompleter
{
    private final GriefPreventionDenyAddon plugin;
    private final DenyTrustStore store;
    private final MessageManager messages;

    DenyTrustCommand(GriefPreventionDenyAddon plugin, DenyTrustStore store)
    {
        this.plugin = plugin;
        this.store = store;
        this.messages = plugin.messages();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args)
    {
        if (!(sender instanceof Player player))
        {
            sender.sendMessage(messages.get("command.players-only"));
            return true;
        }

        if (args.length != 1)
        {
            return false;
        }

        if (!args[0].matches("[A-Za-z0-9_]{1,16}"))
        {
            player.sendMessage(messages.get("command.invalid-player-name"));
            return true;
        }

        Claim claim = GriefPrevention.instance.dataStore.getClaimAt(player.getLocation(), false, null);
        if (claim == null)
        {
            player.sendMessage(messages.get("command.not-in-claim"));
            return true;
        }

        Long claimId = claim.getID();
        if (claimId == null)
        {
            player.sendMessage(messages.get("command.missing-claim-id"));
            return true;
        }

        if (claim.checkPermission(player, ClaimPermission.Manage, null) != null)
        {
            player.sendMessage(messages.get("command.no-permission"));
            return true;
        }

        boolean adding = command.getName().equalsIgnoreCase("denytrust");
        Player onlineTarget = Bukkit.getPlayerExact(args[0]);
        if (onlineTarget != null)
        {
            updateDenyList(player, claimId, onlineTarget.getUniqueId(), onlineTarget.getName(), adding);
            return true;
        }

        PlayerProfile profile = Bukkit.createPlayerProfile(args[0]);
        profile.update().whenComplete((updatedProfile, failure) ->
        {
            if (!plugin.isEnabled())
            {
                return;
            }

            Bukkit.getScheduler().runTask(plugin, () ->
            {
                if (failure != null)
                {
                    plugin.getLogger().log(Level.WARNING, "Could not resolve player profile for " + args[0] + ".", failure);
                    player.sendMessage(messages.get("command.profile-search-failed"));
                    return;
                }

                UUID targetId = updatedProfile.getUniqueId();
                if (targetId == null)
                {
                    player.sendMessage(messages.get("command.profile-not-found"));
                    return;
                }

                String targetName = updatedProfile.getName() == null ? args[0] : updatedProfile.getName();
                updateDenyList(player, claimId, targetId, targetName, adding);
            });
        });
        player.sendMessage(messages.get("command.searching"));
        return true;
    }

    private void updateDenyList(Player player, Long claimId, UUID targetId, String targetName, boolean adding)
    {
        if (!player.isOnline())
        {
            return;
        }

        Claim claim = GriefPrevention.instance.dataStore.getClaimAt(player.getLocation(), false, null);
        if (claim == null || !claimId.equals(claim.getID()))
        {
            player.sendMessage(messages.get("command.claim-changed"));
            return;
        }

        if (adding && Objects.equals(claim.getOwnerID(), targetId))
        {
            player.sendMessage(messages.get("command.cannot-deny-owner"));
            return;
        }

        if (claim.checkPermission(player, ClaimPermission.Manage, null) != null)
        {
            player.sendMessage(messages.get("command.no-permission"));
            return;
        }

        try
        {
            boolean changed = adding
                    ? store.add(claimId, targetId)
                    : store.remove(claimId, targetId);
            if (!changed)
            {
                player.sendMessage(messages.get(adding ? "command.already-denied" : "command.not-denied"));
                return;
            }
        }
        catch (IOException exception)
        {
            plugin.getLogger().log(Level.SEVERE, "Could not save the claim deny list.", exception);
            player.sendMessage(messages.get("command.save-failed"));
            return;
        }

        player.sendMessage(messages.get(
                adding ? "command.added" : "command.removed",
                targetName));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args)
    {
        if (args.length != 1)
        {
            return List.of();
        }

        String prefix = args[0].toLowerCase(Locale.ROOT);
        return Bukkit.getOnlinePlayers().stream()
                .map(player -> Objects.requireNonNull(player).getName())
                .filter(name -> name.toLowerCase(Locale.ROOT).startsWith(prefix))
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
    }
}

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

/**
 * Handles the commands that add players to or remove players from a claim's deny list.
 */
final class DenyTrustCommand implements CommandExecutor, TabCompleter
{
    /** The plugin instance. */
    private final GriefPreventionDenyAddon plugin;
    /** The deny-list data store. */
    private final DenyTrustStore store;
    /** The localized command messages. */
    private final MessageManager messages;

    /**
     * Creates a deny-trust command handler.
     *
     * @param plugin the plugin instance
     * @param store the deny-list data store
     */
    DenyTrustCommand(GriefPreventionDenyAddon plugin, DenyTrustStore store)
    {
        this.plugin = plugin;
        this.store = store;
        this.messages = plugin.messages();
    }

    /**
     * Executes a deny-trust command.
     *
     * @param sender the source of the command
     * @param command the command that was executed
     * @param label the command label
     * @param args the command arguments
     * @return {@code true} if the command was handled, or {@code false} if usage should be shown
     */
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

        if (!isValidPlayerName(args[0]))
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

    /**
     * Checks whether a player name is 1-32 characters and contains no whitespace or control characters.
     *
     * @param name the player name to validate
     * @return {@code true} if the name is valid
     */
    static boolean isValidPlayerName(String name)
    {
        return name.matches("[^\\s\\p{Cntrl}]{1,32}");
    }

    /**
     * Adds or removes a player from a claim's deny list after validating the claim and permissions.
     *
     * @param player the player managing the claim
     * @param claimId the identifier of the claim
     * @param targetId the unique identifier of the target player
     * @param targetName the display name of the target player
     * @param adding whether to add the player ({@code true}) or remove the player ({@code false})
     */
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

    /**
     * Provides tab completion for online player names.
     *
     * @param sender the source of the tab completion
     * @param command the command being completed
     * @param alias the command alias used
     * @param args the current command arguments
     * @return matching online player names
     */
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

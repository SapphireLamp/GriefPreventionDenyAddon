package com.github.sapphirelamp.denyaddon;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * Stores and persists the players denied for each GriefPrevention claim.
 */
final class DenyTrustStore
{
    /** The YAML configuration section containing claim deny lists. */
    private static final String CLAIMS_PATH = "claims";

    /** The YAML file used for persistence. */
    private final Path file;
    /** The plugin logger. */
    private final Logger logger;
    /** Denied player IDs grouped by claim ID. */
    private final Map<Long, Set<UUID>> deniedPlayersByClaim = new HashMap<>();

    /**
     * Creates a deny-trust store and loads existing data from disk.
     *
     * @param file the YAML file used for persistence
     * @param logger the plugin logger
     * @throws IOException if the store directory or data file cannot be accessed
     * @throws InvalidConfigurationException if the YAML data is malformed
     */
    DenyTrustStore(Path file, Logger logger) throws IOException, InvalidConfigurationException
    {
        this.file = file;
        this.logger = logger;
        Files.createDirectories(file.getParent());
        load();
    }

    /**
     * Checks whether a player is denied for a claim.
     *
     * @param claimId the identifier of the claim
     * @param playerId the unique identifier of the player
     * @return {@code true} if the player is denied; otherwise {@code false}
     */
    boolean contains(long claimId, UUID playerId)
    {
        return deniedPlayersByClaim.getOrDefault(claimId, Set.of()).contains(playerId);
    }

    /**
     * Gets the players denied for a claim.
     *
     * @param claimId the identifier of the claim
     * @return an immutable snapshot of the denied player IDs
     */
    Set<UUID> getDeniedPlayers(long claimId)
    {
        return Set.copyOf(deniedPlayersByClaim.getOrDefault(claimId, Set.of()));
    }

    /**
     * Adds a player to a claim's deny list.
     *
     * @param claimId the identifier of the claim
     * @param playerId the unique identifier of the player
     * @return {@code true} if the player was newly added; otherwise {@code false}
     * @throws IOException if the updated deny list cannot be saved
     */
    boolean add(long claimId, UUID playerId) throws IOException
    {
        Set<UUID> deniedPlayers = deniedPlayersByClaim.computeIfAbsent(claimId, ignored -> new HashSet<>());
        if (!deniedPlayers.add(playerId))
        {
            return false;
        }

        try
        {
            save();
        }
        catch (IOException exception)
        {
            deniedPlayers.remove(playerId);
            if (deniedPlayers.isEmpty())
            {
                deniedPlayersByClaim.remove(claimId);
            }
            throw exception;
        }
        return true;
    }

    /**
     * Removes a player from a claim's deny list.
     *
     * @param claimId the identifier of the claim
     * @param playerId the unique identifier of the player
     * @return {@code true} if the player was removed; otherwise {@code false}
     * @throws IOException if the updated deny list cannot be saved
     */
    boolean remove(long claimId, UUID playerId) throws IOException
    {
        Set<UUID> deniedPlayers = deniedPlayersByClaim.get(claimId);
        if (deniedPlayers == null || !deniedPlayers.remove(playerId))
        {
            return false;
        }

        if (deniedPlayers.isEmpty())
        {
            deniedPlayersByClaim.remove(claimId);
        }

        try
        {
            save();
        }
        catch (IOException exception)
        {
            deniedPlayersByClaim.computeIfAbsent(claimId, ignored -> new HashSet<>()).add(playerId);
            throw exception;
        }
        return true;
    }

    /**
     * Removes all deny-list data associated with a claim.
     *
     * @param claimId the identifier of the claim
     * @return {@code true} if deny-list data was removed; otherwise {@code false}
     * @throws IOException if the updated data cannot be saved
     */
    boolean removeClaim(long claimId) throws IOException
    {
        Set<UUID> removed = deniedPlayersByClaim.remove(claimId);
        if (removed == null)
        {
            return false;
        }

        try
        {
            save();
        }
        catch (IOException exception)
        {
            deniedPlayersByClaim.put(claimId, removed);
            throw exception;
        }
        return true;
    }

    /**
     * Loads deny-list data from the configured YAML file.
     *
     * @throws IOException if the file cannot be read
     * @throws InvalidConfigurationException if the YAML data is malformed
     */
    private void load() throws IOException, InvalidConfigurationException
    {
        if (!Files.exists(file))
        {
            return;
        }

        YamlConfiguration configuration = new YamlConfiguration();
        configuration.load(file.toFile());
        if (!configuration.isConfigurationSection(CLAIMS_PATH))
        {
            return;
        }

        for (String claimIdText : configuration.getConfigurationSection(CLAIMS_PATH).getKeys(false))
        {
            long claimId;
            try
            {
                claimId = Long.parseLong(claimIdText);
            }
            catch (NumberFormatException exception)
            {
                logger.warning("Ignoring invalid claim ID in denied-players.yml: " + claimIdText);
                continue;
            }

            Set<UUID> deniedPlayers = new HashSet<>();
            for (String playerIdText : configuration.getStringList(CLAIMS_PATH + "." + claimIdText))
            {
                try
                {
                    deniedPlayers.add(UUID.fromString(playerIdText));
                }
                catch (IllegalArgumentException exception)
                {
                    logger.warning("Ignoring invalid player UUID in denied-players.yml: " + playerIdText);
                }
            }

            if (!deniedPlayers.isEmpty())
            {
                deniedPlayersByClaim.put(claimId, deniedPlayers);
            }
        }
    }

    /**
     * Saves the current deny-list data to the configured YAML file.
     *
     * @throws IOException if the file cannot be written
     */
    private void save() throws IOException
    {
        YamlConfiguration configuration = new YamlConfiguration();
        Map<Long, Set<UUID>> orderedClaims = new TreeMap<>(deniedPlayersByClaim);
        for (Map.Entry<Long, Set<UUID>> entry : orderedClaims.entrySet())
        {
            configuration.set(CLAIMS_PATH + "." + entry.getKey(),
                    entry.getValue().stream().map(UUID-> Objects.requireNonNull(UUID).toString()).sorted().toList());
        }
        configuration.save(file.toFile());
    }
}

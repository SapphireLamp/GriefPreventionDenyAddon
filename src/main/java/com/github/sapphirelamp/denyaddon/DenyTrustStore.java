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

final class DenyTrustStore
{
    private static final String CLAIMS_PATH = "claims";

    private final Path file;
    private final Logger logger;
    private final Map<Long, Set<UUID>> deniedPlayersByClaim = new HashMap<>();

    DenyTrustStore(Path file, Logger logger) throws IOException, InvalidConfigurationException
    {
        this.file = file;
        this.logger = logger;
        Files.createDirectories(file.getParent());
        load();
    }

    boolean contains(long claimId, UUID playerId)
    {
        return deniedPlayersByClaim.getOrDefault(claimId, Set.of()).contains(playerId);
    }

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

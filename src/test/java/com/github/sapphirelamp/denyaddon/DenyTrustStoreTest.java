package com.github.sapphirelamp.denyaddon;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DenyTrustStoreTest
{
    @TempDir
    Path temporaryDirectory;

    @Test
    void persistsEntriesAndRemovesThemByClaim() throws Exception
    {
        Path file = temporaryDirectory.resolve("denied-players.yml");
        UUID playerId = UUID.randomUUID();

        DenyTrustStore store = new DenyTrustStore(file, Logger.getLogger("test"));
        assertTrue(store.add(42L, playerId));
        assertFalse(store.add(42L, playerId));
        assertFalse(store.contains(43L, playerId));

        DenyTrustStore reloadedStore = new DenyTrustStore(file, Logger.getLogger("test"));
        assertTrue(reloadedStore.contains(42L, playerId));
        assertTrue(reloadedStore.remove(42L, playerId));
        assertFalse(reloadedStore.contains(42L, playerId));
        assertFalse(new DenyTrustStore(file, Logger.getLogger("test")).contains(42L, playerId));
    }

    @Test
    void removesDataWhenAClaimIsDeleted() throws Exception
    {
        Path file = temporaryDirectory.resolve("denied-players.yml");
        UUID playerId = UUID.randomUUID();
        DenyTrustStore store = new DenyTrustStore(file, Logger.getLogger("test"));
        store.add(42L, playerId);

        assertTrue(store.removeClaim(42L));
        assertFalse(store.contains(42L, playerId));
        assertFalse(store.removeClaim(42L));
        assertFalse(new DenyTrustStore(file, Logger.getLogger("test")).contains(42L, playerId));
    }

    @Test
    void returnsAnImmutableSnapshotOfDeniedPlayers() throws Exception
    {
        DenyTrustStore store = new DenyTrustStore(
                temporaryDirectory.resolve("denied-players.yml"),
                Logger.getLogger("test"));
        UUID playerId = UUID.randomUUID();
        store.add(42L, playerId);

        Set<UUID> deniedPlayers = store.getDeniedPlayers(42L);
        assertEquals(Set.of(playerId), deniedPlayers);
        assertTrue(store.getDeniedPlayers(43L).isEmpty());
        assertThrows(UnsupportedOperationException.class, deniedPlayers::clear);
    }
}

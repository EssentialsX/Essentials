package com.earth2me.essentials.commands;

import com.earth2me.essentials.User;
import com.earth2me.essentials.userstorage.IUserMap;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class OfflinePlayersTest {
    @Test
    public void testDefaultPage() {
        assertEquals(1, Commandofflineplayers.parsePage(new String[0]));
    }

    @Test
    public void testValidPage() {
        assertEquals(2, Commandofflineplayers.parsePage(new String[]{"2"}));
    }

    @Test
    public void testInvalidPage() {
        for (final String input : Arrays.asList(
                "0", "-1", "abc", "1.5", "", "2147483648")) {
            assertEquals(-1, Commandofflineplayers.parsePage(new String[]{input}));
        }

        assertEquals(-1, Commandofflineplayers.parsePage(new String[]{"1", "2"}));
    }

    @Test
    public void testPageCount() {
        assertEquals(0, Commandofflineplayers.getPageCount(0));
        assertEquals(1, Commandofflineplayers.getPageCount(1));
        assertEquals(1, Commandofflineplayers.getPageCount(10));
        assertEquals(2, Commandofflineplayers.getPageCount(11));
        assertEquals(2, Commandofflineplayers.getPageCount(20));
        assertEquals(3, Commandofflineplayers.getPageCount(21));
    }

    @Test
    public void testPagination() {
        final List<Commandofflineplayers.OfflinePlayerEntry> players =
                new ArrayList<>();

        for (int i = 0; i < 21; i++) {
            players.add(new Commandofflineplayers.OfflinePlayerEntry(
                    new UUID(0, i), "Player" + i, 0L));
        }

        assertEquals(10, Commandofflineplayers.getPage(players, 1).size());
        assertEquals(10, Commandofflineplayers.getPage(players, 2).size());
        assertEquals(1, Commandofflineplayers.getPage(players, 3).size());

        assertEquals("Player0",
                Commandofflineplayers.getPage(players, 1).get(0).name);
        assertEquals("Player10",
                Commandofflineplayers.getPage(players, 2).get(0).name);
        assertEquals("Player20",
                Commandofflineplayers.getPage(players, 3).get(0).name);

        assertTrue(Commandofflineplayers.getPage(players, 0).isEmpty());
        assertTrue(Commandofflineplayers.getPage(players, -1).isEmpty());
        assertTrue(Commandofflineplayers.getPage(players, 4).isEmpty());
        assertTrue(Commandofflineplayers.getPage(players, Integer.MAX_VALUE).isEmpty());
    }

    @Test
    public void testEmptyPlayerList() {
        assertTrue(Commandofflineplayers.getPage(
                Collections.emptyList(), 1).isEmpty());
    }

    @Test
    public void testPlayerFilteringAndSorting() {
        final IUserMap users = mock(IUserMap.class);

        final UUID alpha = UUID.randomUUID();
        final UUID bravo = UUID.randomUUID();
        final UUID online = UUID.randomUUID();
        final UUID npc = UUID.randomUUID();
        final UUID missing = UUID.randomUUID();
        final UUID unnamed = UUID.randomUUID();
        final UUID blank = UUID.randomUUID();

        when(users.getAllUserUUIDs()).thenReturn(new HashSet<>(
                Arrays.asList(alpha, bravo, online, npc, missing, unnamed, blank)));

        final User alphaUser = createUser("Alpha", false);
        final User bravoUser = createUser("bravo", false);
        final User npcUser = createUser("NPC", true);
        final User unnamedUser = createUser(null, false);
        final User blankUser = createUser(" ", false);

        when(users.loadUncachedUser(alpha)).thenReturn(alphaUser);
        when(users.loadUncachedUser(bravo)).thenReturn(bravoUser);
        when(users.loadUncachedUser(npc)).thenReturn(npcUser);
        when(users.loadUncachedUser(unnamed)).thenReturn(unnamedUser);
        when(users.loadUncachedUser(blank)).thenReturn(blankUser);

        final List<Commandofflineplayers.OfflinePlayerEntry> players =
                Commandofflineplayers.collectOfflinePlayers(
                        users, Collections.singleton(online));

        assertEquals(2, players.size());
        assertEquals("Alpha", players.get(0).name);
        assertEquals(alpha, players.get(0).uuid);
        assertEquals(1000L, players.get(0).lastLogout);
        assertEquals("bravo", players.get(1).name);
        assertEquals(bravo, players.get(1).uuid);

        verify(users, never()).loadUncachedUser(online);
    }

    @Test
    public void testDuplicateNames() {
        final IUserMap users = mock(IUserMap.class);
        final UUID first = new UUID(0, 1);
        final UUID second = new UUID(0, 2);

        when(users.getAllUserUUIDs()).thenReturn(
                new HashSet<>(Arrays.asList(second, first)));

        final User firstUser = createUser("Steve", false);
        final User secondUser = createUser("steve", false);

        when(users.loadUncachedUser(first)).thenReturn(firstUser);
        when(users.loadUncachedUser(second)).thenReturn(secondUser);

        final List<Commandofflineplayers.OfflinePlayerEntry> players =
                Commandofflineplayers.collectOfflinePlayers(
                        users, Collections.emptySet());

        assertEquals(2, players.size());
        assertEquals(first, players.get(0).uuid);
        assertEquals(second, players.get(1).uuid);
    }

    @Test
    public void testLastSeenValidation() {
        assertTrue(Commandofflineplayers.hasKnownLastSeen(500L, 1000L));
        assertTrue(Commandofflineplayers.hasKnownLastSeen(1000L, 1000L));
        assertFalse(Commandofflineplayers.hasKnownLastSeen(0L, 1000L));
        assertFalse(Commandofflineplayers.hasKnownLastSeen(-1L, 1000L));
        assertFalse(Commandofflineplayers.hasKnownLastSeen(1001L, 1000L));
    }

    @Test
    public void testCacheExpiration() {
        final Commandofflineplayers.CachedPlayers cache =
                new Commandofflineplayers.CachedPlayers(Collections.emptyList(), 0L);

        assertTrue(cache.isFresh(0L));
        assertTrue(cache.isFresh(Commandofflineplayers.CACHE_DURATION - 1));
        assertFalse(cache.isFresh(Commandofflineplayers.CACHE_DURATION));
        assertFalse(cache.isFresh(-1L));
    }

    @Test
    public void testCacheImmutability() {
        final List<Commandofflineplayers.OfflinePlayerEntry> players = new ArrayList<>();
        players.add(new Commandofflineplayers.OfflinePlayerEntry(
                new UUID(0, 1), "Steve", 1000L));

        final Commandofflineplayers.CachedPlayers cache =
                new Commandofflineplayers.CachedPlayers(players, 0L);

        players.clear();

        assertEquals(1, cache.players.size());
        assertThrows(UnsupportedOperationException.class, () -> cache.players.clear());
    }

    @Test
    public void testCachedOnlinePlayerFiltering() {
        final UUID first = new UUID(0, 1);
        final UUID second = new UUID(0, 2);

        final List<Commandofflineplayers.OfflinePlayerEntry> players = Arrays.asList(
                new Commandofflineplayers.OfflinePlayerEntry(first, "Alpha", 1000L),
                new Commandofflineplayers.OfflinePlayerEntry(second, "Bravo", 2000L));

        final List<Commandofflineplayers.OfflinePlayerEntry> filtered =
                Commandofflineplayers.filterOnlinePlayers(
                        players, Collections.singleton(first));

        assertEquals(1, filtered.size());
        assertEquals(second, filtered.get(0).uuid);
        assertEquals(2, players.size());
    }

    @Test
    public void testCacheInvalidation() {
        final Commandofflineplayers.PlayerCache cache =
                new Commandofflineplayers.PlayerCache();

        final Commandofflineplayers.CachedPlayers players =
                new Commandofflineplayers.CachedPlayers(Collections.emptyList(), 0L);

        assertTrue(cache.publish(cache.getGeneration(), players));
        assertEquals(players, cache.getFresh(0L));

        cache.invalidate();

        assertEquals(null, cache.getFresh(0L));
    }

    @Test
    public void testInvalidationDuringScan() {
        final Commandofflineplayers.PlayerCache cache =
                new Commandofflineplayers.PlayerCache();

        final long generation = cache.getGeneration();

        final Commandofflineplayers.CachedPlayers players =
                new Commandofflineplayers.CachedPlayers(Collections.emptyList(), 0L);

        cache.invalidate();

        assertFalse(cache.publish(generation, players));
        assertEquals(null, cache.getFresh(0L));

        assertTrue(cache.publish(cache.getGeneration(), players));
        assertEquals(players, cache.getFresh(0L));
    }

    private User createUser(final String name, final boolean npc) {
        final User user = mock(User.class);

        when(user.getLastAccountName()).thenReturn(name);
        when(user.isNPC()).thenReturn(npc);
        when(user.getLastLogout()).thenReturn(1000L);

        return user;
    }
}

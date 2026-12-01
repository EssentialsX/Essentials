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
                    new UUID(0, i), "Player" + i));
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

    private User createUser(final String name, final boolean npc) {
        final User user = mock(User.class);

        when(user.getLastAccountName()).thenReturn(name);
        when(user.isNPC()).thenReturn(npc);

        return user;
    }
}

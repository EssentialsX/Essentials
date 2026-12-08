package com.earth2me.essentials;

import net.essentialsx.api.v2.services.BalanceTop;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class BalanceTopImplTest {
    @Test
    public void testSortsByBalanceDescending() {
        final BalanceTop.Entry low = entry("low", "5");
        final BalanceTop.Entry high = entry("high", "1000.50");
        final BalanceTop.Entry negative = entry("negative", "-20");
        final BalanceTop.Entry mid = entry("mid", "100");

        final LinkedHashMap<UUID, BalanceTop.Entry> sorted = BalanceTopImpl.sortEntries(list(low, high, negative, mid), -1);

        assertEquals(Arrays.asList(high, mid, low, negative), new ArrayList<>(sorted.values()));
        sorted.forEach((uuid, entry) -> assertEquals(entry.getUuid(), uuid));
    }

    @Test
    public void testKeepsOriginalOrderForEqualBalances() {
        final BalanceTop.Entry first = entry("first", "50");
        final BalanceTop.Entry second = entry("second", "50.00");
        final BalanceTop.Entry top = entry("top", "75");
        final BalanceTop.Entry third = entry("third", "50");

        final LinkedHashMap<UUID, BalanceTop.Entry> sorted = BalanceTopImpl.sortEntries(list(first, second, top, third), -1);

        assertEquals(Arrays.asList(top, first, second, third), new ArrayList<>(sorted.values()));
    }

    @Test
    public void testAppliesEntryLimit() {
        final List<BalanceTop.Entry> entries = list(entry("a", "1"), entry("b", "4"), entry("c", "3"), entry("d", "2"));

        assertEquals(Arrays.asList("b", "c"), names(BalanceTopImpl.sortEntries(new ArrayList<>(entries), 2)));
        assertEquals(Arrays.asList("b", "c", "d", "a"), names(BalanceTopImpl.sortEntries(new ArrayList<>(entries), 4)));
        assertEquals(Arrays.asList("b", "c", "d", "a"), names(BalanceTopImpl.sortEntries(new ArrayList<>(entries), 10)));
        assertEquals(Arrays.asList("b", "c", "d", "a"), names(BalanceTopImpl.sortEntries(new ArrayList<>(entries), -1)));
        assertTrue(BalanceTopImpl.sortEntries(new ArrayList<>(entries), 0).isEmpty());
        // Matches the previous behaviour: negative limits other than -1 produce an empty leaderboard.
        assertTrue(BalanceTopImpl.sortEntries(new ArrayList<>(entries), -5).isEmpty());
    }

    @Test
    public void testHandlesEmptyInput() {
        assertTrue(BalanceTopImpl.sortEntries(new ArrayList<>(), -1).isEmpty());
        assertTrue(BalanceTopImpl.sortEntries(new ArrayList<>(), 10).isEmpty());
    }

    @Test
    public void testScalesLinearlyWhenCopyingSortedEntries() {
        // Indexed access into a LinkedList made the copy loop quadratic; with this many entries that takes far longer
        // than the timeout, while sorting and copying in linear time finishes well within it.
        final int count = 200_000;
        final List<BalanceTop.Entry> entries = new LinkedList<>();
        for (int i = 0; i < count; i++) {
            entries.add(new BalanceTop.Entry(new UUID(0, i), "player" + i, BigDecimal.valueOf((i * 7919L) % count)));
        }

        final LinkedHashMap<UUID, BalanceTop.Entry> sorted = assertTimeoutPreemptively(Duration.ofSeconds(5),
            () -> BalanceTopImpl.sortEntries(entries, -1));

        assertEquals(count, sorted.size());
        BigDecimal previous = null;
        for (final BalanceTop.Entry entry : sorted.values()) {
            if (previous != null) {
                assertTrue(previous.compareTo(entry.getBalance()) >= 0);
            }
            previous = entry.getBalance();
        }
    }

    private static BalanceTop.Entry entry(final String name, final String balance) {
        return new BalanceTop.Entry(UUID.nameUUIDFromBytes(name.getBytes()), name, new BigDecimal(balance));
    }

    private static List<BalanceTop.Entry> list(final BalanceTop.Entry... entries) {
        return new ArrayList<>(Arrays.asList(entries));
    }

    private static List<String> names(final LinkedHashMap<UUID, BalanceTop.Entry> map) {
        final List<String> names = new ArrayList<>();
        for (final BalanceTop.Entry entry : map.values()) {
            names.add(entry.getDisplayName());
        }
        return names;
    }
}

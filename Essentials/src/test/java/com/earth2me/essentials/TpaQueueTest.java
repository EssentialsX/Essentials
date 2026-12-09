package com.earth2me.essentials;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class TpaQueueTest {
    private Essentials ess;
    private ServerMock server;

    @BeforeEach
    public void setUp() {
        this.server = MockBukkit.mock();
        Essentials.TESTING = true;
        ess = MockBukkit.load(Essentials.class);
    }

    @AfterEach
    public void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    public void oldestRequestIsEvictedWhenQueueIsFull() {
        final User target = ess.getUser(server.addPlayer("Target"));
        final int maxRequests = ess.getSettings().getTpaMaxRequests();
        final List<User> requesters = new ArrayList<>();
        for (int i = 0; i < maxRequests + 1; i++) {
            requesters.add(ess.getUser(server.addPlayer("Requester" + i)));
        }

        for (final User requester : requesters) {
            target.requestTeleport(requester, false);
        }

        final List<String> pending = new ArrayList<>(target.getPendingTpaKeys());
        assertEquals(maxRequests, pending.size(), "queue should be capped at tpa-max-requests");
        assertFalse(pending.contains(requesters.get(0).getName()), "the oldest request should be evicted");
        assertEquals("Requester" + maxRequests, pending.get(pending.size() - 1), "the newest request should be kept");
        for (int i = 1; i <= maxRequests; i++) {
            assertTrue(pending.contains("Requester" + i), "Requester" + i + " should still be pending");
        }
    }
}

package com.earth2me.essentials;

import com.earth2me.essentials.commands.Commandkick;
import net.essentialsx.api.v2.events.UserKickEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

public class UserKickEventTest {
    private final List<UserKickEvent> events = new ArrayList<>();
    private Essentials ess;
    private ServerMock server;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        Essentials.TESTING = true;
        ess = MockBukkit.load(Essentials.class);
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onUserKick(final UserKickEvent event) {
                events.add(event);
            }
        }, ess);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    void kickEventExposesKickedPlayerAndKicker() throws Exception {
        final PlayerMock admin = server.addPlayer("Admin");
        server.addPlayer("Target");

        final Commandkick command = new Commandkick();
        command.setEssentials(ess);
        command.run(server, ess.getUser(admin).getSource(), "kick", new String[]{"Target", "test reason"});

        assertEquals(1, events.size());
        final UserKickEvent event = events.get(0);
        assertEquals("Target", event.getKicked().getName());
        assertEquals("Admin", event.getKicker().getName());
        assertEquals("test reason", event.getReason());
    }

    @Test
    void kickEventFromConsoleHasNoKicker() throws Exception {
        server.addPlayer("Target");

        final Commandkick command = new Commandkick();
        command.setEssentials(ess);
        command.run(server, new CommandSource(ess, server.getConsoleSender()), "kick", new String[]{"Target", "test reason"});

        assertEquals(1, events.size());
        final UserKickEvent event = events.get(0);
        assertEquals("Target", event.getKicked().getName());
        assertNull(event.getKicker());
    }
}

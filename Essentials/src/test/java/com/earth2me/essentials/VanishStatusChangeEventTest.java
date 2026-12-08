package com.earth2me.essentials;

import com.earth2me.essentials.commands.IEssentialsCommand;
import com.earth2me.essentials.commands.NoChargeException;
import net.ess3.api.events.VanishStatusChangeEvent;
import org.bukkit.command.CommandSender;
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
import static org.junit.jupiter.api.Assertions.assertTrue;

public class VanishStatusChangeEventTest {
    private Essentials ess;
    private ServerMock server;
    private PlayerMock target;

    @BeforeEach
    public void setUp() {
        this.server = MockBukkit.mock();
        Essentials.TESTING = true;
        ess = MockBukkit.load(Essentials.class);
        target = server.addPlayer("vanishTarget");
        ess.getUser(target);
    }

    @AfterEach
    public void tearDown() {
        MockBukkit.unmock();
    }

    private List<VanishStatusChangeEvent> captureEvents() {
        final List<VanishStatusChangeEvent> events = new ArrayList<>();
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onVanishStatusChange(final VanishStatusChangeEvent event) {
                events.add(event);
            }
        }, ess);
        return events;
    }

    private void runConsoleCommand(final String command, final String[] args) throws Exception {
        final CommandSender sender = server.getConsoleSender();
        try {
            final IEssentialsCommand cmd = (IEssentialsCommand) Essentials.class.getClassLoader().loadClass("com.earth2me.essentials.commands.Command" + command).newInstance();
            cmd.setEssentials(ess);
            cmd.run(server, new CommandSource(ess, sender), command, null, args);
        } catch (final NoChargeException ignored) {
        }
    }

    @Test
    public void testConsoleVanishEventHasTargetAsAffected() throws Exception {
        final List<VanishStatusChangeEvent> events = captureEvents();
        runConsoleCommand("vanish", new String[] {target.getName(), "on"});

        assertEquals(1, events.size());
        final VanishStatusChangeEvent event = events.get(0);
        assertEquals(ess.getUser(target), event.getAffected());
        assertNull(event.getController());
        assertTrue(event.getValue());
    }
}

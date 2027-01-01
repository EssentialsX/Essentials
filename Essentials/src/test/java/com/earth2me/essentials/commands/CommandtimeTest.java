package com.earth2me.essentials.commands;

import com.earth2me.essentials.CommandSource;
import com.earth2me.essentials.Essentials;
import net.ess3.api.TranslatableException;
import org.bukkit.Server;
import org.bukkit.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import java.util.Arrays;
import java.util.Collections;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class CommandtimeTest {
    private ServerMock server;
    private Essentials ess;
    private CommandSource sender;
    private Commandtime command;

    @BeforeEach
    public void setUp() {
        server = MockBukkit.mock();
        Essentials.TESTING = true;
        ess = MockBukkit.load(Essentials.class);
        ess.getI18n().updateLocale(Locale.ENGLISH.toLanguageTag());
        sender = new CommandSource(ess, server.getConsoleSender());
        command = new Commandtime();
        command.setEssentials(ess);
    }

    @AfterEach
    public void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    public void testSkipsWorldsWithoutClock() throws Exception {
        final World overworld = mock(World.class);
        when(overworld.getName()).thenReturn("world");
        final World nether = mock(World.class);
        when(nether.getName()).thenReturn("world_nether");
        doThrow(new IllegalArgumentException("Cannot set time in world without world clock")).when(nether).setTime(anyLong());
        final World end = mock(World.class);
        when(end.getName()).thenReturn("world_the_end");

        final Server mockServer = mock(Server.class);
        when(mockServer.getWorlds()).thenReturn(Arrays.asList(overworld, nether, end));

        command.run(mockServer, sender, "time", new String[]{"set", "day"});

        verify(overworld).setTime(anyLong());
        verify(nether).setTime(anyLong());
        verify(end).setTime(anyLong());
    }

    @Test
    public void testThrowsWhenNoWorldHasClock() throws Exception {
        final World nether = mock(World.class);
        when(nether.getName()).thenReturn("world_nether");
        doThrow(new IllegalArgumentException("Cannot set time in world without world clock")).when(nether).setTime(anyLong());

        final Server mockServer = mock(Server.class);
        when(mockServer.getWorlds()).thenReturn(Collections.singletonList(nether));

        final TranslatableException exception = assertThrows(TranslatableException.class, () -> command.run(mockServer, sender, "time", new String[]{"set", "day"}));
        assertEquals("timeWorldNoClock", exception.getTlKey());
    }
}

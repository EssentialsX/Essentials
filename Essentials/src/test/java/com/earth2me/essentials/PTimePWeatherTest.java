package com.earth2me.essentials;

import com.earth2me.essentials.commands.Commandptime;
import com.earth2me.essentials.commands.Commandpweather;
import com.earth2me.essentials.utils.FormatUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.command.ConsoleCommandSenderMock;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class PTimePWeatherTest {
    private Essentials ess;
    private ServerMock server;
    private ConsoleCommandSenderMock console;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        Essentials.TESTING = true;
        ess = MockBukkit.load(Essentials.class);
        console = (ConsoleCommandSenderMock) server.getConsoleSender();
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private List<String> drainConsole() {
        final List<String> messages = new ArrayList<>();
        String message;
        while ((message = console.nextMessage()) != null) {
            messages.add(FormatUtil.stripFormat(message));
        }
        return messages;
    }

    @Test
    void ptimeWithoutArgumentsFromConsoleListsPlayerTimes() throws Exception {
        server.addPlayer("testPlayer1");
        server.addPlayer("testPlayer2");
        drainConsole();

        final Commandptime command = new Commandptime();
        command.setEssentials(ess);
        final CommandSource source = new CommandSource(ess, console);

        assertDoesNotThrow(() -> command.run(server, source, "ptime", new String[]{}));

        final List<String> messages = drainConsole();
        assertEquals(3, messages.size(), messages.toString());
        assertTrue(messages.get(0).contains("These players have their own time"), messages.toString());
        assertTrue(messages.get(1).contains("testPlayer1's time is normal"), messages.toString());
        assertTrue(messages.get(2).contains("testPlayer2's time is normal"), messages.toString());
    }

    @Test
    void pweatherWithoutArgumentsFromConsoleListsPlayerWeather() throws Exception {
        server.addPlayer("testPlayer1");
        server.addPlayer("testPlayer2");
        drainConsole();

        final Commandpweather command = new Commandpweather();
        command.setEssentials(ess);
        final CommandSource source = new CommandSource(ess, console);

        assertDoesNotThrow(() -> command.run(server, source, "pweather", new String[]{}));

        final List<String> messages = drainConsole();
        assertEquals(3, messages.size(), messages.toString());
        assertTrue(messages.get(0).contains("These players have their own weather"), messages.toString());
        assertTrue(messages.get(1).contains("testPlayer1's weather is normal"), messages.toString());
        assertTrue(messages.get(2).contains("testPlayer2's weather is normal"), messages.toString());
    }
}

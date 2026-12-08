package com.earth2me.essentials;

import com.earth2me.essentials.commands.IEssentialsCommand;
import com.earth2me.essentials.commands.NoChargeException;
import com.earth2me.essentials.commands.NotEnoughArgumentsException;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import static org.junit.jupiter.api.Assertions.assertThrows;

public class ExpTest {
    private Essentials ess;
    private ServerMock server;

    @BeforeEach
    void setUp() {
        server = MockBukkit.mock();
        Essentials.TESTING = true;
        ess = MockBukkit.load(Essentials.class);
    }

    @AfterEach
    void tearDown() {
        MockBukkit.unmock();
    }

    private void runConsoleCommand(final String command, final String... args) throws Exception {
        final IEssentialsCommand cmd = (IEssentialsCommand) Essentials.class.getClassLoader()
                .loadClass("com.earth2me.essentials.commands.Command" + command).newInstance();
        cmd.setEssentials(ess);
        final CommandSender sender = server.getConsoleSender();
        try {
            cmd.run(server, new CommandSource(ess, sender), command, null, args);
        } catch (final NoChargeException ignored) {
        }
    }

    @Test
    public void testTakeWithoutPlayerFromConsole() {
        // /exp take <amount> needs a player; from console it must report missing arguments instead of throwing an NPE.
        assertThrows(NotEnoughArgumentsException.class, () -> runConsoleCommand("exp", "take", "30"));
    }
}

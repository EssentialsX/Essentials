package com.earth2me.essentials;

import com.earth2me.essentials.commands.IEssentialsCommand;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class KitResetTest {
    private Essentials ess;
    private ServerMock server;
    private PlayerMock player;

    @BeforeEach
    public void setUp() {
        server = MockBukkit.mock();
        Essentials.TESTING = true;
        ess = MockBukkit.load(Essentials.class);
        player = server.addPlayer("testPlayer1");
        ess.getUser(player);
    }

    @AfterEach
    public void tearDown() {
        MockBukkit.unmock();
    }

    private void runKitReset(final String kitName) throws Exception {
        final IEssentialsCommand cmd = (IEssentialsCommand) Essentials.class.getClassLoader()
                .loadClass("com.earth2me.essentials.commands.Commandkitreset").newInstance();
        cmd.setEssentials(ess);
        cmd.run(server, ess.getUser(player), "kitreset", null, new String[] {kitName});
    }

    @Test
    public void testKitResetIsCaseInsensitive() throws Exception {
        ess.getKits().addKit("starter", Collections.singletonList("stone"), 0);
        final User user = ess.getUser(player);
        user.setKitTimestamp("starter", System.currentTimeMillis());

        assertDoesNotThrow(() -> runKitReset("Starter"));
        assertEquals(0L, user.getKitTimestamp("starter"));
    }
}

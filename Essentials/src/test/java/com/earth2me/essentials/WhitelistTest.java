package com.earth2me.essentials;

import org.bukkit.event.player.PlayerLoginEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.net.InetAddress;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class WhitelistTest {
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
    public void testLegacyLoginListenerAllowsWhitelistBypass() throws Exception {
        final PlayerMock player = server.addPlayer("Whitelisted");
        player.addAttachment(ess, "essentials.whitelist.bypass", true);
        Essentials.TESTING = false;
        final InetAddress address = InetAddress.getLoopbackAddress();
        final PlayerLoginEvent event = new PlayerLoginEvent(player, "localhost", address,
            PlayerLoginEvent.Result.KICK_WHITELIST, "Not whitelisted", address);

        final EssentialsPlayerListener listener = new EssentialsPlayerListener(ess);
        final Class<?> legacyClass = Class.forName(EssentialsPlayerListener.class.getName() + "$LoginListenerPre1_21");
        final Constructor<?> constructor = legacyClass.getDeclaredConstructor(EssentialsPlayerListener.class);
        constructor.setAccessible(true);
        final Object legacyListener = constructor.newInstance(listener);
        final Method onPlayerLogin = legacyClass.getDeclaredMethod("onPlayerLogin", PlayerLoginEvent.class);
        onPlayerLogin.setAccessible(true);
        try {
            onPlayerLogin.invoke(legacyListener, event);
        } finally {
            Essentials.TESTING = true;
        }

        assertEquals(PlayerLoginEvent.Result.ALLOWED, event.getResult());
    }
}

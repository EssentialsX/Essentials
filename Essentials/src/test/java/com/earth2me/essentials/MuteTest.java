package com.earth2me.essentials;

import com.earth2me.essentials.commands.Commandmute;
import com.earth2me.essentials.commands.NoChargeException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class MuteTest {
    private PlayerMock moderator;
    private User target;
    private Essentials ess;
    private ServerMock server;

    @BeforeEach
    public void setUp() throws Exception {
        server = MockBukkit.mock();
        Essentials.TESTING = true;
        ess = MockBukkit.load(Essentials.class);
        final Path config = ess.getSettings().getConfigFile().toPath();
        Files.write(config, new String(Files.readAllBytes(config), StandardCharsets.UTF_8).replace("max-mute-time: -1", "max-mute-time: 3600").getBytes(StandardCharsets.UTF_8));
        ess.getSettings().reloadConfig();
        moderator = server.addPlayer("moderator");
        moderator.addAttachment(ess, "essentials.mute", true);
        target = ess.getUser(server.addPlayer("target"));
    }

    @AfterEach
    public void tearDown() {
        MockBukkit.unmock();
    }

    private void mute(final String... args) throws Exception {
        final Commandmute command = new Commandmute();
        command.setEssentials(ess);
        try {
            command.run(server, new CommandSource(ess, moderator), "mute", null, args);
        } catch (final NoChargeException ignored) {
            // The command refused the mute.
        }
    }

    @Test
    public void testMaxMuteTime() throws Exception {
        mute("target", "2h");
        assertFalse(target.isMuted());
        mute("target");
        assertFalse(target.isMuted());
        mute("target", "spam");
        assertFalse(target.isMuted());
        mute("target", "30m", "spam");
        assertTrue(target.isMuted());
        mute("target");
        assertFalse(target.isMuted());
    }
}

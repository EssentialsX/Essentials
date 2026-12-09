package com.earth2me.essentials;

import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.io.File;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class TradeLogUuidTest {
    private Essentials ess;
    private ServerMock server;
    private World world;

    @BeforeEach
    void setUp() throws Exception {
        server = MockBukkit.mock();
        world = server.addSimpleWorld("testWorld");
        Essentials.TESTING = true;
        ess = MockBukkit.load(Essentials.class);
        Trade.closeLog();

        final File configFile = ess.getSettings().getConfigFile();
        String config = new String(Files.readAllBytes(configFile.toPath()), StandardCharsets.UTF_8);
        config = config.replace("economy-log-enabled: false", "economy-log-enabled: true");
        config = config.replace("economy-log-uuids: false", "economy-log-uuids: true");
        Files.write(configFile.toPath(), config.getBytes(StandardCharsets.UTF_8));
        ess.getSettings().reloadConfig();
    }

    @AfterEach
    void tearDown() {
        Trade.closeLog();
        MockBukkit.unmock();
    }

    @Test
    void tradeLogUsesUuidForMixedCasePlayerName() throws Exception {
        Assertions.assertTrue(ess.getSettings().isEcoLogEnabled());
        Assertions.assertTrue(ess.getSettings().isEcoLogUUIDEnabled());
        final PlayerMock player = server.addPlayer("TestPlayer");
        final User user = ess.getUser(player);
        final File logFile = new File(ess.getDataFolder(), "trade.log");

        Trade.log("Command", "Pay", "Player", player.getName(), new Trade(BigDecimal.ONE, ess), null, null,
                new Location(world, 0, 64, 0), BigDecimal.TEN, ess);

        final String log = new String(Files.readAllBytes(logFile.toPath()), StandardCharsets.UTF_8);
        Assertions.assertTrue(log.contains(user.getUUID().toString()), "trade.log should contain the player UUID, but was: " + log);
        Assertions.assertFalse(log.contains("\"" + player.getName() + "\""), "trade.log should not contain the raw player name, but was: " + log);
    }
}

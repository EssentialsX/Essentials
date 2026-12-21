package com.earth2me.essentials;

import com.earth2me.essentials.commands.Commandtpr;
import com.earth2me.essentials.commands.NoChargeException;
import net.ess3.api.events.teleport.TeleportWarmupEvent;
import org.bukkit.GameMode;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Date;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class RandomTeleportCooldownTest {
    private ServerMock server;
    private Essentials ess;
    private PlayerMock player;
    private User user;
    private double warmup;

    @BeforeEach
    public void setUp() throws Exception {
        server = MockBukkit.mock();
        Essentials.TESTING = true;
        ess = MockBukkit.load(Essentials.class);
        final Path config = ess.getDataFolder().toPath().resolve("config.yml");
        final String content = new String(Files.readAllBytes(config), StandardCharsets.UTF_8);
        Files.write(config, content.replaceFirst("(?m)^command-cooldowns:$", "command-cooldowns:\n  tpr: 300").getBytes(StandardCharsets.UTF_8));
        ess.getSettings().reloadConfig();

        player = server.addPlayer("testPlayer1");
        player.setGameMode(GameMode.CREATIVE);
        player.setAllowFlight(true);
        user = ess.getUser(player);
        final String location = player.getWorld().getName();
        ess.getRandomTeleport().getCenter(location);
        ess.getRandomTeleport().getCachedLocations(location).addAll(Collections.nCopies(20, player.getLocation().add(5, 0, 0)));
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onWarmup(final TeleportWarmupEvent event) {
                event.setDelay(warmup);
            }
        }, ess);
    }

    @AfterEach
    public void tearDown() {
        MockBukkit.unmock();
    }

    private void preprocessCommand() {
        server.getPluginManager().callEvent(new PlayerCommandPreprocessEvent(player, "/tpr"));
        assertNotNull(user.getCommandCooldownExpiry("tpr"));
    }

    private void runCommand() {
        final Commandtpr command = new Commandtpr();
        command.setEssentials(ess);
        assertThrows(NoChargeException.class, () -> command.run(server, user, "tpr", null, new String[0]));
    }

    private void moveDuringWarmup() {
        player.teleport(player.getLocation().add(10, 0, 0));
        server.getScheduler().performTicks(40);
        server.getScheduler().waitAsyncTasksFinished();
        server.getScheduler().performTicks(2);
    }

    @Test
    public void testCancelledTeleportClearsCooldown() {
        warmup = 60;
        preprocessCommand();
        runCommand();
        assertNotNull(user.getCommandCooldownExpiry("tpr"));

        moveDuringWarmup();

        assertNull(user.getCommandCooldownExpiry("tpr"));
    }

    @Test
    public void testSuccessfulTeleportKeepsCooldown() {
        preprocessCommand();
        runCommand();
        server.getScheduler().performTicks(2);

        assertNotNull(user.getCommandCooldownExpiry("tpr"));
    }

    @Test
    public void testDelayedTeleportKeepsCooldown() throws Exception {
        final double x = player.getLocation().getX();
        warmup = 0.05;
        preprocessCommand();
        runCommand();
        assertEquals(x, player.getLocation().getX());

        Thread.sleep(100);
        server.getScheduler().performTicks(40);
        server.getScheduler().waitAsyncTasksFinished();
        server.getScheduler().performTicks(2);

        assertNotEquals(x, player.getLocation().getX());
        assertNotNull(user.getCommandCooldownExpiry("tpr"));
    }

    @Test
    public void testNextCommandForgetsUnusedCooldown() {
        preprocessCommand();
        assertNotNull(user.getRandomTeleportCooldown());

        server.getPluginManager().callEvent(new PlayerCommandPreprocessEvent(player, "/home"));

        assertNull(user.getRandomTeleportCooldown());
    }

    @Test
    public void testCancelledTeleportKeepsEarlierCooldown() {
        preprocessCommand();
        runCommand();
        server.getScheduler().performTicks(2);

        warmup = 60;
        runCommand();
        moveDuringWarmup();

        assertNotNull(user.getCommandCooldownExpiry("tpr"));
    }

    @Test
    public void testCancelledTeleportKeepsNewerCooldown() {
        warmup = 60;
        preprocessCommand();
        runCommand();
        final Pattern pattern = user.getCommandCooldowns().keySet().iterator().next();
        final Date newer = new Date(user.getCommandCooldownExpiry("tpr").getTime() + 1);
        user.clearCommandCooldown(pattern);
        user.addCommandCooldown(pattern, newer, false);

        moveDuringWarmup();

        assertEquals(newer, user.getCommandCooldownExpiry("tpr"));
    }

    @Test
    public void testClearCooldownWithRecompiledPattern() {
        preprocessCommand();
        final Pattern pattern = user.getCommandCooldowns().keySet().iterator().next();

        user.clearCommandCooldown(Pattern.compile(pattern.pattern()), user.getCommandCooldownExpiry("tpr").getTime());

        assertNull(user.getCommandCooldownExpiry("tpr"));
    }
}

package com.earth2me.essentials;

import org.bukkit.Location;
import org.bukkit.World;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

public class AsyncTimedTeleportTest {

    @Test
    public void detectsJumpFromStandingPositionBucket() {
        MockBukkit.mock();
        try {
            final World world = mock(World.class);
            final double x = 100;
            final double y = 70;
            final double z = 200;

            final Location unchanged = new Location(world, x, y, z);
            assertFalse(AsyncTimedTeleport.hasMovedDuringWarmup(x, y, z, unchanged),
                    "Standing still should not count as movement");

            final Location jumped = new Location(world, x, y + 1.25, z);
            assertTrue(AsyncTimedTeleport.hasMovedDuringWarmup(x, y, z, jumped),
                    "A jump from Y=70 should cancel warmup (issue #6694)");
        } finally {
            MockBukkit.unmock();
        }
    }

    @Test
    public void detectsShortHorizontalMovement() {
        MockBukkit.mock();
        try {
            final World world = mock(World.class);
            final double x = 100;
            final double y = 64;
            final double z = 200;

            final Location oneBlock = new Location(world, x + 1, y, z);
            assertTrue(AsyncTimedTeleport.hasMovedDuringWarmup(x, y, z, oneBlock),
                    "Walking one block should cancel warmup");
        } finally {
            MockBukkit.unmock();
        }
    }
}

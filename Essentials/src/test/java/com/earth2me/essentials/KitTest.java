package com.earth2me.essentials;

import org.bukkit.Material;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collection;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class KitTest {
    private ServerMock server;
    private Essentials ess;
    private PlayerMock player;

    @BeforeEach
    public void setUp() {
        this.server = MockBukkit.mock();
        Essentials.TESTING = true;
        this.ess = MockBukkit.load(Essentials.class);
        this.player = server.addPlayer("testPlayer1");
        this.ess.getUser(player);
    }

    @AfterEach
    public void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    public void testDropOversizedLeftoversSplitWithoutOversizedPermission() throws Exception {
        final File configFile = new File(ess.getDataFolder(), "config.yml");
        final String updatedConfig = new String(Files.readAllBytes(configFile.toPath()), StandardCharsets.UTF_8)
                .replace("drop-items-if-full: false", "drop-items-if-full: true");
        Files.write(configFile.toPath(), updatedConfig.getBytes(StandardCharsets.UTF_8));
        ess.getSettings().reloadConfig();
        assertTrue(ess.getSettings().isDropItemsIfFull());

        final User user = ess.getUser(player);
        assertFalse(user.isAuthorized("essentials.oversizedstacks"));

        for (int slot = 0; slot < 36; slot++) {
            player.getInventory().setItem(slot, new ItemStack(Material.STONE, 64));
        }
        player.getInventory().setItemInOffHand(new ItemStack(Material.STONE, 64));

        ess.getKits().addKit("obsidian_overflow", Arrays.asList("obsidian 64", "obsidian 64"), 0L);
        final Kit kit = new Kit("obsidian_overflow", ess);

        assertTrue(kit.expandItems(user));

        final Collection<Item> droppedItems = player.getWorld().getEntitiesByClass(Item.class);
        int totalAmount = 0;
        int droppedStacks = 0;
        for (final Item dropped : droppedItems) {
            final ItemStack stack = dropped.getItemStack();
            if (stack.getType() == Material.OBSIDIAN) {
                assertTrue(stack.getAmount() <= Material.OBSIDIAN.getMaxStackSize());
                assertEquals(64, stack.getAmount());
                totalAmount += stack.getAmount();
                droppedStacks++;
            }
        }
        assertEquals(2, droppedStacks);
        assertEquals(128, totalAmount);
    }
}

package com.earth2me.essentials;

import org.bukkit.Material;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ItemSerializationTest {
    private Essentials ess;

    @BeforeEach
    public void setUp() {
        MockBukkit.mock();
        Essentials.TESTING = true;
        ess = MockBukkit.load(Essentials.class);
    }

    @AfterEach
    public void tearDown() {
        MockBukkit.unmock();
    }

    /**
     * Serializes an item the way /createkit does, then parses the result back the way /kit does.
     */
    private ItemStack roundTrip(final ItemStack original) throws Exception {
        final String serialized = ess.getItemDb().serialize(original);
        final String[] parts = serialized.trim().split(" +");
        final ItemStack stack = ess.getItemDb().get(parts[0], Integer.parseInt(parts[1]));
        final MetaItemStack metaStack = new MetaItemStack(stack);
        metaStack.parseStringMeta(null, true, parts, 2, ess);
        return metaStack.getItemStack();
    }

    @Test
    public void testUnbreakableIsSerialized() throws Exception {
        final ItemStack stack = new ItemStack(Material.DIAMOND_PICKAXE);
        final ItemMeta meta = stack.getItemMeta();
        meta.setUnbreakable(true);
        stack.setItemMeta(meta);

        // The kit parser already understands "unbreakable", the serializer just never wrote it.
        assertEquals("diamond_pickaxe 1 unbreakable", ess.getItemDb().serialize(stack));
    }

    @Test
    public void testItemFlagsDoNotConsumeFollowingMeta() throws Exception {
        final ItemStack stack = new ItemStack(Material.WRITTEN_BOOK);
        final BookMeta meta = (BookMeta) stack.getItemMeta();
        meta.setTitle("TestTitle");
        meta.setAuthor("TestAuthor");
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        stack.setItemMeta(meta);

        final BookMeta parsed = (BookMeta) roundTrip(stack).getItemMeta();
        assertEquals("TestTitle", parsed.getTitle());
        assertEquals("TestAuthor", parsed.getAuthor());
        assertTrue(parsed.getItemFlags().contains(ItemFlag.HIDE_ATTRIBUTES));
    }
}

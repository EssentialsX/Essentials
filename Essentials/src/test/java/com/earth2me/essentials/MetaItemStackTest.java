package com.earth2me.essentials;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

public class MetaItemStackTest {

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

    @Test
    public void testParseVanillaNamespacedEnchantment() throws Exception {
        final ItemStack stack = new ItemStack(Material.DIAMOND_SWORD);
        final MetaItemStack meta = new MetaItemStack(stack);
        meta.parseStringMeta(null, false, new String[] {"minecraft:sharpness:5"}, 0, ess);

        final Enchantment sharpness = Enchantments.getByName("sharpness");
        assertNotNull(sharpness);
        assertEquals(5, meta.getItemStack().getEnchantmentLevel(sharpness));
    }

    @Test
    public void testParseFireworkPowerMeta() throws Exception {
        final MetaItemStack meta = new MetaItemStack(new ItemStack(Material.FIREWORK_ROCKET));
        meta.parseStringMeta(null, false, new String[] {"power:2"}, 0, ess);

        final FireworkMeta fireworkMeta = (FireworkMeta) meta.getItemStack().getItemMeta();
        assertEquals(2, fireworkMeta.getPower());
    }

    @Test
    public void testParseCustomNamespacedEnchantment() throws Exception {
        final NamespacedKey key = NamespacedKey.fromString("essentials_test:glow");
        assertNotNull(key);
        final Enchantment custom = mock(Enchantment.class);
        when(custom.getKey()).thenReturn(key);
        when(custom.getMaxLevel()).thenReturn(1);

        try (MockedStatic<Enchantment> enchantmentStatics = mockStatic(Enchantment.class)) {
            enchantmentStatics.when(() -> Enchantment.getByKey(key)).thenReturn(custom);
            final MetaItemStack meta = new MetaItemStack(new ItemStack(Material.DIAMOND_SWORD));
            meta.parseStringMeta(null, true, new String[] {"essentials_test:glow:1"}, 0, ess);
            assertEquals(1, meta.getItemStack().getEnchantmentLevel(custom));
        }
    }
}

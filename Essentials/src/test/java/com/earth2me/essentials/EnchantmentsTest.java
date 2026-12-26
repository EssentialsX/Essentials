package com.earth2me.essentials;

import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

public class EnchantmentsTest {

    @Test
    public void testVanillaEnchantmentUsesShortName() {
        final Enchantment sharpness = Enchantments.getByName("sharpness");
        assertNotNull(sharpness);
        assertEquals("sharpness", Enchantments.getRealName(sharpness));
        assertSame(sharpness, Enchantments.getByName("minecraft:sharpness"));
    }

    @Test
    public void testCustomEnchantmentUsesNamespacedKey() {
        final NamespacedKey key = NamespacedKey.fromString("essentials_test:glow");
        assertNotNull(key);
        final Enchantment custom = mock(Enchantment.class);
        when(custom.getKey()).thenReturn(key);
        assertEquals("essentials_test:glow", Enchantments.getRealName(custom));

        try (MockedStatic<Enchantment> enchantmentStatics = mockStatic(Enchantment.class)) {
            enchantmentStatics.when(() -> Enchantment.getByKey(key)).thenReturn(custom);
            assertSame(custom, Enchantments.getByName("essentials_test:glow"));
        }
    }
}

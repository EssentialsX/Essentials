package com.earth2me.essentials;

import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import static org.junit.jupiter.api.Assertions.assertTrue;

public class FireworkMetaTest {
    private Essentials ess;
    private ServerMock server;

    @BeforeEach
    public void setUp() {
        this.server = MockBukkit.mock();
        Essentials.TESTING = true;
        this.ess = MockBukkit.load(Essentials.class);
    }

    @AfterEach
    public void tearDown() {
        MockBukkit.unmock();
    }

    @Test
    public void testFireworkColorsWithLeadingZerosRoundTrip() throws Exception {
        final ItemStack rocket = new ItemStack(Material.FIREWORK_ROCKET);
        final FireworkMeta meta = (FireworkMeta) rocket.getItemMeta();
        final Color blue = Color.fromRGB(0x0000FF);
        final Color dark = Color.fromRGB(0x0A141E);
        final Color fade = Color.fromRGB(0x00FF00);
        meta.addEffect(FireworkEffect.builder().withColor(blue, dark).withFade(fade).with(FireworkEffect.Type.BALL).build());
        rocket.setItemMeta(meta);

        final ItemStack parsed = parse(ess.getItemDb().serialize(rocket));

        final FireworkEffect effect = ((FireworkMeta) parsed.getItemMeta()).getEffects().get(0);
        assertTrue(effect.getColors().contains(blue), "expected blue color to survive the round trip, got " + effect.getColors());
        assertTrue(effect.getColors().contains(dark), "expected dark color to survive the round trip, got " + effect.getColors());
        assertTrue(effect.getFadeColors().contains(fade), "expected fade color to survive the round trip, got " + effect.getFadeColors());
    }

    private ItemStack parse(final String serialized) throws Exception {
        final String[] parts = serialized.split(" ");
        final ItemStack stack = ess.getItemDb().get(parts[0]);
        stack.setAmount(Integer.parseInt(parts[1]));
        final MetaItemStack metaStack = new MetaItemStack(stack);
        metaStack.parseStringMeta(null, false, parts, 2, ess);
        return metaStack.getItemStack();
    }
}

package com.earth2me.essentials.signs;

import com.earth2me.essentials.Essentials;
import com.earth2me.essentials.User;
import net.ess3.api.MaxMoneyException;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class SignTradeTest {
    private Essentials ess;
    private User owner;
    private Block block;
    private BigDecimal maxMoney;

    @BeforeEach
    public void setUp() {
        final ServerMock server = MockBukkit.mock();
        Essentials.TESTING = true;
        ess = MockBukkit.load(Essentials.class);
        owner = ess.getUser(server.addPlayer("owner"));
        block = owner.getWorld().getBlockAt(0, 10, 0);
        maxMoney = ess.getSettings().getMaxMoney();
    }

    @AfterEach
    public void tearDown() {
        MockBukkit.unmock();
    }

    private void placeSign(final String line1, final String line2) {
        block.setType(Material.OAK_SIGN);
        final Sign sign = (Sign) block.getState();
        sign.setLine(0, "§1[Trade]");
        sign.setLine(1, line1);
        sign.setLine(2, line2);
        sign.setLine(3, "§8owner");
        sign.update();
    }

    private boolean breakSign() throws Exception {
        return new SignTrade().onSignBreak(new EssentialsSign.BlockSign(block), owner, "owner", ess);
    }

    private void assertBreakAtMaxMoneyPaysNothing() throws Exception {
        owner.setMoney(maxMoney);

        assertThrows(MaxMoneyException.class, this::breakSign);
        assertThrows(MaxMoneyException.class, this::breakSign);

        assertFalse(owner.getBase().getInventory().contains(Material.DIRT));
        assertEquals(0, maxMoney.compareTo(owner.getMoney()));
    }

    private void assertBreakPaysEverythingOnce() throws Exception {
        owner.setMoney(BigDecimal.ZERO);

        assertTrue(breakSign());

        assertTrue(owner.getBase().getInventory().containsAtLeast(new ItemStack(Material.DIRT), 64));
        assertFalse(owner.getBase().getInventory().containsAtLeast(new ItemStack(Material.DIRT), 65));
        assertEquals(0, new BigDecimal(500).compareTo(owner.getMoney()));
    }

    @Test
    public void testBreakItemsForMoneySignAtMaxMoney() throws Exception {
        placeSign("1 dirt:64", "$50:500");
        assertBreakAtMaxMoneyPaysNothing();
        assertBreakPaysEverythingOnce();
    }

    @Test
    public void testBreakMoneyForItemsSignAtMaxMoney() throws Exception {
        placeSign("$50:500", "1 dirt:64");
        assertBreakAtMaxMoneyPaysNothing();
        assertBreakPaysEverythingOnce();
    }
}

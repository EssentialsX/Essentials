package com.earth2me.essentials;

import com.earth2me.essentials.commands.Commandpay;
import com.earth2me.essentials.commands.Commandsell;
import com.earth2me.essentials.economy.EconomyLayer;
import com.earth2me.essentials.economy.EconomyLayers;
import net.ess3.api.MaxMoneyException;
import net.ess3.api.events.UserBalanceUpdateEvent;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

public class MaxMoneyTest {
    private final Map<UUID, BigDecimal> balances = new HashMap<>();
    private ServerMock server;
    private Essentials ess;
    private Plugin economyPlugin;
    private User payer;
    private User receiver;
    private BigDecimal maxMoney;

    @BeforeEach
    public void setUp() {
        server = MockBukkit.mock();
        economyPlugin = mock(Plugin.class);
        doReturn("TestEconomy").when(economyPlugin).getName();
        Essentials.TESTING = true;
        ess = MockBukkit.load(Essentials.class);
        payer = ess.getUser(server.addPlayer("payer"));
        receiver = ess.getUser(server.addPlayer("receiver"));
        maxMoney = ess.getSettings().getMaxMoney();

        final EconomyLayer layer = mock(EconomyLayer.class, CALLS_REAL_METHODS);
        doReturn("TestEconomy").when(layer).getPluginName();
        doReturn(true).when(layer).hasAccount(any());
        doAnswer(call -> balances.getOrDefault(uuid(call.getArgument(0)), BigDecimal.ZERO)).when(layer).getBalance(any());
        doAnswer(call -> {
            balances.merge(uuid(call.getArgument(0)), call.getArgument(1), BigDecimal::add);
            return true;
        }).when(layer).deposit(any(), any());
        doAnswer(call -> {
            balances.merge(uuid(call.getArgument(0)), call.getArgument(1), BigDecimal::subtract);
            return true;
        }).when(layer).withdraw(any(), any());
        EconomyLayers.registerLayer(layer);
        EconomyLayers.onPluginEnable(economyPlugin);
    }

    @AfterEach
    public void tearDown() {
        EconomyLayers.onPluginDisable(economyPlugin);
        MockBukkit.unmock();
    }

    private static UUID uuid(final OfflinePlayer player) {
        return player.getUniqueId();
    }

    private void setBalance(final User user, final BigDecimal balance) {
        balances.put(user.getBase().getUniqueId(), balance);
    }

    private void assertBalance(final BigDecimal expected, final User user) {
        assertEquals(0, expected.compareTo(user.getMoney()), "Expected " + expected + " but was " + user.getMoney());
    }

    private void pay(final String amount) throws Exception {
        final Commandpay command = new Commandpay();
        command.setEssentials(ess);
        command.run(server, payer, "pay", new String[] {"receiver", amount});
    }

    @Test
    public void testPayOverMaxMoneyChangesNothing() throws Exception {
        final BigDecimal receiverBalance = maxMoney.subtract(BigDecimal.TEN);
        setBalance(payer, new BigDecimal(200));
        setBalance(receiver, receiverBalance);

        pay("100");

        assertBalance(new BigDecimal(200), payer);
        assertBalance(receiverBalance, receiver);
    }

    @Test
    public void testPayUpToMaxMoney() throws Exception {
        setBalance(payer, new BigDecimal(200));
        setBalance(receiver, maxMoney.subtract(new BigDecimal(100)));

        pay("100");

        assertBalance(new BigDecimal(100), payer);
        assertBalance(maxMoney, receiver);
    }

    @Test
    public void testFailedPayKeepsPayerBalanceAboveMaxMoney() throws Exception {
        final BigDecimal payerBalance = maxMoney.add(BigDecimal.TEN);
        setBalance(payer, payerBalance);
        setBalance(receiver, maxMoney);

        pay("100");

        assertBalance(payerBalance, payer);
        assertBalance(maxMoney, receiver);
    }

    @Test
    public void testPayFromBalanceAboveMaxMoney() throws Exception {
        setBalance(payer, maxMoney.add(new BigDecimal(1000)));

        pay("100");

        assertBalance(maxMoney.add(new BigDecimal(900)), payer);
        assertBalance(new BigDecimal(100), receiver);
    }

    @Test
    public void testPayWithBalanceRaisedByEvent() throws Exception {
        setBalance(payer, new BigDecimal(200));
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onBalanceUpdate(final UserBalanceUpdateEvent event) {
                if (event.getPlayer().equals(receiver.getBase())) {
                    event.setNewBalance(maxMoney.add(BigDecimal.ONE));
                }
            }
        }, ess);

        pay("100");

        assertBalance(new BigDecimal(200), payer);
        assertBalance(BigDecimal.ZERO, receiver);
    }

    @Test
    public void testRefundIsNotReportedAsPayment() throws Exception {
        setBalance(payer, new BigDecimal(200));
        setBalance(receiver, maxMoney);
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onBalanceUpdate(final UserBalanceUpdateEvent event) {
                if (event.getCause() == UserBalanceUpdateEvent.Cause.COMMAND_PAY && event.getNewBalance().compareTo(event.getOldBalance()) > 0) {
                    event.setNewBalance(event.getNewBalance().add(BigDecimal.TEN));
                }
            }
        }, ess);

        pay("100");

        assertBalance(new BigDecimal(200), payer);
        assertBalance(maxMoney, receiver);
    }

    @Test
    public void testRefundMatchesDebitChangedByEvent() throws Exception {
        setBalance(payer, new BigDecimal(200));
        setBalance(receiver, maxMoney);
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onBalanceUpdate(final UserBalanceUpdateEvent event) {
                if (event.getNewBalance().compareTo(event.getOldBalance()) < 0) {
                    event.setNewBalance(event.getNewBalance().add(BigDecimal.TEN));
                }
            }
        }, ess);

        pay("100");

        assertBalance(new BigDecimal(200), payer);
        assertBalance(maxMoney, receiver);
    }

    @Test
    public void testPayWithPayerBalanceRaisedByEvent() throws Exception {
        setBalance(payer, new BigDecimal(200));
        server.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onBalanceUpdate(final UserBalanceUpdateEvent event) {
                if (event.getPlayer().equals(payer.getBase())) {
                    event.setNewBalance(maxMoney.add(BigDecimal.ONE));
                }
            }
        }, ess);

        pay("100");

        assertBalance(new BigDecimal(200), payer);
        assertBalance(BigDecimal.ZERO, receiver);
    }

    @Test
    public void testPayWithoutLayerOverMaxMoneyChangesNothing() throws Exception {
        EconomyLayers.onPluginDisable(economyPlugin);
        payer.setMoney(new BigDecimal(200));
        receiver.setMoney(maxMoney);

        pay("100");

        assertBalance(new BigDecimal(200), payer);
        assertBalance(maxMoney, receiver);
        EconomyLayers.onPluginEnable(economyPlugin);
    }

    @Test
    public void testGiveOverMaxMoneyChangesNothing() {
        setBalance(receiver, maxMoney);

        assertThrows(MaxMoneyException.class, () -> receiver.giveMoney(BigDecimal.ONE));

        assertBalance(maxMoney, receiver);
    }

    @Test
    public void testTakeFromBalanceAboveMaxMoney() {
        setBalance(payer, maxMoney.add(BigDecimal.TEN));

        payer.takeMoney(BigDecimal.ONE);

        assertBalance(maxMoney.add(new BigDecimal(9)), payer);
    }

    @Test
    public void testSellOverMaxMoneyKeepsItems() {
        setBalance(payer, maxMoney);
        final ItemStack item = new ItemStack(Material.DIRT, 5);
        ess.getWorth().setPrice(ess, item, 1);
        payer.getBase().getInventory().setItemInMainHand(item);
        final Commandsell command = new Commandsell();
        command.setEssentials(ess);

        assertThrows(MaxMoneyException.class, () -> command.run(server, payer, "sell", new String[] {"dirt"}));

        assertBalance(maxMoney, payer);
        assertTrue(payer.getBase().getInventory().contains(Material.DIRT, 5));
    }
}

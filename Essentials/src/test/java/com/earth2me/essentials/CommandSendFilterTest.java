package com.earth2me.essentials;

import com.earth2me.essentials.perm.PermissionsHandler;
import net.ess3.api.IEssentials;
import org.bukkit.Server;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.event.server.PluginEnableEvent;
import org.bukkit.plugin.InvalidDescriptionException;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class CommandSendFilterTest {
    private static final String ESSENTIALS_YML = "name: Essentials\nversion: '1'\nmain: com.earth2me.essentials.Essentials\n"
        + "commands:\n"
        + "  home:\n    aliases: [ehome, homes, ehomes]\n"
        + "  msg:\n    aliases: [m, tell, etell, w]\n"
        + "  r:\n    aliases: [reply, er]\n"
        + "  spawnmob:\n    aliases: espawnmob\n";
    private static final String SPAWN_YML = "name: EssentialsSpawn\nversion: '1'\nmain: com.earth2me.essentials.spawn.EssentialsSpawn\n"
        + "commands:\n"
        + "  spawn:\n    aliases: [espawn]\n";
    private static final String OTHER_YML = "name: OtherPlugin\nversion: '1'\nmain: org.example.OtherPlugin\n";

    private final Map<String, PluginCommand> knownCommands = new ConcurrentHashMap<>();
    private final List<String> lookups = new ArrayList<>();
    private final Set<String> permissions = ConcurrentHashMap.newKeySet();
    private final List<Plugin> plugins = new ArrayList<>();

    private IEssentials ess;
    private Server server;
    private ISettings settings;
    private AlternativeCommandsHandler alternatives;
    private PermissionsHandler permissionsHandler;
    private Player player;
    private User user;
    private Plugin otherPlugin;

    @BeforeEach
    public void setUp() throws InvalidDescriptionException {
        ess = mock(IEssentials.class);
        server = mock(Server.class);
        final PluginManager pluginManager = mock(PluginManager.class);
        settings = mock(ISettings.class);
        alternatives = mock(AlternativeCommandsHandler.class);
        permissionsHandler = mock(PermissionsHandler.class);
        player = mock(Player.class);
        user = mock(User.class);
        otherPlugin = mock(Plugin.class);

        when(ess.getServer()).thenReturn(server);
        when(ess.getSettings()).thenReturn(settings);
        when(ess.getAlternativeCommandsHandler()).thenReturn(alternatives);
        when(ess.getPermissionsHandler()).thenReturn(permissionsHandler);
        when(ess.getUser(player)).thenReturn(user);
        when(ess.getDescription()).thenReturn(description(ESSENTIALS_YML));
        when(otherPlugin.getDescription()).thenReturn(description(OTHER_YML));
        when(server.getPluginManager()).thenReturn(pluginManager);
        when(pluginManager.getPlugins()).thenAnswer(inv -> plugins.toArray(new Plugin[0]));
        when(server.getPluginCommand(anyString())).thenAnswer(inv -> {
            final String label = inv.getArgument(0);
            synchronized (lookups) {
                lookups.add(label);
            }
            return knownCommands.get(label);
        });
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(user.isAuthorized(anyString())).thenAnswer(inv -> permissions.contains(inv.<String>getArgument(0)));

        plugins.add(ess);
        plugins.add(otherPlugin);
        register("essentials", command("home", ess), "home", "ehome", "homes", "ehomes");
        register("essentials", command("msg", ess), "msg", "m", "tell", "etell", "w");
        register("essentials", command("r", ess), "r", "reply", "er");
        register("essentials", command("spawnmob", ess), "spawnmob", "espawnmob");
    }

    @Test
    public void testDoesNotLookUpCommandsOtherPluginsDeclare() {
        final List<String> otherLabels = new ArrayList<>();
        for (int i = 0; i < 5000; i++) {
            final PluginCommand command = command("other" + i, otherPlugin);
            register("otherplugin", command, "other" + i);
            otherLabels.add("other" + i);
            otherLabels.add("otherplugin:other" + i);
        }
        // Vanilla commands sharing a name with an Essentials alias, as sent under their namespace.
        otherLabels.add("minecraft:tell");
        otherLabels.add("minecraft:w");

        final Predicate<String> filter = newFilter().apply(player);
        for (final String label : otherLabels) {
            assertFalse(filter.test(label), label);
        }
        for (final String label : knownCommandLabels("essentials")) {
            assertTrue(filter.test(label), label);
        }

        for (final String label : otherLabels) {
            assertFalse(lookups.contains(label), "looked up " + label);
        }
        assertEquals(knownCommandLabels("essentials").size(), lookups.size(), "each Essentials label should be looked up exactly once");
    }

    @Test
    public void testHidesCommandsWithoutPermission() {
        permissions.add("essentials.home");
        // /r is checked against the /msg permission.
        permissions.add("essentials.msg");

        final Predicate<String> filter = newFilter().apply(player);
        for (final String label : new String[] {"home", "ehome", "essentials:homes", "msg", "essentials:tell", "r", "essentials:reply"}) {
            assertFalse(filter.test(label), label);
        }
        for (final String label : new String[] {"spawnmob", "espawnmob", "essentials:spawnmob"}) {
            assertTrue(filter.test(label), label);
        }
    }

    @Test
    public void testChecksPermissionOncePerCommand() {
        final Predicate<String> filter = newFilter().apply(player);
        for (final String label : new String[] {"home", "ehome", "homes", "ehomes", "essentials:home", "essentials:ehome"}) {
            assertTrue(filter.test(label), label);
        }
        verify(user, times(1)).isAuthorized("essentials.home");
    }

    @Test
    public void testKeepsLabelsTakenOverByOtherPlugins() {
        knownCommands.put("home", command("home", otherPlugin));

        final Predicate<String> filter = newFilter().apply(player);
        assertFalse(filter.test("home"));
        assertTrue(filter.test("essentials:home"));
    }

    @Test
    public void testKeepsLabelsWithAlternativesUnlessOverridden() {
        final PluginCommand alternative = command("home", otherPlugin);
        when(alternatives.getAlternative("home")).thenReturn(alternative);
        assertFalse(newFilter().apply(player).test("home"));

        when(settings.isCommandOverridden("home")).thenReturn(true);
        assertTrue(newFilter().apply(player).test("home"));
    }

    @Test
    public void testIgnoresDisabledCommandsRemovedFromCommandMap() {
        final EssentialsPlayerListener.CommandSendFilter filter = newFilter();
        final PluginCommand removed = knownCommands.remove("spawnmob");
        assertFalse(filter.apply(player).test("spawnmob"));
        assertTrue(filter.apply(player).test("espawnmob"));

        // Re-enabled after a reload.
        knownCommands.put("spawnmob", removed);
        assertTrue(filter.apply(player).test("spawnmob"));
    }

    @Test
    public void testReflectsPermissionChangesOnEverySend() {
        final EssentialsPlayerListener.CommandSendFilter filter = newFilter();
        assertTrue(filter.apply(player).test("home"));

        // e.g. the player was opped, which resends the command tree.
        permissions.add("essentials.home");
        assertFalse(filter.apply(player).test("home"));

        permissions.remove("essentials.home");
        assertTrue(filter.apply(player).test("home"));

        verify(permissionsHandler, times(3)).invalidatePermissionCache(player.getUniqueId());
        final InOrder order = inOrder(permissionsHandler, user);
        order.verify(permissionsHandler).invalidatePermissionCache(player.getUniqueId());
        order.verify(user).isAuthorized("essentials.home");
    }

    @Test
    public void testPicksUpAddonsEnabledLater() throws InvalidDescriptionException {
        final EssentialsPlayerListener.CommandSendFilter filter = newFilter();
        final Plugin spawn = mock(SpawnAddon.class);
        when(spawn.getDescription()).thenReturn(description(SPAWN_YML));
        register("essentialsspawn", command("spawn", spawn), "spawn", "espawn");
        plugins.add(spawn);

        assertFalse(filter.apply(player).test("spawn"));
        assertFalse(lookups.contains("spawn"));

        filter.onPluginEnable(enableEvent(spawn));
        final Predicate<String> predicate = filter.apply(player);
        for (final String label : new String[] {"spawn", "espawn", "essentialsspawn:spawn", "essentialsspawn:espawn"}) {
            assertTrue(predicate.test(label), label);
        }
    }

    @Test
    public void testFiltersConcurrently() throws Exception {
        permissions.add("essentials.home");
        final EssentialsPlayerListener.CommandSendFilter filter = newFilter();
        final List<String> labels = new ArrayList<>(knownCommandLabels("essentials"));
        for (int i = 0; i < 20; i++) {
            register("otherplugin", command("other" + i, otherPlugin), "other" + i);
            labels.add("other" + i);
        }

        final ExecutorService executor = Executors.newFixedThreadPool(8);
        final AtomicBoolean running = new AtomicBoolean(true);
        try {
            final Future<?> reloader = executor.submit(() -> {
                while (running.get()) {
                    filter.onPluginEnable(enableEvent(ess));
                }
            });
            final List<Future<?>> senders = new ArrayList<>();
            for (int t = 0; t < 7; t++) {
                senders.add(executor.submit(() -> {
                    for (int i = 0; i < 50; i++) {
                        final Predicate<String> predicate = filter.apply(player);
                        for (final String label : labels) {
                            final boolean expectHidden = !label.startsWith("other") && !label.contains("home");
                            assertEquals(expectHidden, predicate.test(label), label);
                        }
                    }
                }));
            }
            for (final Future<?> sender : senders) {
                sender.get(30, TimeUnit.SECONDS);
            }
            running.set(false);
            reloader.get(30, TimeUnit.SECONDS);
        } finally {
            running.set(false);
            executor.shutdownNow();
        }
    }

    private EssentialsPlayerListener.CommandSendFilter newFilter() {
        return new EssentialsPlayerListener(ess).new CommandSendFilter();
    }

    private List<String> knownCommandLabels(final String namespace) {
        final List<String> labels = new ArrayList<>();
        for (final Map.Entry<String, PluginCommand> entry : knownCommands.entrySet()) {
            if (entry.getValue().getPlugin() == ess && (!entry.getKey().contains(":") || entry.getKey().startsWith(namespace + ":"))) {
                labels.add(entry.getKey());
            }
        }
        return labels;
    }

    private void register(final String namespace, final PluginCommand command, final String... labels) {
        for (final String label : labels) {
            knownCommands.put(label, command);
            knownCommands.put(namespace + ":" + label, command);
        }
    }

    private static PluginCommand command(final String name, final Plugin owner) {
        final PluginCommand command = mock(PluginCommand.class);
        when(command.getName()).thenReturn(name);
        when(command.getPlugin()).thenReturn(owner);
        return command;
    }

    private static PluginEnableEvent enableEvent(final Plugin plugin) {
        final PluginEnableEvent event = mock(PluginEnableEvent.class);
        when(event.getPlugin()).thenReturn(plugin);
        return event;
    }

    private static PluginDescriptionFile description(final String yaml) throws InvalidDescriptionException {
        return new PluginDescriptionFile(new StringReader(yaml));
    }

    // Lives in an EssentialsX package, so the filter treats it as an official addon.
    private abstract static class SpawnAddon implements Plugin {
    }
}

package com.earth2me.essentials.commands;

import com.earth2me.essentials.CommandSource;
import com.earth2me.essentials.User;
import com.earth2me.essentials.userstorage.IUserMap;
import org.bukkit.Server;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

public class Commandofflineplayers extends EssentialsCommand {
    static final int PAGE_SIZE = 10;

    private final AtomicBoolean loading = new AtomicBoolean(false);

    public Commandofflineplayers() {
        super("offlineplayers");
    }

    @Override
    public void run(final Server server, final CommandSource sender, final String commandLabel, final String[] args) {
        final int page = parsePage(args);

        if (page < 1) {
            sender.sendTl("offlinePlayersInvalidPage");
            return;
        }

        if (!loading.compareAndSet(false, true)) {
            sender.sendTl("offlinePlayersBusy");
            return;
        }

        final Set<UUID> onlinePlayers = getOnlinePlayerUUIDs(server);

        sender.sendTl("offlinePlayersLoading");

        ess.runTaskAsynchronously(() -> {
            try {
                final List<OfflinePlayerEntry> players = collectOfflinePlayers(
                        ess.getUsers(), onlinePlayers);

                ess.scheduleSyncDelayedTask(() -> {
                    if (sender.isPlayer() && !sender.getPlayer().isOnline()) {
                        return;
                    }

                    if (!sender.isAuthorized("essentials.offlineplayers")) {
                        return;
                    }

                    final Set<UUID> currentlyOnline = getOnlinePlayerUUIDs(server);
                    players.removeIf(entry -> currentlyOnline.contains(entry.uuid));

                    showPage(sender, players, page);
                });
            } catch (final Exception exception) {
                ess.scheduleSyncDelayedTask(() ->
                        showError(sender.getSender(), exception, commandLabel));
            } finally {
                loading.set(false);
            }
        });
    }

    static int parsePage(final String[] args) {
        if (args.length == 0) {
            return 1;
        }

        if (args.length != 1) {
            return -1;
        }

        try {
            final int page = Integer.parseInt(args[0]);
            return page > 0 ? page : -1;
        } catch (final NumberFormatException exception) {
            return -1;
        }
    }

    private Set<UUID> getOnlinePlayerUUIDs(final Server server) {
        final Set<UUID> players = new HashSet<>();

        for (final Player player : server.getOnlinePlayers()) {
            players.add(player.getUniqueId());
        }

        return players;
    }

    static List<OfflinePlayerEntry> collectOfflinePlayers(
            final IUserMap users, final Set<UUID> onlinePlayers) {
        final List<OfflinePlayerEntry> players = new ArrayList<>();
        final Set<UUID> storedPlayers = new HashSet<>(users.getAllUserUUIDs());

        for (final UUID uuid : storedPlayers) {
            if (onlinePlayers.contains(uuid)) {
                continue;
            }

            final User user = users.loadUncachedUser(uuid);

            if (user == null || user.isNPC()) {
                continue;
            }

            final String name = user.getLastAccountName();

            if (name == null || name.trim().isEmpty()) {
                continue;
            }

            players.add(new OfflinePlayerEntry(uuid, name));
        }

        players.sort(Comparator
                .comparing((OfflinePlayerEntry entry) -> entry.name,
                        String.CASE_INSENSITIVE_ORDER)
                .thenComparing(entry -> entry.uuid));

        return players;
    }

    static int getPageCount(final int total) {
        return total == 0 ? 0 : (total - 1) / PAGE_SIZE + 1;
    }

    static List<OfflinePlayerEntry> getPage(
            final List<OfflinePlayerEntry> players, final int page) {
        if (page < 1 || page > getPageCount(players.size())) {
            return Collections.emptyList();
        }

        final int start = (page - 1) * PAGE_SIZE;
        final int end = start + Math.min(PAGE_SIZE, players.size() - start);

        return players.subList(start, end);
    }

    private void showPage(final CommandSource sender,
                          final List<OfflinePlayerEntry> players,
                          final int page) {
        if (players.isEmpty()) {
            sender.sendTl("offlinePlayersEmpty");
            return;
        }

        final int totalPages = getPageCount(players.size());

        if (page > totalPages) {
            sender.sendTl("offlinePlayersPageOutOfRange", totalPages);
            return;
        }

        sender.sendTl("offlinePlayersHeader",
                page, totalPages, players.size());

        for (final OfflinePlayerEntry player : getPage(players, page)) {
            sender.sendTl("offlinePlayersEntry", player.name, player.uuid.toString());
        }
    }

    @Override
    protected List<String> getTabCompleteOptions(
            final Server server, final CommandSource sender,
            final String commandLabel, final String[] args) {
        return Collections.emptyList();
    }

    static final class OfflinePlayerEntry {
        final UUID uuid;
        final String name;

        OfflinePlayerEntry(final UUID uuid, final String name) {
            this.uuid = uuid;
            this.name = name;
        }
    }
}

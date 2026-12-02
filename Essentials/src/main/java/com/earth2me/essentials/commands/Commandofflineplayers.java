package com.earth2me.essentials.commands;

import com.earth2me.essentials.CommandSource;
import com.earth2me.essentials.User;
import com.earth2me.essentials.userstorage.IUserMap;
import com.earth2me.essentials.utils.DateUtil;
import org.bukkit.Server;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public class Commandofflineplayers extends EssentialsCommand {
    static final int PAGE_SIZE = 10;
    static final long CACHE_DURATION = TimeUnit.SECONDS.toNanos(30);

    private final PlayerCache cache = new PlayerCache();

    public void invalidateCache() {
        cache.invalidate();
    }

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

        final CachedPlayers currentCache = cache.getFresh(System.nanoTime());

        if (currentCache != null) {
            showCachedPage(server, sender, currentCache.players, page);
            return;
        }

        if (!loading.compareAndSet(false, true)) {
            sender.sendTl("offlinePlayersBusy");
            return;
        }

        try {
            final long generation = cache.getGeneration();
            final Set<UUID> onlinePlayers = getOnlinePlayerUUIDs(server);
            sender.sendTl("offlinePlayersLoading");

            ess.runTaskAsynchronously(() -> {
                try {
                    final List<OfflinePlayerEntry> players =
                            collectOfflinePlayers(ess.getUsers(), onlinePlayers);

                    ess.scheduleSyncDelayedTask(() -> {
                        try {
                            final CachedPlayers refreshed =
                                    new CachedPlayers(players, System.nanoTime());

                            if (!cache.publish(generation, refreshed)) {
                                if (canReceiveResults(sender)) {
                                    sender.sendTl("offlinePlayersChanged");
                                }
                                return;
                            }

                            showCachedPage(server, sender, refreshed.players, page);
                        } finally {
                            loading.set(false);
                        }
                    });
                } catch (final Exception exception) {
                    loading.set(false);
                    ess.scheduleSyncDelayedTask(() -> {
                        if (canReceiveResults(sender)) {
                            showError(sender.getSender(), exception, commandLabel);
                        }
                    });
                }
            });
        } catch (final RuntimeException exception) {
            loading.set(false);
            throw exception;
        }
    }

    private boolean canReceiveResults(final CommandSource sender) {
        return (!sender.isPlayer() || sender.getPlayer().isOnline())
                && sender.isAuthorized("essentials.offlineplayers");
    }

    private void showCachedPage(final Server server, final CommandSource sender,
                                final List<OfflinePlayerEntry> players, final int page) {
        if (canReceiveResults(sender)) {
            showPage(sender, filterOnlinePlayers(
                    players, getOnlinePlayerUUIDs(server)), page);
        }
    }

    static List<OfflinePlayerEntry> filterOnlinePlayers(
            final List<OfflinePlayerEntry> players, final Set<UUID> onlinePlayers) {
        final List<OfflinePlayerEntry> result = new ArrayList<>(players);
        result.removeIf(player -> onlinePlayers.contains(player.uuid));
        return result;
    }

    static boolean hasKnownLastSeen(final long lastLogout, final long now) {
        return lastLogout > 0 && lastLogout <= now;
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

            players.add(new OfflinePlayerEntry(uuid, name, user.getLastLogout()));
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
            if (hasKnownLastSeen(player.lastLogout, System.currentTimeMillis())) {
                sender.sendTl("offlinePlayersEntry", player.name, player.uuid.toString(),
                        DateUtil.formatDateDiff(player.lastLogout));
            } else {
                sender.sendTl("offlinePlayersEntryUnknown", player.name, player.uuid.toString());
            }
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

        final long lastLogout;

        OfflinePlayerEntry(final UUID uuid, final String name, final long lastLogout) {
            this.uuid = uuid;
            this.name = name;
            this.lastLogout = lastLogout;
        }
    }

    static final class PlayerCache {
        private long generation;
        private CachedPlayers current;

        synchronized long getGeneration() {
            return generation;
        }

        synchronized void invalidate() {
            generation++;
            current = null;
        }

        synchronized CachedPlayers getFresh(final long now) {
            return current != null && current.isFresh(now) ? current : null;
        }

        synchronized boolean publish(final long expectedGeneration,
                                     final CachedPlayers players) {
            if (generation != expectedGeneration) {
                return false;
            }

            current = players;
            return true;
        }
    }

    static final class CachedPlayers {
        final List<OfflinePlayerEntry> players;
        private final long createdAt;

        CachedPlayers(final List<OfflinePlayerEntry> players, final long createdAt) {
            this.players = Collections.unmodifiableList(new ArrayList<>(players));
            this.createdAt = createdAt;
        }

        boolean isFresh(final long now) {
            final long age = now - createdAt;
            return age >= 0 && age < CACHE_DURATION;
        }
    }
}

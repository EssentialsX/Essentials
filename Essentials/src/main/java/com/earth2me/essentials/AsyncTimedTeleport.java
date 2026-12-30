package com.earth2me.essentials;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.bukkit.Location;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;

import net.ess3.api.IEssentials;
import net.ess3.api.IUser;
import net.essentialsx.api.v2.events.TeleportWarmupCancelledEvent;
import net.essentialsx.api.v2.events.TeleportWarmupCancelledEvent.CancelReason;

public class AsyncTimedTeleport implements Runnable {
    private static final double WARMUP_MOVE_TOLERANCE_SQUARED = 1.0E-4;
    private final IUser teleportOwner;
    private final IUser timer_teleporter;
    private final IEssentials ess;
    private final AsyncTeleport teleport;
    private final UUID timer_teleportee;
    private final long timer_started; // time this task was initiated
    private final long timer_delay; // how long to delay the teleportPlayer
    private final CompletableFuture<Boolean> parentFuture;
    private final double timer_initX;
    private final double timer_initY;
    private final double timer_initZ;
    private final ITarget timer_teleportTarget;
    private final boolean timer_respawn;
    private final boolean timer_canMove;
    private final Trade timer_chargeFor;
    private final TeleportCause timer_cause;
    private int timer_task;
    private double timer_health;

    AsyncTimedTeleport(final IUser user, final IEssentials ess, final AsyncTeleport teleport, final long delay, final IUser teleportUser, final ITarget target, final Trade chargeFor, final TeleportCause cause, final boolean respawn) {
        this(user, ess, teleport, delay, null, user, teleportUser, target, chargeFor, cause, respawn);
    }

    AsyncTimedTeleport(final IUser user, final IEssentials ess, final AsyncTeleport teleport, final long delay, final CompletableFuture<Boolean> future, final IUser teleporter, final IUser teleportUser, final ITarget target, final Trade chargeFor, final TeleportCause cause, final boolean respawn) {
        this.teleportOwner = user;
        this.timer_teleporter = teleporter;
        this.ess = ess;
        this.teleport = teleport;
        this.timer_started = System.currentTimeMillis();
        this.timer_delay = delay;
        this.timer_health = teleportUser.getBase().getHealth();
        this.timer_initX = teleportUser.getBase().getLocation().getX();
        this.timer_initY = teleportUser.getBase().getLocation().getY();
        this.timer_initZ = teleportUser.getBase().getLocation().getZ();
        this.timer_teleportee = teleportUser.getBase().getUniqueId();
        this.timer_teleportTarget = target;
        this.timer_chargeFor = chargeFor;
        this.timer_cause = cause;
        this.timer_respawn = respawn;
        this.timer_canMove = user.isAuthorized("essentials.teleport.timer.move");

        timer_task = ess.runTaskTimerAsynchronously(this, 20, 20).getTaskId();

        if (future != null) {
            this.parentFuture = future;
            return;
        }

        final CompletableFuture<Boolean> cFuture = new CompletableFuture<>();
        cFuture.exceptionally(e -> {
            ess.showError(teleportOwner.getSource(), e, "\\ teleport");
            return false;
        });
        this.parentFuture = cFuture;
    }

    @Override
    public void run() {

        if (teleportOwner == null || !teleportOwner.getBase().isOnline() || teleportOwner.getBase().getLocation() == null) {
            cancelTimer(false);
            return;
        }

        final IUser teleportUser = ess.getUser(this.timer_teleportee);

        if (teleportUser == null || !teleportUser.getBase().isOnline()) {
            cancelTimer(false);
            return;
        }

        final Location currLocation = teleportUser.getBase().getLocation();
        if (currLocation == null) {
            cancelTimer(false);
            return;
        }

        if (!timer_canMove && (hasMovedDuringWarmup(timer_initX, timer_initY, timer_initZ, currLocation) || teleportUser.getBase().getHealth() < timer_health)) {
            // user moved, cancelTimer teleportPlayer
            cancelTimer(true);
            return;
        }

        class DelayedTeleportTask implements Runnable {
            @Override
            public void run() {

                timer_health = teleportUser.getBase().getHealth(); // in case user healed, then later gets injured
                final long now = System.currentTimeMillis();
                if (now > timer_started + timer_delay) {
                    try {
                        teleport.cooldown(false);
                    } catch (final Throwable ex) {
                        teleportOwner.sendTl("cooldownWithMessage", ex.getMessage());
                        if (teleportOwner != teleportUser) {
                            teleportUser.sendTl("cooldownWithMessage", ex.getMessage());
                        }
                    }
                    // whoever started the teleport pays, as on the instant path
                    final IUser payer = timer_teleporter != null ? timer_teleporter : teleportOwner;
                    try {
                        cancelTimer(false, false);
                        teleportUser.sendTl("teleportationCommencing");

                        if (timer_chargeFor != null) {
                            timer_chargeFor.isAffordableFor(payer);
                        }

                        if (timer_respawn) {
                            teleport.respawnNow(teleportUser, timer_cause, parentFuture);
                        } else {
                            teleport.nowAsync(timer_teleporter, teleportUser, timer_teleportTarget, timer_cause, parentFuture);
                        }
                        teleport.chargeOnSuccess(timer_chargeFor, payer, parentFuture);

                    } catch (final Exception ex) {
                        ess.showError(payer.getSource(), ex, "\\ teleport");
                    }
                }
            }
        }

        ess.scheduleSyncDelayedTask(new DelayedTeleportTask());
    }

    static boolean hasMovedDuringWarmup(final double initX, final double initY, final double initZ, final Location current) {
        final double deltaX = current.getX() - initX;
        final double deltaY = current.getY() - initY;
        final double deltaZ = current.getZ() - initZ;
        return deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ > WARMUP_MOVE_TOLERANCE_SQUARED;
    }

    //If we need to cancelTimer a pending teleportPlayer call this method
    void cancelTimer(final boolean notifyUser) {
        cancelTimer(notifyUser, true);
    }

    private void cancelTimer(final boolean notifyUser, final boolean completeFuture) {
        if (timer_task == -1) {
            return;
        }
        try {
            ess.getServer().getScheduler().cancelTask(timer_task);

            final IUser teleportUser = ess.getUser(this.timer_teleportee);
            if (teleportUser != null && teleportUser.getBase() != null) {
                final TeleportWarmupCancelledEvent.CancelReason cancelReason = teleportUser.getBase().isOnline() ? CancelReason.MOVE : CancelReason.LEAVE;
                final TeleportWarmupCancelledEvent event = new TeleportWarmupCancelledEvent(teleportUser.getBase(), this.teleport.getTpType(), cancelReason, notifyUser);
                ess.getServer().getPluginManager().callEvent(event);
            }

            if (notifyUser) {
                teleportOwner.sendTl("pendingTeleportCancelled");
                if (timer_teleportee != null && !timer_teleportee.equals(teleportOwner.getBase().getUniqueId())) {
                    ess.getUser(timer_teleportee).sendTl("pendingTeleportCancelled");
                }
            }
        } finally {
            timer_task = -1;
            if (completeFuture) {
                parentFuture.complete(false);
            }
        }
    }
}

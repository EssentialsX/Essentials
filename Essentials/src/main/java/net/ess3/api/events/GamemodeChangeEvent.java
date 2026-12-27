package net.ess3.api.events;

import net.ess3.api.IUser;
import org.bukkit.GameMode;
import org.bukkit.event.HandlerList;

/**
 * Fired when a user's game mode is changed using /gamemode.
 */
public class GamemodeChangeEvent extends StateChangeEvent {
    private static final HandlerList handlers = new HandlerList();
    private final GameMode gameMode;

    public GamemodeChangeEvent(final IUser affected, final IUser controller, final GameMode gameMode) {
        super(affected, controller);
        this.gameMode = gameMode;
    }

    /**
     * Get the game mode the user will be changed to.
     *
     * @return The new game mode.
     */
    public GameMode getGameMode() {
        return this.gameMode;
    }

    @Override
    public HandlerList getHandlers() {
        return handlers;
    }

    public static HandlerList getHandlerList() {
        return handlers;
    }
}

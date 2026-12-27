package net.ess3.api.events;

import net.ess3.api.IUser;
import org.bukkit.Material;
import org.bukkit.event.HandlerList;

/**
 * Fired when a user's unlimited item status is toggled using /unlimited.
 */
public class UnlimitedItemToggleEvent extends StatusChangeEvent {
    private static final HandlerList handlers = new HandlerList();
    private final Material material;

    public UnlimitedItemToggleEvent(final IUser affected, final IUser controller, final Material material, final boolean enabled) {
        super(affected, controller, enabled);
        this.material = material;
    }

    /**
     * Get the material whose unlimited status is being toggled.
     *
     * @return The affected material.
     */
    public Material getMaterial() {
        return this.material;
    }

    @Override
    public HandlerList getHandlers() {
        return handlers;
    }

    public static HandlerList getHandlerList() {
        return handlers;
    }
}

package com.github.kdgaming0.enhancedstorage.storage.capture;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Tracks which container menus have received their contents from the server.
 * Until that happens the client-side menu is all air, which must not be
 * mistaken for a genuinely empty storage page: capturing then would overwrite
 * real cached contents with nothing.
 *
 * <p>State is kept per menu object, not per container id. The server reuses
 * ids, but every opened screen gets a brand new menu, so nothing can go stale.
 * The map is weak, so closed menus are forgotten automatically. All callers run
 * on the main client thread.</p>
 */
public final class ContainerContentTracker {

    private static final Map<AbstractContainerMenu, State> states = new WeakHashMap<>();

    private ContainerContentTracker() {
    }

    /**
     * The full contents of a container arrived.
     */
    public static void markReceived(int containerId) {
        AbstractContainerMenu menu = menuWithId(containerId);
        if (menu == null) return;

        State state = states.get(menu);
        if (state == null) {
            state = new State();
            states.put(menu, state);
        }
        state.received = true;
        state.changed = true;
    }

    // ------------------------------------------------------------------
    // Called when packets arrive (by id, because that is all a packet knows)
    // ------------------------------------------------------------------

    /**
     * A single slot changed. Ignored until the full contents have arrived.
     */
    public static void markChanged(int containerId) {
        AbstractContainerMenu menu = menuWithId(containerId);
        if (menu == null) return;

        markLocalChange(menu);
    }

    /**
     * The menu changed. Also called for the player's own clicks, which the server doesn't send back.
     */
    public static void markLocalChange(AbstractContainerMenu menu) {
        State state = states.get(menu);
        if (state != null && state.received) {
            state.changed = true;
        }
    }

    public static boolean hasReceived(AbstractContainerMenu menu) {
        State state = states.get(menu);
        return state != null && state.received;
    }

    // ------------------------------------------------------------------
    // Called by the capture code (by menu)
    // ------------------------------------------------------------------

    /**
     * True once per change: returns true, then false until the next change.
     */
    public static boolean consumeChanged(AbstractContainerMenu menu) {
        State state = states.get(menu);
        if (state == null || !state.changed) return false;
        state.changed = false;
        return true;
    }

    /**
     * Forget everything. Called when joining or leaving a server.
     */
    public static void reset() {
        states.clear();
    }

    /**
     * The menu a container packet is talking about: the player's currently open menu,
     * if its id matches. Player inventory (id 0) and stale ids are ignored.
     */
    private static AbstractContainerMenu menuWithId(int containerId) {
        if (containerId == 0) return null;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return null;

        AbstractContainerMenu menu = player.containerMenu;
        return (menu != player.inventoryMenu && menu.containerId == containerId) ? menu : null;
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private static final class State {
        boolean changed;
        boolean received;
    }
}
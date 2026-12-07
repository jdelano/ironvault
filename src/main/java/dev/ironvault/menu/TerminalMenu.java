package dev.ironvault.menu;

import org.jspecify.annotations.Nullable;

/** A terminal screen's menu: where it was opened from, and which Universal Terminal tab it is, if any. */
public interface TerminalMenu {
    /** The host on the server; null on the client. */
    @Nullable GridHost host();

    /** The tab this screen is inside a Universal Terminal, or null outside one. */
    @Nullable TerminalKind universalTab();

    void setUniversalTab(@Nullable TerminalKind tab);

    /** Whether this was opened from a wireless terminal (its screens leave room for the card panel). */
    default boolean wireless() {
        return false;
    }

    default void setWireless(boolean wireless) {
    }
}

package dev.ironvault.client;

import org.jspecify.annotations.Nullable;

/**
 * Bridge to a recipe viewer's search bar (JEI or REI), set by the optional plugin for that viewer. When no viewer is
 * installed, {@link #available()} is false and the terminal hides its sync button.
 */
public final class SearchSync {
    public interface Bridge {
        String get();

        void set(String text);
    }

    private static @Nullable Bridge bridge;

    private SearchSync() {
    }

    public static void setBridge(@Nullable Bridge b) {
        bridge = b;
    }

    public static boolean available() {
        return bridge != null;
    }

    public static @Nullable String get() {
        return bridge == null ? null : bridge.get();
    }

    public static void set(String text) {
        if (bridge != null) bridge.set(text);
    }
}

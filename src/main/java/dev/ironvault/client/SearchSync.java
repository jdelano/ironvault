package dev.ironvault.client;

import org.jspecify.annotations.Nullable;

/**
 * Bridge to a recipe viewer's search bar (JEI), set by the optional JEI plugin. When no viewer is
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

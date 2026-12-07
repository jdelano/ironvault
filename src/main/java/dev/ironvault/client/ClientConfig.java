package dev.ironvault.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Client-only settings in config/ironvault-client.toml. */
public final class ClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue JEI_SEARCH_SYNC = BUILDER
            .comment("Keep the terminal search box and JEI's search bar in sync (toggle with the button in any terminal).")
            .define("jeiSearchSync", false);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private ClientConfig() {
    }

    public static boolean jeiSync() {
        return SPEC.isLoaded() && JEI_SEARCH_SYNC.getAsBoolean();
    }

    public static void setJeiSync(boolean value) {
        if (!SPEC.isLoaded()) return;
        JEI_SEARCH_SYNC.set(value);
        JEI_SEARCH_SYNC.save();
    }
}

package dev.ironvault;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Settings in config/ironvault-common.toml. */
public final class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue REQUIRE_POWER = BUILDER
            .comment("If true, storage networks need a Power Cell with energy to work.",
                    "Set to false to run every network for free.")
            .define("requirePower", true);

    public static final ModConfigSpec.IntValue COAL_GENERATOR_OUTPUT = BUILDER
            .comment("FE per tick produced by a burning Coal Generator.")
            .defineInRange("coalGeneratorOutput", 20, 1, 100_000);

    public static final ModConfigSpec.IntValue SOLAR_PANEL_OUTPUT = BUILDER
            .comment("FE per tick produced by a Solar Panel in clear daylight (halved in rain).")
            .defineInRange("solarPanelOutput", 8, 1, 100_000);

    public static final ModConfigSpec.IntValue POTATO_BATTERY_OUTPUT = BUILDER
            .comment("FE per tick produced by a Potato Battery, day and night, forever.")
            .defineInRange("potatoBatteryOutput", 2, 1, 100_000);

    public static final ModConfigSpec.IntValue ADVANCED_WIRELESS_CHUNKS = BUILDER
            .comment("Most chunks one Advanced Wireless Hub or Advanced Wireless Client keeps loaded while it is linked:",
                    "its own chunk, then the chunks holding the network cabled to it (and the machines and storage",
                    "that network touches), nearest first. 0 turns chunk loading off.")
            .defineInRange("advancedWirelessChunks", 9, 0, 256);

    public static final ModConfigSpec.BooleanValue ACCESS_CONTROL = BUILDER
            .comment("If true, a Network Lock keeps its network to its owner and the players they trust",
                    "(/ironvault trust <player>). Set to false to make every lock do nothing.")
            .define("accessControl", true);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private Config() {
    }

    public static boolean requirePower() {
        return !SPEC.isLoaded() || REQUIRE_POWER.getAsBoolean();
    }

    public static boolean accessControl() {
        return !SPEC.isLoaded() || ACCESS_CONTROL.getAsBoolean();
    }

    public static int advancedWirelessChunks() {
        return SPEC.isLoaded() ? ADVANCED_WIRELESS_CHUNKS.getAsInt() : 9;
    }
}

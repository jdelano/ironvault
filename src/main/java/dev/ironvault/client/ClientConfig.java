package dev.ironvault.client;

import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.TranslatableEnum;

/** Client-only settings in config/ironvault-client.toml (also editable from the Mods screen). */
public final class ClientConfig {
    /** How every Ironvault window is drawn. */
    public enum Theme implements TranslatableEnum {
        /** Classic Mac OS look: pinstriped title bar, close box, light body, 1 px black outlines. */
        SYSTEM7,
        /** The standard Minecraft container look. */
        VANILLA;

        @Override
        public Component getTranslatedName() {
            return Component.translatable("ironvault.configuration.theme." + name().toLowerCase(Locale.ROOT));
        }
    }

    /** Terminal height: a number of item rows, or as tall as the game window allows. */
    public enum TerminalHeight implements TranslatableEnum {
        SMALL(4), MEDIUM(6), TALL(9), AUTO(-1);

        public final int rows;

        TerminalHeight(int rows) {
            this.rows = rows;
        }

        public TerminalHeight next() {
            return values()[(ordinal() + 1) % values().length];
        }

        @Override
        public Component getTranslatedName() {
            return Component.translatable("gui.ironvault.height." + name().toLowerCase(Locale.ROOT));
        }
    }

    /** Terminal width in item columns. */
    public enum TerminalWidth implements TranslatableEnum {
        NARROW(9), MEDIUM(12), WIDE(15);

        public final int columns;

        TerminalWidth(int columns) {
            this.columns = columns;
        }

        public TerminalWidth next() {
            return values()[(ordinal() + 1) % values().length];
        }

        @Override
        public Component getTranslatedName() {
            return Component.translatable("gui.ironvault.width.columns", columns);
        }
    }

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.EnumValue<Theme> THEME = BUILDER
            .comment("Window style for every Iron Vault screen: SYSTEM7 (classic Mac OS) or VANILLA (standard Minecraft).")
            .defineEnum("theme", Theme.SYSTEM7);

    public static final ModConfigSpec.EnumValue<TerminalHeight> TERMINAL_HEIGHT = BUILDER
            .comment("Terminal height: SMALL, MEDIUM, TALL, or AUTO (as tall as the game window allows).",
                    "Also changed with the height button in any terminal.")
            .defineEnum("terminalHeight", TerminalHeight.MEDIUM);

    public static final ModConfigSpec.EnumValue<TerminalWidth> TERMINAL_WIDTH = BUILDER
            .comment("Terminal width: NARROW (9 columns), MEDIUM (12) or WIDE (15).",
                    "Also changed with the width button in any terminal.")
            .defineEnum("terminalWidth", TerminalWidth.NARROW);

    public static final ModConfigSpec.BooleanValue JEI_SEARCH_SYNC = BUILDER
            .comment("Keep the terminal search box and the recipe viewer's (JEI or REI) search bar in sync (toggle with the button in any terminal).")
            .define("jeiSearchSync", false);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private ClientConfig() {
    }

    public static Theme theme() {
        return SPEC.isLoaded() ? THEME.get() : Theme.SYSTEM7;
    }

    public static TerminalHeight terminalHeight() {
        return SPEC.isLoaded() ? TERMINAL_HEIGHT.get() : TerminalHeight.MEDIUM;
    }

    public static TerminalWidth terminalWidth() {
        return SPEC.isLoaded() ? TERMINAL_WIDTH.get() : TerminalWidth.NARROW;
    }

    public static void setTerminalHeight(TerminalHeight value) {
        if (!SPEC.isLoaded()) return;
        TERMINAL_HEIGHT.set(value);
        TERMINAL_HEIGHT.save();
    }

    public static void setTerminalWidth(TerminalWidth value) {
        if (!SPEC.isLoaded()) return;
        TERMINAL_WIDTH.set(value);
        TERMINAL_WIDTH.save();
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

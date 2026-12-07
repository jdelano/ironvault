package dev.ironvault.client;

import net.minecraft.client.resources.language.I18n;

/** Short translated strings drawn every frame. */
final class I18nText {
    static String CRAFT = "Craft";

    private I18nText() {
    }

    static {
        if (I18n.exists("gui.ironvault.craft_short")) CRAFT = I18n.get("gui.ironvault.craft_short");
    }
}

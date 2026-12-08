package dev.ironvault.client;

import net.minecraft.client.resources.language.I18n;

/** Short translated strings drawn every frame. */
final class I18nText {
    private I18nText() {
    }

    /** "Craft", shown in place of a count on items that can only be crafted. Read each time, so a language change shows at once. */
    static String craft() {
        return I18n.get("gui.ironvault.craft_short");
    }
}

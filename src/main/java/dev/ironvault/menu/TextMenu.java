package dev.ironvault.menu;

import net.minecraft.world.entity.player.Player;

/** A menu with text fields the client sends with {@link dev.ironvault.packet.MenuTextPayload}. */
public interface TextMenu {
    void setText(Player player, int field, String value);
}

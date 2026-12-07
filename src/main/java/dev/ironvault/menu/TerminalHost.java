package dev.ironvault.menu;

import dev.ironvault.crafting.PatternEncoder;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.jspecify.annotations.Nullable;

/** A terminal block or cable part: opens its screen, or for a Universal Terminal the tab it last showed. */
public interface TerminalHost extends GridHost {
    TerminalKind kind();

    /** The pattern encoder state (Pattern Encoding and Universal Terminals), or null. */
    @Nullable PatternEncoder encoder();

    /** The Universal Terminal's current tab (ignored by other kinds). */
    TerminalKind tab();

    void setTab(TerminalKind tab);

    Component getDisplayName();

    /** What a screen of this host shows: its own kind, or a Universal Terminal's current tab. */
    default TerminalKind shownKind() {
        return kind() == TerminalKind.UNIVERSAL ? tab() : kind();
    }

    /** The Universal Terminal tab a screen of this host is, or null for other terminals. */
    default @Nullable TerminalKind shownTab() {
        return kind() == TerminalKind.UNIVERSAL ? shownKind() : null;
    }

    /** The menu {@link #openFor} opens; {@code holders} are the pattern holders a Pattern Access screen lists. */
    default AbstractContainerMenu createShownMenu(int id, Inventory inventory, List<PatternHolder> holders) {
        return shownKind().createMenu(id, inventory, this, encoder(), shownTab(), holders);
    }

    /** Opens this terminal's screen for a player. */
    default void openFor(ServerPlayer player) {
        TerminalKind shown = shownKind();
        TerminalKind tab = shownTab();
        List<PatternHolder> holders = shown == TerminalKind.ACCESS ? PatternHolder.collect(getNetwork()) : List.of();
        Component title = tab == null ? getDisplayName() : Component.translatable("gui.ironvault.tab." + shown.getSerializedName());
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> createShownMenu(id, inventory, holders), title),
                buf -> {
                    buf.writeBoolean(false);
                    TerminalKind.writeTab(buf, tab);
                    if (shown == TerminalKind.ACCESS) PatternHolder.write(buf, holders);
                });
    }

    /** The Universal Terminal whose screen a player has open, if it may switch to {@code tab}; else null. */
    static @Nullable TerminalHost tabSwitchTarget(Player player, TerminalKind tab) {
        if (!(player.containerMenu instanceof TerminalMenu menu) || !(menu.host() instanceof TerminalHost host)) return null;
        if (host.kind() != TerminalKind.UNIVERSAL || !TerminalKind.TABS.contains(tab) || !host.isStillValid(player)) return null;
        return host;
    }

    /** Switches a Universal Terminal to another tab and reopens it, without closing the screen in between. */
    static boolean switchTab(ServerPlayer player, TerminalKind tab) {
        TerminalHost host = tabSwitchTarget(player, tab);
        if (host == null) return false;
        host.setTab(tab);
        // Close on the server only: the client swaps screens when the new one opens, so the cursor stays put
        player.doCloseContainer();
        host.openFor(player);
        return true;
    }
}

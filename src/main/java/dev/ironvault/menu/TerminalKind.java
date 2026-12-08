package dev.ironvault.menu;

import com.mojang.serialization.Codec;
import dev.ironvault.crafting.PatternEncoder;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.jspecify.annotations.Nullable;

/** The terminals, as blocks and as cable parts. */
public enum TerminalKind implements StringRepresentable {
    /** Browse and take what the network stores. */
    BASIC(1),
    /** Adds a 3x3 crafting grid that refills from storage. */
    CRAFTING(2),
    /** Adds a ghost grid that encodes crafting and processing patterns. */
    PATTERN(2),
    /** Lists the network's crafting jobs with their progress, and cancels them. */
    STATUS(1),
    /** Reaches the pattern slots of every Autocrafter and Pattern Provider on the network. */
    ACCESS(2),
    /** Crafting, pattern encoding, pattern access and crafting status in one block, as tabs. */
    UNIVERSAL(4);

    public static final Codec<TerminalKind> CODEC = StringRepresentable.fromEnum(TerminalKind::values);

    /** The Universal Terminal's tabs, in order. */
    public static final List<TerminalKind> TABS = List.of(CRAFTING, PATTERN, ACCESS, STATUS);

    private final int upkeep;

    TerminalKind(int upkeep) {
        this.upkeep = upkeep;
    }

    /**
     * Whether players a lock owner trusts only as users may open it: the terminals for putting items in and taking
     * them out. Patterns, jobs and other devices are for admins.
     */
    public boolean forUsers() {
        return this == BASIC || this == CRAFTING;
    }

    /** Energy upkeep in FE/t. */
    public int upkeep() {
        return upkeep;
    }

    /** Whether the host keeps a pattern encoder (grid, blank and encoded pattern slots). */
    public boolean hasEncoder() {
        return this == PATTERN || this == UNIVERSAL;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /**
     * Creates the server-side menu for this kind of screen. {@code encoder} is the host's encoder state (pattern
     * encoding), {@code tab} is set when the screen is a tab of a Universal Terminal, and {@code holders} are the
     * pattern holders a Pattern Access screen shows (the same list written into the opening packet).
     */
    public AbstractContainerMenu createMenu(int id, Inventory inventory, GridHost host, @Nullable PatternEncoder encoder,
                                            @Nullable TerminalKind tab, List<PatternHolder> holders) {
        AbstractContainerMenu menu = switch (this) {
            case BASIC -> new GridMenu(id, inventory, host, null);
            case CRAFTING -> new CraftingTerminalMenu(id, inventory, host, null);
            case PATTERN -> new PatternTerminalMenu(id, inventory, host, encoder == null ? new PatternEncoder(() -> { }) : encoder);
            case STATUS -> new CraftingStatusMenu(id, inventory, host);
            case ACCESS -> new PatternAccessMenu(id, inventory, host, holders);
            case UNIVERSAL -> throw new IllegalStateException("A Universal Terminal opens one of its tabs");
        };
        ((TerminalMenu) menu).setUniversalTab(tab);
        return menu;
    }

    /** Writes the tab a screen shows inside a Universal Terminal, or none. Read with {@link #readTab}. */
    public static void writeTab(FriendlyByteBuf buf, @Nullable TerminalKind tab) {
        buf.writeByte(tab == null ? -1 : tab.ordinal());
    }

    public static @Nullable TerminalKind readTab(FriendlyByteBuf buf) {
        int i = buf.readByte();
        return i < 0 || i >= values().length ? null : values()[i];
    }
}

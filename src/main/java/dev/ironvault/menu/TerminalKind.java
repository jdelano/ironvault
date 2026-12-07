package dev.ironvault.menu;

import com.mojang.serialization.Codec;
import dev.ironvault.crafting.PatternEncoder;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.jspecify.annotations.Nullable;

/** The three terminals, as blocks and as cable parts. */
public enum TerminalKind implements StringRepresentable {
    /** Browse and take what the network stores. */
    BASIC(1),
    /** Adds a 3x3 crafting grid that refills from storage. */
    CRAFTING(2),
    /** Adds a ghost grid that encodes crafting and processing patterns. */
    PATTERN(2);

    public static final Codec<TerminalKind> CODEC = StringRepresentable.fromEnum(TerminalKind::values);

    private final int upkeep;

    TerminalKind(int upkeep) {
        this.upkeep = upkeep;
    }

    /** Energy upkeep in FE/t. */
    public int upkeep() {
        return upkeep;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Creates the server-side menu; {@code encoder} is the host's encoder state (Pattern Encoding Terminal only). */
    public AbstractContainerMenu createMenu(int id, Inventory inventory, GridHost host, @Nullable PatternEncoder encoder) {
        return switch (this) {
            case BASIC -> new GridMenu(id, inventory, host, null);
            case CRAFTING -> new CraftingTerminalMenu(id, inventory, host, null);
            case PATTERN -> new PatternTerminalMenu(id, inventory, host, encoder == null ? new PatternEncoder(() -> { }) : encoder);
        };
    }
}

package dev.ironvault.bus;

import dev.ironvault.crafting.PatternEncoder;
import dev.ironvault.menu.PatternHolder;
import dev.ironvault.menu.TerminalHost;
import dev.ironvault.menu.TerminalKind;
import dev.ironvault.network.StorageNetwork;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** A terminal mounted on a cable: the same screen as the block, in a thin panel. */
public class TerminalPart extends Part implements MenuProvider, TerminalHost {
    /** Collision boxes, facing north: the screen plate and a stem to the cable. */
    static final double[][] BOXES = {{2, 2, 0, 14, 14, 2}, {5, 5, 2, 11, 11, 5}};

    private final TerminalKind kind;
    private final @Nullable PatternEncoder encoder;
    /** The tab a Universal Terminal shows when opened. */
    private TerminalKind tab = TerminalKind.CRAFTING;

    public TerminalPart(CableBusBlockEntity host, Direction side, TerminalKind kind) {
        super(host, side);
        this.kind = kind;
        this.encoder = kind.hasEncoder() ? new PatternEncoder(this::setChanged) : null;
    }

    @Override
    public PartType type() {
        return switch (kind) {
            case BASIC -> PartType.TERMINAL;
            case CRAFTING -> PartType.CRAFTING_TERMINAL;
            case PATTERN -> PartType.PATTERN_TERMINAL;
            case STATUS -> PartType.CRAFTING_STATUS_TERMINAL;
            case ACCESS -> PartType.PATTERN_ACCESS_TERMINAL;
            case UNIVERSAL -> PartType.UNIVERSAL_TERMINAL;
        };
    }

    @Override
    public TerminalKind kind() {
        return kind;
    }

    @Override
    public @Nullable PatternEncoder encoder() {
        return encoder;
    }

    @Override
    public TerminalKind tab() {
        return tab;
    }

    @Override
    public void setTab(TerminalKind tab) {
        this.tab = tab;
        setChanged();
    }

    /** Same upkeep as the block. */
    @Override
    public int energyUpkeep() {
        return kind.upkeep();
    }

    @Override
    public boolean onUse(Player player) {
        if (player instanceof net.minecraft.server.level.ServerPlayer sp) openFor(sp);
        return true;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.ironvault." + type().id());
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return createShownMenu(id, inventory, shownKind() == TerminalKind.ACCESS ? PatternHolder.collect(getNetwork()) : java.util.List.of());
    }

    @Override
    public @Nullable StorageNetwork getNetwork() {
        return network();
    }

    @Override
    public boolean isStillValid(Player player) {
        return stillValid(player);
    }

    @Override
    public List<ItemStack> drops() {
        List<ItemStack> list = super.drops();
        if (encoder != null) list.addAll(encoder.drops());
        return list;
    }

    @Override
    public void save(ValueOutput output) {
        if (encoder != null) encoder.save(output.child("encoder"));
        if (kind == TerminalKind.UNIVERSAL) output.store("tab", TerminalKind.CODEC, tab);
    }

    @Override
    public void load(ValueInput input) {
        if (encoder != null) encoder.load(input.childOrEmpty("encoder"));
        tab = input.read("tab", TerminalKind.CODEC).filter(TerminalKind.TABS::contains).orElse(TerminalKind.CRAFTING);
    }
}

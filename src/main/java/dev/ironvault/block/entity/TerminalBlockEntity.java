package dev.ironvault.block.entity;

import dev.ironvault.block.TerminalBlock;
import dev.ironvault.crafting.PatternEncoder;
import dev.ironvault.menu.PatternHolder;
import dev.ironvault.menu.TerminalHost;
import dev.ironvault.menu.TerminalKind;
import dev.ironvault.network.NetworkManager;
import dev.ironvault.network.PowerConsumer;
import dev.ironvault.network.StorageNetwork;
import dev.ironvault.setup.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

public class TerminalBlockEntity extends BlockEntity implements MenuProvider, TerminalHost, PowerConsumer {
    /** The pattern encoder's grid and patterns (Pattern Encoding and Universal Terminals only). */
    private @Nullable PatternEncoder encoder;
    /** The tab a Universal Terminal shows when opened. */
    private TerminalKind tab = TerminalKind.CRAFTING;

    public TerminalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TERMINAL.get(), pos, state);
        if (kind().hasEncoder()) encoder = new PatternEncoder(this::setChanged);
    }

    @Override
    public TerminalKind kind() {
        return getBlockState().getBlock() instanceof TerminalBlock t ? t.kind() : TerminalKind.BASIC;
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

    @Override
    public int energyUpkeep() {
        return kind().upkeep();
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return createShownMenu(id, inventory, shownKind() == TerminalKind.ACCESS ? PatternHolder.collect(getNetwork()) : java.util.List.of());
    }

    @Override
    public @Nullable StorageNetwork getNetwork() {
        return level == null ? null : NetworkManager.get(level, worldPosition);
    }

    @Override
    public boolean isStillValid(Player player) {
        return !isRemoved() && level != null && level.getBlockEntity(worldPosition) == this
                && player.distanceToSqr(worldPosition.getCenter()) <= 64.0;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (encoder != null) encoder.save(output.child("encoder"));
        if (kind() == TerminalKind.UNIVERSAL) output.store("tab", TerminalKind.CODEC, tab);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        if (encoder != null) encoder.load(input.childOrEmpty("encoder"));
        tab = input.read("tab", TerminalKind.CODEC).filter(TerminalKind.TABS::contains).orElse(TerminalKind.CRAFTING);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level == null || encoder == null) return;
        for (ItemStack s : encoder.drops()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, s);
        encoder.patterns.clearContent();
    }
}

package dev.ironvault.block.entity;

import dev.ironvault.block.TerminalBlock;
import dev.ironvault.crafting.PatternEncoder;
import dev.ironvault.menu.GridHost;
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

public class TerminalBlockEntity extends BlockEntity implements MenuProvider, GridHost, PowerConsumer {
    /** The Pattern Encoding Terminal's grid and patterns (created for that kind only). */
    private @Nullable PatternEncoder encoder;

    public TerminalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TERMINAL.get(), pos, state);
        if (kind() == TerminalKind.PATTERN) encoder = new PatternEncoder(this::setChanged);
    }

    public TerminalKind kind() {
        return getBlockState().getBlock() instanceof TerminalBlock t ? t.kind() : TerminalKind.BASIC;
    }

    public @Nullable PatternEncoder encoder() {
        return encoder;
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
        return kind().createMenu(id, inventory, this, encoder);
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
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        if (encoder != null) encoder.load(input.childOrEmpty("encoder"));
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level == null || encoder == null) return;
        for (ItemStack s : encoder.drops()) Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, s);
        encoder.patterns.clearContent();
    }
}

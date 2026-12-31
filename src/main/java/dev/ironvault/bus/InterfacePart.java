package dev.ironvault.bus;

import dev.ironvault.block.QuickInsertTarget;
import dev.ironvault.iface.InterfaceLogic;
import dev.ironvault.iface.InterfaceMenu;
import dev.ironvault.item.UpgradeItem;
import dev.ironvault.network.StorageNetwork;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * A Slim Interface or Slim Advanced Interface on a cable: the same as the block (see {@link InterfaceLogic}), but pipes
 * reach it only through its face, so a cable and an Interface share one block. Crafted from the block and back.
 */
public class InterfacePart extends Part implements MenuProvider, QuickInsertTarget, dev.ironvault.power.EnergySupplier {
    private final boolean advanced;
    private final InterfaceLogic logic;

    public InterfacePart(CableBusBlockEntity host, Direction side, boolean advanced) {
        super(host, side);
        this.advanced = advanced;
        this.logic = new InterfaceLogic(new InterfaceLogic.Host() {
            @Override
            public @Nullable Level level() {
                return host.getLevel();
            }

            @Override
            public BlockPos pos() {
                return host.getBlockPos();
            }

            @Override
            public boolean advanced() {
                return advanced;
            }

            @Override
            public void markChanged() {
                setChanged();
            }

            @Override
            public Direction[] machineSides() {
                return new Direction[]{side};
            }

            /** Interfaces on different sides of one cable keep their jobs apart. */
            @Override
            public int jobRow() {
                return dev.ironvault.crafting.CardCrafting.INTERFACE_ROW + (side.ordinal() + 1) * 100;
            }
        });
    }

    @Override
    public PartType type() {
        return advanced ? PartType.ADVANCED_INTERFACE : PartType.INTERFACE;
    }

    public InterfaceLogic logic() {
        return logic;
    }

    @Override
    public int energyUpkeep() {
        return (advanced ? 4 : 2) + logic.accelerator().upkeep();
    }

    @Override
    public void serverTick() {
        StorageNetwork network = network();
        if (network != null && network.isPowered()) {
            logic.serverTick(network);
            logic.accelerator().tick();
        }
        if (network != null && logic.energy().active()) network.supplyEnergy();
    }

    @Override
    public dev.ironvault.power.EnergySupply energySupply() {
        return logic.energy();
    }

    @Override
    public boolean onUse(Player player) {
        if (level() != null && !level().isClientSide()) player.openMenu(this, buf -> InterfaceMenu.writeOpenData(buf, logic));
        return true;
    }

    @Override
    public List<ItemStack> drops() {
        List<ItemStack> list = super.drops();
        list.addAll(logic.takeDrops());
        return list;
    }

    @Override
    public void save(ValueOutput output) {
        logic.save(output);
    }

    @Override
    public void load(ValueInput input) {
        logic.load(input);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable(advanced ? "item.ironvault.slim_advanced_interface" : "item.ironvault.slim_interface");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return InterfaceMenu.server(id, inventory, logic, this::stillValid);
    }

    @Override
    public QuickInsertTarget.Result quickInsert(ItemStack stack, Player player) {
        if (UpgradeItem.is(stack, UpgradeItem.Type.ENERGY)) return QuickInsertTarget.insertOne(logic.energy().card(), stack);
        if (UpgradeItem.is(stack, UpgradeItem.Type.ACCELERATOR)) return QuickInsertTarget.insertOne(logic.accelerator().cards(), stack);
        boolean takes = UpgradeItem.is(stack, UpgradeItem.Type.AUTOCRAFTING) || advanced && UpgradeItem.is(stack, UpgradeItem.Type.STACK);
        return takes ? QuickInsertTarget.insertOne(logic.upgrades(), stack) : QuickInsertTarget.Result.REFUSED;
    }

    @Override
    public Component quickInsertName() {
        return getDisplayName();
    }
}

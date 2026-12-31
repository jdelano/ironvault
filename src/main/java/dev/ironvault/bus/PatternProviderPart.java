package dev.ironvault.bus;

import dev.ironvault.crafting.PatternProviderLogic;
import dev.ironvault.crafting.PatternProviderMenu;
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
 * A slim Pattern Provider on a cable: it feeds only the machine it faces, and takes results back from it
 * (or through its face, which machines and hoppers can push into). Crafted from the block and back.
 */
public class PatternProviderPart extends Part implements MenuProvider, dev.ironvault.power.EnergySupplier, dev.ironvault.block.QuickInsertTarget {
    private final PatternProviderLogic logic;
    private final boolean advanced;

    public PatternProviderPart(CableBusBlockEntity host, Direction side) {
        this(host, side, false);
    }

    /** With {@code advanced}, a Slim Advanced Pattern Provider: 36 pattern slots, and it follows each input's face. */
    public PatternProviderPart(CableBusBlockEntity host, Direction side, boolean advanced) {
        super(host, side);
        this.advanced = advanced;
        Direction[] sides = {side};
        this.logic = new PatternProviderLogic(new PatternProviderLogic.Host() {
            @Override
            public @Nullable Level level() {
                return host.getLevel();
            }

            @Override
            public BlockPos pos() {
                return host.getBlockPos();
            }

            @Override
            public Direction[] machineSides() {
                return sides;
            }

            @Override
            public void markChanged() {
                setChanged();
            }

            @Override
            public void signalChanged(Direction towards) {
                host.signalChanged(towards);
            }
        }, advanced);
    }

    @Override
    public PartType type() {
        return advanced ? PartType.ADVANCED_PATTERN_PROVIDER : PartType.PATTERN_PROVIDER;
    }

    public PatternProviderLogic logic() {
        return logic;
    }

    /** The pulse after a delivery, into the machine it faces (weak power, so it doesn't reach through that machine). */
    @Override
    public int signal() {
        return logic.signal(side);
    }

    @Override
    public int directSignal() {
        return 0;
    }

    @Override
    public void serverTick() {
        logic.tickRedstone();
        StorageNetwork network = network();
        if (network != null && network.isPowered()) {
            logic.serverTick(network);
            logic.accelerator().tick();
        }
        if (network != null && logic.energy().active()) network.supplyEnergy();
    }

    @Override
    public int energyUpkeep() {
        return super.energyUpkeep() + logic.accelerator().upkeep();
    }

    @Override
    public dev.ironvault.power.EnergySupply energySupply() {
        return logic.energy();
    }

    /** Sneak-use an FE Card on it to put the card in. */
    @Override
    public dev.ironvault.block.QuickInsertTarget.Result quickInsert(net.minecraft.world.item.ItemStack stack, net.minecraft.world.entity.player.Player player) {
        if (dev.ironvault.item.UpgradeItem.is(stack, dev.ironvault.item.UpgradeItem.Type.STACK) && logic.advanced()) {
            return dev.ironvault.block.QuickInsertTarget.insertOne(logic.upgrades(), stack);
        }
        if (dev.ironvault.item.UpgradeItem.is(stack, dev.ironvault.item.UpgradeItem.Type.ACCELERATOR)) {
            return dev.ironvault.block.QuickInsertTarget.insertOne(logic.accelerator().cards(), stack);
        }
        return dev.ironvault.item.UpgradeItem.is(stack, dev.ironvault.item.UpgradeItem.Type.ENERGY)
                ? dev.ironvault.block.QuickInsertTarget.insertOne(logic.energy().card(), stack) : dev.ironvault.block.QuickInsertTarget.Result.REFUSED;
    }

    @Override
    public Component quickInsertName() {
        return getDisplayName();
    }

    @Override
    public boolean onUse(Player player) {
        if (level() != null && !level().isClientSide()) player.openMenu(this, buf -> buf.writeVarInt(logic.patterns().getContainerSize()));
        return true;
    }

    /** Its item keeps its patterns and cards, as the block's does; what's coming back from a machine drops loose. */
    @Override
    public List<ItemStack> drops() {
        List<ItemStack> list = super.drops();
        if (logic.hasContents()) list.get(0).set(net.minecraft.core.component.DataComponents.CONTAINER, logic.contents());
        if (level() != null) dev.ironvault.block.DeviceSettings.put(list.get(0), level().registryAccess(), logic::saveSettings);
        list.addAll(logic.takeReturns());
        return list;
    }

    @Override
    public void applyItem(ItemStack stack) {
        if (level() == null) return;
        dev.ironvault.block.DeviceSettings.apply(stack.get(dev.ironvault.setup.ModComponents.DEVICE_SETTINGS.get()), level().registryAccess(),
                logic::loadSettings);
        var contents = stack.get(net.minecraft.core.component.DataComponents.CONTAINER);
        if (contents == null) return;
        BlockPos at = host.getBlockPos();
        for (ItemStack s : logic.loadContents(contents)) {
            net.minecraft.world.Containers.dropItemStack(level(), at.getX() + 0.5, at.getY() + 1, at.getZ() + 0.5, s);
        }
    }

    @Override
    public boolean hasContents() {
        return logic.hasContents();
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
        return Component.translatable(advanced ? "item.ironvault.slim_advanced_pattern_provider" : "item.ironvault.slim_pattern_provider");
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new PatternProviderMenu(id, inventory, logic.patterns(), logic.upgrades(), logic.energy().card(), logic.accelerator().cards(), logic, this::stillValid);
    }
}

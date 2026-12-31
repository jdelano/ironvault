package dev.ironvault.compat.jade;

import dev.ironvault.block.entity.DiskDriveBlockEntity;
import dev.ironvault.client.GuiUtil;
import dev.ironvault.crafting.AutocrafterBlockEntity;
import dev.ironvault.crafting.CraftingJob;
import dev.ironvault.crafting.Resources;
import dev.ironvault.item.StorageDiskItem;
import dev.ironvault.network.NetworkBlock;
import dev.ironvault.storage.InventoryStorage;
import dev.ironvault.storage.StorageFilter;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.resource.Resource;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** The Jade lines for a network device; the Disk Drive's disks and settings are already on the client. */
enum DeviceTooltip implements IBlockComponentProvider {
    INSTANCE;

    @Override
    public Identifier getUid() {
        return DeviceData.UID;
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        if (!(accessor.getBlock() instanceof NetworkBlock)) return;
        CompoundTag data = accessor.getServerData();
        if (data.getBooleanOr("unpowered", false)) {
            tooltip.add(Component.translatable("gui.ironvault.status.no_power").withStyle(ChatFormatting.RED));
        }
        if (data.get("locked") instanceof ListTag list && !list.isEmpty()) {
            List<String> names = new ArrayList<>();
            for (Tag t : list) t.asString().ifPresent(names::add);
            tooltip.add(Component.translatable("jade.ironvault.locked", String.join(", ", names)).withStyle(ChatFormatting.GOLD));
        }
        if (accessor.getBlockEntity() instanceof DiskDriveBlockEntity drive) driveLines(tooltip, drive);
        if (accessor.getBlockEntity() instanceof AutocrafterBlockEntity) crafterLines(tooltip, accessor, data);
        data.getString("part").ifPresent(key -> tooltip.add(Component.translatable(key)
                .withStyle(data.getBooleanOr("partAlert", false) ? ChatFormatting.RED : ChatFormatting.GRAY)));
    }

    private static void driveLines(ITooltip tooltip, DiskDriveBlockEntity drive) {
        long used = 0;
        long capacity = 0;
        long fe = 0;
        long feCapacity = 0;
        int disks = 0;
        for (int i = 0; i < drive.slots(); i++) {
            ItemStack stack = drive.getDisks().getItem(i);
            if (stack.getItem() instanceof dev.ironvault.item.EnergyDiskItem energy) {
                fe += dev.ironvault.item.EnergyDiskItem.shownEnergy(stack);
                feCapacity += energy.capacity();
            } else if (stack.getItem() instanceof StorageDiskItem disk) {
                used += disk.usedUnits(stack);
                capacity += disk.tier().capacity();
            } else if (stack.getItem() instanceof dev.ironvault.item.InfiniteDiskItem) {
                // Endless: counts as a disk, towards no total
            } else if (dev.ironvault.compat.ForeignCells.isCell(stack)) {
                var info = dev.ironvault.compat.ForeignCells.info(stack);
                used += info.used();
                capacity += info.capacity();
            } else {
                continue;
            }
            disks++;
        }
        if (disks == 0) {
            tooltip.add(Component.translatable("gui.ironvault.drive.no_disks").withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.translatable("jade.ironvault.disks", disks, drive.slots()));
            if (capacity > 0) {
                tooltip.add(Component.translatable("gui.ironvault.drive.total", GuiUtil.formatCount(used), GuiUtil.formatCount(capacity),
                        (int) Math.floor(100.0 * used / capacity)).withStyle(ChatFormatting.GRAY));
            }
            if (feCapacity > 0) {
                tooltip.add(Component.translatable("gui.ironvault.drive.energy", dev.ironvault.item.EnergyDiskItem.shortFe(fe),
                        dev.ironvault.item.EnergyDiskItem.shortFe(feCapacity)).withStyle(ChatFormatting.GRAY));
            }
        }
        if (!drive.isAdvanced()) return;
        StorageFilter filter = drive.filter();
        if (!filter.isEmpty()) {
            MutableComponent line = Component.translatable(filter.isWhitelist() ? "jade.ironvault.filter.allow" : "jade.ironvault.filter.block");
            if (filter.isExact()) line.append(Component.translatable("jade.ironvault.filter.exact"));
            if (filter.voids()) line.append(Component.translatable("jade.ironvault.filter.voids"));
            tooltip.add(line.withStyle(ChatFormatting.GRAY));
        }
        if (drive.priority() != InventoryStorage.DEFAULT_PRIORITY) {
            tooltip.add(Component.translatable("jade.ironvault.priority", drive.priority()).withStyle(ChatFormatting.GRAY));
        }
    }

    private static void crafterLines(ITooltip tooltip, BlockAccessor accessor, CompoundTag data) {
        Tag jobTag = data.get("job");
        Resource target = jobTag == null ? null : accessor.decodeFromNbt(Resources.STREAM_CODEC, jobTag).orElse(null);
        if (target == null) {
            Tag stepTag = data.get("helpStep");
            Resource step = stepTag == null ? null : accessor.decodeFromNbt(Resources.STREAM_CODEC, stepTag).orElse(null);
            if (step != null) {
                tooltip.add(Component.translatable("jade.ironvault.helping", Resources.name(step)).withStyle(ChatFormatting.GRAY));
                return;
            }
            tooltip.add(Component.translatable(data.getBooleanOr("helping", false) ? "gui.ironvault.autocrafter.helping"
                    : "gui.ironvault.autocrafter.idle").withStyle(ChatFormatting.GRAY));
            return;
        }
        int amount = data.getIntOr("amount", 0);
        tooltip.add(Component.translatable("gui.ironvault.autocrafter.crafting", Resources.amount(target, amount)).append(" ").append(Resources.name(target)));
        int status = data.getIntOr("jobStatus", CraftingJob.STATUS_RUNNING);
        int steps = data.getIntOr("steps", 1);
        Component line = switch (status) {
            case CraftingJob.STATUS_WAITING_INPUT -> Component.translatable("gui.ironvault.autocrafter.waiting");
            case CraftingJob.STATUS_OUTPUT_BLOCKED -> Component.translatable("gui.ironvault.autocrafter.blocked");
            case CraftingJob.STATUS_NO_MACHINE -> Component.translatable("gui.ironvault.autocrafter.no_machine");
            case CraftingJob.STATUS_WAITING_RESULTS -> Component.translatable("gui.ironvault.autocrafter.waiting_results");
            default -> Component.translatable("gui.ironvault.autocrafter.step", Math.min(data.getIntOr("step", 0) + 1, steps), steps);
        };
        boolean fine = status == CraftingJob.STATUS_RUNNING || status == CraftingJob.STATUS_WAITING_RESULTS;
        tooltip.add(line.copy().withStyle(fine ? ChatFormatting.GRAY : ChatFormatting.RED));
        int queue = data.getIntOr("queue", 1);
        if (queue > 1) tooltip.add(Component.translatable("gui.ironvault.autocrafter.queued", queue - 1).withStyle(ChatFormatting.GRAY));
    }
}

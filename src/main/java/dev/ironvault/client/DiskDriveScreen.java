package dev.ironvault.client;

import dev.ironvault.block.entity.DiskDriveBlockEntity;
import dev.ironvault.item.StorageDiskItem;
import dev.ironvault.menu.DiskDriveMenu;
import dev.ironvault.setup.ModComponents;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Disk Drive screen: a status light and fill bar per disk, plus a total for the whole drive. */
public class DiskDriveScreen extends AbstractContainerScreen<DiskDriveMenu> {
    private static final int BAR_OFFSET = 20;   // from slot item x to bar start
    private static final int BAR_W = 48;
    private static final int BAR_H = 6;
    private static final int TOTAL_Y = 104;

    public DiskDriveScreen(DiskDriveMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, DiskDriveMenu.INVENTORY_Y + 82);
        this.inventoryLabelY = DiskDriveMenu.INVENTORY_Y - 11;
    }

    /** Green under 75% full, amber under 95%, red above. */
    static int statusColor(double fraction) {
        if (fraction < 0.75) return 0xFF3FD14A;
        if (fraction < 0.95) return 0xFFF0B030;
        return 0xFFE8402F;
    }

    private static long capacity(ItemStack stack) {
        return stack.getItem() instanceof StorageDiskItem disk ? disk.tier().capacity() : 0;
    }

    private static long used(ItemStack stack) {
        ModComponents.DiskUsage usage = stack.get(ModComponents.DISK_USAGE.get());
        return usage == null ? 0 : usage.used();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        int x = leftPos;
        int y = topPos;
        GuiUtil.panel(g, x, y, imageWidth, imageHeight);
        GuiUtil.slots(g, menu, x, y);

        long totalUsed = 0;
        long totalCapacity = 0;
        for (int i = 0; i < DiskDriveBlockEntity.SLOTS; i++) {
            Slot slot = menu.slots.get(i);
            ItemStack stack = slot.getItem();
            int sx = x + slot.x;
            int sy = y + slot.y;
            boolean hasDisk = stack.getItem() instanceof StorageDiskItem;
            double fraction = StorageDiskItem.fillFraction(stack);

            // Status light to the left of the slot
            int lx = sx - 6;
            int ly = sy + 5;
            g.fill(lx - 1, ly - 1, lx + 4, ly + 6, 0xFF373737);
            g.fill(lx, ly, lx + 3, ly + 5, hasDisk ? statusColor(fraction) : 0xFF4A4A4A);
            if (hasDisk) g.fill(lx, ly, lx + 1, ly + 1, 0x80FFFFFF);

            // Fill bar to the right
            int bx = sx + BAR_OFFSET;
            int by = sy + 5;
            GuiUtil.inset(g, bx - 1, by - 1, BAR_W + 2, BAR_H + 2);
            g.fill(bx, by, bx + BAR_W, by + BAR_H, 0xFF2B2B2B);
            if (hasDisk) {
                int w = (int) Math.round(BAR_W * Math.min(1.0, fraction));
                if (w > 0) g.fill(bx, by, bx + w, by + BAR_H, statusColor(fraction));
                totalUsed += used(stack);
                totalCapacity += capacity(stack);
            }
        }

        // Whole-drive total
        int tx = x + 8;
        int ty = y + TOTAL_Y;
        int tw = imageWidth - 16;
        GuiUtil.inset(g, tx - 1, ty - 1, tw + 2, BAR_H + 2);
        g.fill(tx, ty, tx + tw, ty + BAR_H, 0xFF2B2B2B);
        if (totalCapacity > 0) {
            double fraction = (double) totalUsed / totalCapacity;
            int w = (int) Math.round(tw * Math.min(1.0, fraction));
            if (w > 0) g.fill(tx, ty, tx + w, ty + BAR_H, statusColor(fraction));
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(font, title, titleLabelX, titleLabelY, GuiUtil.LABEL, false);
        long used = 0;
        long capacity = 0;
        for (int i = 0; i < DiskDriveBlockEntity.SLOTS; i++) {
            ItemStack stack = menu.slots.get(i).getItem();
            used += used(stack);
            capacity += capacity(stack);
        }
        Component total = capacity == 0 ? Component.translatable("gui.ironvault.drive.no_disks")
                : Component.translatable("gui.ironvault.drive.total", GuiUtil.formatCount(used), GuiUtil.formatCount(capacity),
                (int) Math.floor(100.0 * used / capacity));
        g.text(font, total, 8, TOTAL_Y - 10, 0xFF606060, false);
        g.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, GuiUtil.LABEL, false);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        for (int i = 0; i < DiskDriveBlockEntity.SLOTS; i++) {
            Slot slot = menu.slots.get(i);
            ItemStack stack = slot.getItem();
            if (!(stack.getItem() instanceof StorageDiskItem disk)) continue;
            if (!isHovering(slot.x + BAR_OFFSET - 1, slot.y + 4, BAR_W + 2, BAR_H + 2, mouseX, mouseY)
                    && !isHovering(slot.x - 7, slot.y + 4, 5, 7, mouseX, mouseY)) continue;
            ModComponents.DiskUsage usage = stack.get(ModComponents.DISK_USAGE.get());
            long used = usage == null ? 0 : usage.used();
            int types = usage == null ? 0 : usage.types();
            g.setComponentTooltipForNextFrame(font, List.of(
                    stack.getHoverName(),
                    Component.translatable("tooltip.ironvault.disk.items", String.format("%,d", used), String.format("%,d", disk.tier().capacity())).withStyle(ChatFormatting.GRAY),
                    Component.translatable("tooltip.ironvault.disk.types", types, disk.tier().maxTypes()).withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        }
    }
}

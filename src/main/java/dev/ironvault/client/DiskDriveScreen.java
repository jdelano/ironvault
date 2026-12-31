package dev.ironvault.client;

import dev.ironvault.block.entity.DiskDriveBlockEntity;
import dev.ironvault.compat.ForeignCells;
import dev.ironvault.item.EnergyDiskItem;
import dev.ironvault.item.StorageDiskItem;
import dev.ironvault.client.widget.ThemedButton;
import dev.ironvault.menu.DiskDriveMenu;
import dev.ironvault.storage.TagFilter;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Disk Drive screen. The disks view shows a status light and fill bar per disk, plus a total for the whole drive;
 * the Advanced Disk Drive's settings view holds the filter, exact matching, void excess and priority.
 */
public class DiskDriveScreen extends IronvaultScreen<DiskDriveMenu> {
    private static final int BAR_OFFSET = 20;   // from slot item x to bar start
    private static final int BAR_W = 48;
    /** The advanced drive's four columns leave room for shorter bars. */
    private static final int ADVANCED_BAR_W = 10;
    private static final int BAR_H = 6;
    private static final int TOTAL_Y = DiskDriveMenu.DISK_Y + DiskDriveMenu.ROWS * 18 + 12;
    private static final int PRIORITY_Y = 36;
    private static final int VOID_Y = 92;

    private final FieldSet fields;
    private final List<AbstractWidget> settingsWidgets = new ArrayList<>();
    private Button viewButton;
    private Button modeButton;
    private Button exactButton;
    private Button voidButton;

    public DiskDriveScreen(DiskDriveMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, menu.inventoryY() + 82);
        this.inventoryLabelY = menu.inventoryY() - 11;
        fields = new FieldSet(menu.containerId);
    }

    private int barWidth() {
        return menu.isAdvanced() ? ADVANCED_BAR_W : BAR_W;
    }

    @Override
    protected void init() {
        super.init();
        settingsWidgets.clear();
        viewButton = null;
        if (!menu.isAdvanced()) return;
        int x = leftPos;
        int y = topPos;
        viewButton = addRenderableWidget(ThemedButton.builder(viewLabel(), b -> press(menu.showsSettings()
                ? DiskDriveMenu.BUTTON_SHOW_DISKS : DiskDriveMenu.BUTTON_SHOW_SETTINGS)).bounds(x + imageWidth - 67, y + TOTAL_Y + 11, 60, 13).build());
        modeButton = setting(ThemedButton.builder(modeLabel(), b -> press(DiskDriveMenu.BUTTON_TOGGLE_MODE))
                .bounds(x + 7, y + 17, 80, 16).tooltip(Tooltip.create(Component.translatable("gui.ironvault.drive.filter_tooltip"))).build());
        exactButton = setting(ThemedButton.builder(exactLabel(), b -> press(DiskDriveMenu.BUTTON_TOGGLE_EXACT))
                .bounds(x + 89, y + 17, 80, 16).tooltip(Tooltip.create(Component.translatable("gui.ironvault.drive.exact_tooltip"))).build());
        int py = y + PRIORITY_Y;
        setting(ThemedButton.builder(Component.literal("-10"), b -> press(DiskDriveMenu.BUTTON_PRIORITY_MINUS_10)).bounds(x + 70, py, 22, 14).build());
        setting(ThemedButton.builder(Component.literal("-1"), b -> press(DiskDriveMenu.BUTTON_PRIORITY_MINUS_1)).bounds(x + 93, py, 16, 14).build());
        setting(ThemedButton.builder(Component.literal("+1"), b -> press(DiskDriveMenu.BUTTON_PRIORITY_PLUS_1)).bounds(x + 131, py, 16, 14).build());
        setting(ThemedButton.builder(Component.literal("+10"), b -> press(DiskDriveMenu.BUTTON_PRIORITY_PLUS_10)).bounds(x + 148, py, 22, 14).build());
        EditBox tags = setting(fields.add(font, x + 7, y + DiskDriveMenu.TAGS_Y, imageWidth - 14, 0,
                menu.tags(), TagFilter.MAX_LENGTH, s -> true, Component.translatable("gui.ironvault.tags")));
        tags.setHint(Component.translatable("gui.ironvault.tags.hint").withStyle(ChatFormatting.GRAY));
        tags.setTooltip(Tooltip.create(Component.translatable("gui.ironvault.tags.tooltip")));
        voidButton = setting(ThemedButton.builder(voidLabel(), b -> press(DiskDriveMenu.BUTTON_TOGGLE_VOID))
                .bounds(x + 7, y + VOID_Y, 100, 14).tooltip(Tooltip.create(Component.translatable("gui.ironvault.drive.void_tooltip"))).build());
        setting(ThemedButton.builder(Component.translatable("gui.ironvault.clear_filter"), b -> press(DiskDriveMenu.BUTTON_CLEAR))
                .bounds(x + 135, y + VOID_Y + 1, 34, 12).build());
        showView();
    }

    private <T extends AbstractWidget> T setting(T widget) {
        settingsWidgets.add(widget);
        return addRenderableWidget(widget);
    }

    private void showView() {
        boolean settings = menu.showsSettings();
        for (AbstractWidget w : settingsWidgets) w.visible = settings;
        if (!settings) {
            fields.flush();
            for (AbstractWidget w : settingsWidgets) w.setFocused(false);
        }
        viewButton.setMessage(viewLabel());
    }

    private Component viewLabel() {
        return Component.translatable(menu.showsSettings() ? "gui.ironvault.drive.show_disks" : "gui.ironvault.drive.show_settings");
    }

    private Component modeLabel() {
        return Component.translatable(menu.isWhitelist() ? "gui.ironvault.storage_bus.allow" : "gui.ironvault.storage_bus.block");
    }

    private Component exactLabel() {
        return Component.translatable(menu.isExact() ? "gui.ironvault.drive.match_exact" : "gui.ironvault.drive.match_any");
    }

    private Component voidLabel() {
        return Component.translatable(menu.voidsExcess() ? "gui.ironvault.drive.void_on" : "gui.ironvault.drive.void_off");
    }

    private void press(int id) {
        if (menu.clickMenuButton(minecraft.player, id)) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        if (id == DiskDriveMenu.BUTTON_SHOW_DISKS || id == DiskDriveMenu.BUTTON_SHOW_SETTINGS) showView();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (viewButton == null) return;
        modeButton.setMessage(modeLabel());
        exactButton.setMessage(exactLabel());
        voidButton.setMessage(voidLabel());
        voidButton.active = menu.isWhitelist();
        fields.tick();
    }

    @Override
    public void removed() {
        fields.flush();
        super.removed();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (fields.keyPressed(event, this)) return true;
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        fields.mouseClicked(event);
        return super.mouseClicked(event, doubleClick);
    }

    /** Green under 75% full, amber under 95%, red above. */
    private static final int ENERGY_BAR = 0xFFE6B32A;

    static int statusColor(double fraction) {
        if (fraction < 0.75) return 0xFF3FD14A;
        if (fraction < 0.95) return 0xFFF0B030;
        return 0xFFE8402F;
    }

    /** An Infinite Disk's bar: the violet of its label. */
    private static final int INFINITE_BAR = 0xFF8C7BD1;

    /** A disk's size in items; for another mod's cell, its size if it has one (an infinite cell counts towards no total). FE disks count apart. */
    private static long capacity(ItemStack stack) {
        if (stack.getItem() instanceof EnergyDiskItem) return 0;
        return stack.getItem() instanceof StorageDiskItem disk ? disk.tier().capacity() : ForeignCells.info(stack).capacity();
    }

    /** Used space in item units: a bucket on a fluid disk counts as one item, matching its capacity. */
    private static long used(ItemStack stack) {
        if (stack.getItem() instanceof EnergyDiskItem) return 0;
        return stack.getItem() instanceof StorageDiskItem disk ? disk.usedUnits(stack) : ForeignCells.info(stack).used();
    }

    /** An FE disk's bar and light: green when well charged, amber when low, red when empty (fuller is better). */
    private static int energyColor(double charge) {
        return switch (DiskDriveBlockEntity.energyLight(charge)) {
            case "green" -> 0xFF3FD14A;
            case "amber" -> 0xFFF0B030;
            default -> 0xFFE8402F;
        };
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        int x = leftPos;
        int y = topPos;
        extractWindow(g);
        GuiUtil.slots(g, menu, x, y);
        if (menu.showsSettings()) {
            GuiUtil.well(g, x + 110, y + PRIORITY_Y, 20, 14);
            fields.drawFrames(g);
            return;
        }

        long totalUsed = 0;
        long totalCapacity = 0;
        int barW = barWidth();
        for (int i = 0; i < menu.diskSlots(); i++) {
            Slot slot = menu.slots.get(i);
            ItemStack stack = slot.getItem();
            int sx = x + slot.x;
            int sy = y + slot.y;
            boolean hasDisk = DiskDriveBlockEntity.isMedia(stack);
            double fraction = DiskDriveBlockEntity.fill(stack);
            boolean energy = stack.getItem() instanceof EnergyDiskItem;

            // Status light to the left of the slot
            int lx = sx - 6;
            int ly = sy + 5;
            g.fill(lx - 1, ly - 1, lx + 4, ly + 6, 0xFF373737);
            g.fill(lx, ly, lx + 3, ly + 5, !hasDisk ? 0xFF4A4A4A : energy ? energyColor(fraction) : statusColor(fraction));
            if (hasDisk) g.fill(lx, ly, lx + 1, ly + 1, 0x80FFFFFF);

            // Fill bar to the right
            int bx = sx + BAR_OFFSET;
            int by = sy + 5;
            GuiUtil.inset(g, bx - 1, by - 1, barW + 2, BAR_H + 2);
            g.fill(bx, by, bx + barW, by + BAR_H, GuiUtil.well());
            if (stack.getItem() instanceof dev.ironvault.item.InfiniteDiskItem) {
                // Endless: a violet bar all the way, its own colour so it doesn't read as full
                g.fill(bx, by, bx + barW, by + BAR_H, INFINITE_BAR);
            } else if (hasDisk) {
                int w = (int) Math.round(barW * Math.min(1.0, fraction));
                if (w > 0) g.fill(bx, by, bx + w, by + BAR_H, energy ? ENERGY_BAR : statusColor(fraction));
                totalUsed += used(stack);
                totalCapacity += capacity(stack);
            }
        }

        // Whole-drive total
        int tx = x + 8;
        int ty = y + TOTAL_Y;
        int tw = imageWidth - 16;
        GuiUtil.inset(g, tx - 1, ty - 1, tw + 2, BAR_H + 2);
        g.fill(tx, ty, tx + tw, ty + BAR_H, GuiUtil.well());
        if (totalCapacity > 0) {
            double fraction = (double) totalUsed / totalCapacity;
            int w = (int) Math.round(tw * Math.min(1.0, fraction));
            if (w > 0) g.fill(tx, ty, tx + w, ty + BAR_H, statusColor(fraction));
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        if (menu.showsSettings()) {
            g.text(font, Component.translatable("gui.ironvault.priority"), 8, PRIORITY_Y + 3, GuiUtil.label(), false);
            GuiUtil.centeredText(g, font, Component.literal(Integer.toString(menu.priority())), 120, PRIORITY_Y + 3, GuiUtil.fieldText());
            return;
        }
        long used = 0;
        long capacity = 0;
        for (int i = 0; i < menu.diskSlots(); i++) {
            ItemStack stack = menu.slots.get(i).getItem();
            used += used(stack);
            capacity += capacity(stack);
        }
        long fe = 0;
        long feCapacity = 0;
        for (int i = 0; i < menu.diskSlots(); i++) {
            ItemStack stack = menu.slots.get(i).getItem();
            if (!(stack.getItem() instanceof EnergyDiskItem disk)) continue;
            fe += EnergyDiskItem.shownEnergy(stack);
            feCapacity += disk.capacity();
        }
        // With FE disks in, the item total drops its "Used:" so the FE total fits beside it
        Component total = capacity == 0 ? Component.translatable(feCapacity > 0 ? "gui.ironvault.drive.no_item_disks" : "gui.ironvault.drive.no_disks")
                : Component.translatable(feCapacity > 0 ? "gui.ironvault.drive.total_short" : "gui.ironvault.drive.total",
                GuiUtil.formatCount(used), GuiUtil.formatCount(capacity), (int) Math.floor(100.0 * used / capacity));
        g.text(font, total, 8, TOTAL_Y - 10, GuiUtil.hint(), false);
        if (feCapacity > 0) {
            Component energy = Component.translatable("gui.ironvault.drive.energy", EnergyDiskItem.shortFe(fe), EnergyDiskItem.shortFe(feCapacity));
            g.text(font, energy, imageWidth - 8 - font.width(energy), TOTAL_Y - 10, GuiUtil.hint(), false);
        }
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (menu.showsSettings()) {
            if (isHovering(8, PRIORITY_Y, 60, 14, mouseX, mouseY) || isHovering(110, PRIORITY_Y, 20, 14, mouseX, mouseY)) {
                g.setTooltipForNextFrame(font, font.split(Component.translatable("gui.ironvault.drive.priority_tooltip"), 200), mouseX, mouseY);
            }
            return;
        }
        for (int i = 0; i < menu.diskSlots(); i++) {
            Slot slot = menu.slots.get(i);
            ItemStack stack = slot.getItem();
            if (!DiskDriveBlockEntity.isMedia(stack)) continue;
            if (!isHovering(slot.x + BAR_OFFSET - 1, slot.y + 4, barWidth() + 2, BAR_H + 2, mouseX, mouseY)
                    && !isHovering(slot.x - 7, slot.y + 4, 5, 7, mouseX, mouseY)) continue;
            List<Component> lines = new java.util.ArrayList<>();
            if (stack.getItem() instanceof StorageDiskItem disk) {
                lines.add(stack.getHoverName());
                disk.usageLines(stack, lines::add);
                StorageDiskItem.filterLine(stack, lines::add);
            } else if (stack.getItem() instanceof dev.ironvault.item.InfiniteDiskItem infinite) {
                lines.add(stack.getHoverName());
                infinite.infoLines(lines::add);
            } else if (stack.getItem() instanceof EnergyDiskItem disk) {
                lines.add(stack.getHoverName());
                lines.add(Component.translatable("tooltip.ironvault.disk.energy", String.format("%,d", EnergyDiskItem.shownEnergy(stack)),
                        String.format("%,d", disk.capacity())).withStyle(net.minecraft.ChatFormatting.GRAY));
            } else {
                lines.addAll(ForeignCells.info(stack).lines());
            }
            g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
        }
    }
}

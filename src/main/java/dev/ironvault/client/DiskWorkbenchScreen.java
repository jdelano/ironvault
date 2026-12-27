package dev.ironvault.client;

import dev.ironvault.client.widget.ThemedButton;
import dev.ironvault.compat.ForeignCells;
import dev.ironvault.item.StorageDiskItem;
import dev.ironvault.setup.ModItems;
import dev.ironvault.storage.DiskFilter;
import dev.ironvault.storage.TagFilter;
import dev.ironvault.workbench.DiskWorkbenchBlockEntity;
import dev.ironvault.workbench.DiskWorkbenchMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * The Disk Workbench: the disk being set up at top left with its name and fill, the disk to move its contents into at
 * top right, and the disk's filter below (an AE2 cell's partition list).
 */
public class DiskWorkbenchScreen extends IronvaultScreen<DiskWorkbenchMenu> {
    private static final int TEXT_X = 28;
    private static final int MOVE_X = 132;

    private final FieldSet fields;
    private Button moveButton;
    private Button modeButton;
    private Button exactButton;
    private Button fromContentsButton;
    private Button clearButton;
    private EditBox tags;
    /** At the right end of the title bar: move disk to disk, or work as an IO Port (empty into the network, fill from it). */
    private dev.ironvault.client.widget.IconButton ioButton;
    /** The disks last seen in the two slots: a move's message goes once either changes. */
    private ItemStack seenDisk = ItemStack.EMPTY;
    private ItemStack seenTarget = ItemStack.EMPTY;

    public DiskWorkbenchScreen(DiskWorkbenchMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, DiskWorkbenchMenu.INVENTORY_Y + 82);
        this.inventoryLabelY = DiskWorkbenchMenu.INVENTORY_Y - 11;
        fields = new FieldSet(menu.containerId);
    }

    @Override
    protected void init() {
        super.init();
        int x = leftPos;
        int y = topPos;
        moveButton = addRenderableWidget(ThemedButton.builder(Component.literal("→"), b -> press(DiskWorkbenchMenu.BUTTON_MOVE))
                .bounds(x + MOVE_X, y + DiskWorkbenchMenu.TOP_Y, 16, 16)
                .tooltip(Tooltip.create(Component.translatable("gui.ironvault.workbench.move.tooltip"))).build());
        modeButton = addRenderableWidget(ThemedButton.builder(Component.empty(), b -> press(DiskWorkbenchMenu.BUTTON_MODE))
                .bounds(x + 7, y + DiskWorkbenchMenu.MODE_Y, 80, 16).build());
        exactButton = addRenderableWidget(ThemedButton.builder(Component.empty(), b -> press(DiskWorkbenchMenu.BUTTON_EXACT))
                .bounds(x + 89, y + DiskWorkbenchMenu.MODE_Y, 80, 16).build());
        tags = addRenderableWidget(fields.add(font, x + 7, y + DiskWorkbenchMenu.TAGS_Y, imageWidth - 14, 0, currentTags(),
                TagFilter.MAX_LENGTH, s -> true, Component.translatable("gui.ironvault.tags")));
        tags.setHint(Component.translatable("gui.ironvault.tags.hint").withStyle(ChatFormatting.GRAY));
        tags.setTooltip(Tooltip.create(Component.translatable("gui.ironvault.tags.tooltip")));
        fromContentsButton = addRenderableWidget(ThemedButton.builder(Component.translatable("gui.ironvault.workbench.from_contents"),
                        b -> press(DiskWorkbenchMenu.BUTTON_FROM_CONTENTS)).bounds(x + 7, y + DiskWorkbenchMenu.BUTTONS_Y, 90, 14)
                .tooltip(Tooltip.create(Component.translatable("gui.ironvault.workbench.from_contents.tooltip"))).build());
        clearButton = addRenderableWidget(ThemedButton.builder(Component.translatable("gui.ironvault.clear_filter"),
                b -> press(DiskWorkbenchMenu.BUTTON_CLEAR)).bounds(x + 135, y + DiskWorkbenchMenu.BUTTONS_Y, 34, 14).build());
        ioButton = addRenderableWidget(new dev.ironvault.client.widget.IconButton(x + imageWidth - GuiUtil.CLOSE_X - 12, y + 2, 12, 12,
                () -> switch (menu.ioMode()) {
                    case MOVE -> dev.ironvault.client.widget.Icons.IO_MOVE;
                    case EMPTY -> dev.ironvault.client.widget.Icons.IO_EMPTY;
                    case FILL -> dev.ironvault.client.widget.Icons.IO_FILL;
                }, null, () -> false, () -> {
                    String key = switch (menu.ioMode()) {
                        case MOVE -> "move";
                        case EMPTY -> "empty";
                        case FILL -> "fill";
                    };
                    return Component.translatable("gui.ironvault.workbench.io." + key).append("\n")
                            .append(Component.translatable("gui.ironvault.workbench.io." + key + ".tooltip").withStyle(ChatFormatting.GRAY)).append("\n")
                            .append(Component.translatable("gui.ironvault.workbench.io.next").withStyle(ChatFormatting.DARK_GRAY));
                }, b -> press(DiskWorkbenchMenu.BUTTON_IO)));
        updateWidgets();
    }

    private String currentTags() {
        return menu.ironvaultDisk() ? DiskFilter.of(menu.disk()).tagText() : "";
    }

    private void press(int id) {
        fields.flush();
        if (menu.clickMenuButton(minecraft.player, id)) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    /** Buttons follow the disk in the top slot: an Iron Vault disk has every setting, an AE2 cell only its list. */
    private void updateWidgets() {
        boolean editable = menu.editable();
        boolean ironvault = menu.ironvaultDisk();
        DiskFilter filter = DiskFilter.of(menu.disk());
        modeButton.setMessage(Component.translatable(!ironvault || filter.whitelist() ? "gui.ironvault.storage_bus.allow" : "gui.ironvault.storage_bus.block"));
        exactButton.setMessage(Component.translatable(ironvault && filter.exact() ? "gui.ironvault.drive.match_exact" : "gui.ironvault.drive.match_any"));
        modeButton.active = ironvault;
        exactButton.active = ironvault;
        Component cellNote = Component.translatable("gui.ironvault.workbench.ae2_modes");
        modeButton.setTooltip(Tooltip.create(ironvault ? Component.translatable("gui.ironvault.workbench.mode_tooltip") : cellNote));
        exactButton.setTooltip(Tooltip.create(ironvault ? Component.translatable("gui.ironvault.drive.exact_tooltip") : cellNote));
        modeButton.visible = editable;
        exactButton.visible = editable;
        tags.visible = ironvault;
        fromContentsButton.visible = editable;
        clearButton.visible = editable;
        moveButton.active = !menu.disk().isEmpty() && !menu.target().isEmpty();
        // As an IO Port the second slot is where finished disks go, so there's nothing to move by hand
        moveButton.visible = menu.ioMode() == dev.ironvault.workbench.DiskWorkbenchBlockEntity.IoMode.MOVE;
        fields.show(0, currentTags());
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        fields.tick();
        updateWidgets();
        if (!sameDisk(seenDisk, menu.disk()) || !sameDisk(seenTarget, menu.target())) {
            menu.setMessage(Component.empty());
        }
        seenDisk = menu.disk().copy();
        seenTarget = menu.target().copy();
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

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        extractWindow(g);
        GuiUtil.slots(g, menu, leftPos, topPos);
        if (tags.visible) fields.drawFrames(g);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        ItemStack disk = menu.disk();
        int textW = MOVE_X - 4 - TEXT_X;
        if (disk.isEmpty()) {
            int y = DiskWorkbenchMenu.TOP_Y;
            for (var line : font.split(Component.translatable("gui.ironvault.workbench.insert"), textW)) {
                g.text(font, line, TEXT_X, y, GuiUtil.hint(), false);
                y += 9;
            }
        } else {
            GuiUtil.fittedText(g, font, disk.getHoverName(), TEXT_X, DiskWorkbenchMenu.TOP_Y, textW, GuiUtil.label());
            Component usage = usage(disk);
            if (usage != null) GuiUtil.fittedText(g, font, usage, TEXT_X, DiskWorkbenchMenu.TOP_Y + 10, textW, GuiUtil.hint());
        }
        int areaY = DiskWorkbenchMenu.MODE_Y;
        int areaH = DiskWorkbenchMenu.MESSAGE_Y - areaY;
        if (!menu.editable()) {
            String empty = switch (menu.ioMode()) {
                case MOVE -> "gui.ironvault.workbench.hint";
                case EMPTY -> "gui.ironvault.workbench.hint.empty";
                case FILL -> "gui.ironvault.workbench.hint.fill";
            };
            Component hint = Component.translatable(disk.isEmpty() ? empty : "gui.ironvault.workbench.no_filter");
            GuiUtil.centeredWrapped(g, font, hint, imageWidth / 2, areaY + areaH / 2, imageWidth - 24, GuiUtil.hint());
        } else if (!menu.ironvaultDisk()) {
            GuiUtil.fittedText(g, font, Component.translatable("gui.ironvault.workbench.ae2_note"), 8, DiskWorkbenchMenu.TAGS_Y + 3,
                    imageWidth - 16, GuiUtil.hint());
        }
        Component message = menu.message();
        if (menu.ioMode() != dev.ironvault.workbench.DiskWorkbenchBlockEntity.IoMode.MOVE) message = ioStatus();
        if (message.getString().isEmpty() && menu.hiddenEntries() > 0) {
            message = Component.translatable("gui.ironvault.workbench.hidden", menu.hiddenEntries());
        }
        GuiUtil.fittedText(g, font, message, 8, DiskWorkbenchMenu.MESSAGE_Y, imageWidth - 16, GuiUtil.hint());
    }

    /** What the IO Port is doing, for the message line. */
    private Component ioStatus() {
        boolean empty = menu.ioMode() == dev.ironvault.workbench.DiskWorkbenchBlockEntity.IoMode.EMPTY;
        String key = switch (menu.ioStatus()) {
            case dev.ironvault.workbench.DiskWorkbenchBlockEntity.STATUS_WORKING -> empty ? "emptying" : "filling";
            case dev.ironvault.workbench.DiskWorkbenchBlockEntity.STATUS_NO_NETWORK -> "no_network";
            case dev.ironvault.workbench.DiskWorkbenchBlockEntity.STATUS_NO_ROOM -> "no_room";
            case dev.ironvault.workbench.DiskWorkbenchBlockEntity.STATUS_DONE_WAITING -> "done_waiting";
            default -> menu.disk().isEmpty() ? "waiting" : (empty ? "emptying" : "filling");
        };
        return Component.translatable("gui.ironvault.workbench.io.status." + key);
    }

    /** The same disk still in a slot (its contents may have changed). */
    private static boolean sameDisk(ItemStack a, ItemStack b) {
        var id = dev.ironvault.setup.ModComponents.DISK_ID.get();
        return ItemStack.isSameItem(a, b) && java.util.Objects.equals(a.get(id), b.get(id));
    }

    /** The disk's fill: "Items: 640 / 1,024", or an AE2 cell's bytes. */
    private static @Nullable Component usage(ItemStack stack) {
        List<Component> lines = new ArrayList<>();
        if (stack.getItem() instanceof StorageDiskItem disk) {
            disk.usageLines(stack, lines::add);
            return lines.isEmpty() ? null : lines.getFirst();
        }
        lines.addAll(ForeignCells.info(stack).lines());
        return lines.size() > 1 ? lines.get(1) : null;
    }

    /** Empty disk slots show a faded disk, so it's clear what goes in them. */
    @Override
    protected ItemStack slotGhost(Slot slot) {
        if (slot.index == DiskWorkbenchBlockEntity.DISK || slot.index == DiskWorkbenchBlockEntity.TARGET) {
            return new ItemStack(ModItems.COPPER_DISK.get());
        }
        return super.slotGhost(slot);
    }

    @Override
    protected @Nullable Component slotGhostTooltip(Slot slot) {
        if (slot.index == DiskWorkbenchBlockEntity.DISK) return Component.translatable("gui.ironvault.workbench.disk_slot");
        if (slot.index == DiskWorkbenchBlockEntity.TARGET) return Component.translatable("gui.ironvault.workbench.target_slot");
        return super.slotGhostTooltip(slot);
    }
}

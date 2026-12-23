package dev.ironvault.client;

import dev.ironvault.client.widget.IconButton;
import dev.ironvault.client.widget.Icons;
import dev.ironvault.crafting.GhostFluid;
import dev.ironvault.crafting.PatternEncoder;
import dev.ironvault.menu.PatternTerminalMenu;
import dev.ironvault.packet.SetPatternSlotPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import org.jspecify.annotations.Nullable;

/** Pattern Encoding Terminal: a terminal with a ghost grid for writing crafting and processing patterns. */
public class PatternTerminalScreen extends GridScreen<PatternTerminalMenu> {
    private @Nullable IconButton encodeButton;
    private @Nullable IconButton substitutesButton;
    private boolean laidOutProcessing;

    public PatternTerminalScreen(PatternTerminalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected @Nullable Component sectionLabel() {
        return Component.translatable(menu.isProcessing() ? "gui.ironvault.section.processing" : "gui.ironvault.section.crafting_pattern");
    }

    private void button(int id) {
        if (menu.clickMenuButton(minecraft.player, id)) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    protected void initSection() {
        int x = leftPos + layout.sectionX();
        int y = topPos + layout.sectionY();
        laidOutProcessing = menu.isProcessing();
        int mx = x + PatternTerminalMenu.MODE_X;
        addRenderableWidget(new IconButton(mx, y - 1, 14, 14, () -> Icons.MODE_CRAFTING, null, () -> !menu.isProcessing(),
                () -> Component.translatable("gui.ironvault.pattern.mode.crafting").append("\n")
                        .append(Component.translatable("gui.ironvault.pattern.mode.crafting.tooltip").withStyle(ChatFormatting.GRAY)),
                b -> button(PatternTerminalMenu.BUTTON_CRAFTING)));
        addRenderableWidget(new IconButton(mx, y + 17, 14, 14, () -> Icons.MODE_PROCESSING, null, menu::isProcessing,
                () -> Component.translatable("gui.ironvault.pattern.mode.processing").append("\n")
                        .append(Component.translatable("gui.ironvault.pattern.mode.processing.tooltip").withStyle(ChatFormatting.GRAY)),
                b -> button(PatternTerminalMenu.BUTTON_PROCESSING)));
        addRenderableWidget(IconButton.of(mx + 1, y + 37, Icons.CLEAR, () -> Component.translatable("gui.ironvault.clear_grid"),
                b -> button(PatternTerminalMenu.BUTTON_CLEAR)));
        substitutesButton = addRenderableWidget(new IconButton(x + PatternTerminalMenu.OUT_X + 1, y + 40, 14, 14, () -> Icons.SUBSTITUTES, null,
                menu::substitutes, () -> Component.translatable(menu.substitutes() ? "gui.ironvault.pattern.substitutes.on" : "gui.ironvault.pattern.substitutes.off")
                        .append("\n").append(Component.translatable("gui.ironvault.pattern.substitutes.tooltip").withStyle(ChatFormatting.GRAY)),
                b -> button(PatternTerminalMenu.BUTTON_SUBSTITUTES)));
        // On: green arrows. Off: the arrows struck through
        substitutesButton.tint(c -> menu.substitutes() ? (GuiUtil.system7() ? 0xFF1E8C2E : 0xFF55E05A) : c)
                .overlay(() -> menu.substitutes() ? null : Icons.STRIKE, c -> GuiUtil.system7() ? 0xFFC0392B : 0xFFFF5555);
        substitutesButton.visible = !menu.isProcessing();
        // Centred in the gap between the blank and the encoded pattern slots
        int gapTop = PatternTerminalMenu.BLANK_Y + 17;
        int gapBottom = PatternTerminalMenu.ENCODED_Y - 1;
        encodeButton = addRenderableWidget(new IconButton(x + PatternTerminalMenu.PATTERN_X + 1, y + (gapTop + gapBottom - 14) / 2, 14, 14, () -> Icons.CHECK, null,
                () -> false, () -> Component.translatable("gui.ironvault.pattern.encode").append("\n")
                .append(Component.translatable("gui.ironvault.pattern.encode.tooltip").withStyle(ChatFormatting.GRAY)),
                b -> button(PatternTerminalMenu.BUTTON_ENCODE)));
        updateEncodeButton();
    }

    private void updateEncodeButton() {
        if (encodeButton == null) return;
        PatternEncoder encoder = menu.encoder();
        encodeButton.active = encoder.pattern() != null
                && !(encoder.patterns.getItem(PatternEncoder.BLANK).isEmpty() && encoder.patterns.getItem(PatternEncoder.ENCODED).isEmpty());
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (laidOutProcessing != menu.isProcessing()) {
            laidOutProcessing = menu.isProcessing();
            menu.applyLayout(layout);
        }
        if (substitutesButton != null) substitutesButton.visible = !menu.isProcessing();
        updateEncodeButton();
    }

    @Override
    protected void extractSection(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int x = leftPos + layout.sectionX();
        int y = topPos + layout.sectionY();
        GuiUtil.bigArrow(g, x + PatternTerminalMenu.ARROW_X, y + 20, GuiUtil.label());
        if (!menu.isProcessing()) GuiUtil.bigCell(g, x + PatternTerminalMenu.OUT_X, y + 18);
    }

    /** Ghost slots under the mouse that can be edited, or null. */
    private @Nullable Slot editableGhost() {
        Slot slot = hoveredSlot;
        return slot != null && menu.isEditableGhost(slot.index) ? slot : null;
    }

    /** The storage grid's mark for an item the network can craft. */
    private static final int CRAFTABLE_MARK = 0xFF3FD14A;

    /** Whether the network has a pattern for this item already. */
    private boolean craftable(ItemStack stack) {
        return !stack.isEmpty() && !GhostFluid.isFluid(stack)
                && menu.getClientCraftables().contains(net.neoforged.neoforge.transfer.item.ItemResource.of(stack));
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = new ArrayList<>(super.getTooltipFromContainerItem(stack));
        Slot slot = hoveredSlot;
        if (slot != null && PatternTerminalMenu.isGhost(slot.index) && craftable(stack)) {
            lines.add(Component.translatable("gui.ironvault.pattern.craftable").withStyle(ChatFormatting.DARK_GREEN));
        }
        if (slot != null && PatternTerminalMenu.isGhost(slot.index)) {
            if (menu.isEditableGhost(slot.index)) {
                if (menu.isProcessing()) {
                    lines.add(Component.translatable(GhostFluid.isFluid(stack) ? "gui.ironvault.pattern.fluid_amount_hint"
                            : "gui.ironvault.pattern.amount_hint").withStyle(ChatFormatting.GRAY));
                }
                lines.add(Component.translatable("gui.ironvault.pattern.clear_hint").withStyle(ChatFormatting.GRAY));
            } else {
                lines.add(Component.translatable("gui.ironvault.pattern.result_hint").withStyle(ChatFormatting.GRAY));
            }
        }
        return lines;
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        Slot slot = hoveredSlot;
        if (slot == null || slot.hasItem() || !menu.getCarried().isEmpty()) return;
        String key = slot.index == PatternTerminalMenu.BLANK_SLOT ? "gui.ironvault.pattern.blank_slot"
                : slot.index == PatternTerminalMenu.ENCODED_SLOT ? "gui.ironvault.pattern.encoded_slot"
                : menu.isEditableGhost(slot.index) ? menu.isProcessing() ? "gui.ironvault.pattern.ghost_slot_processing" : "gui.ironvault.pattern.ghost_slot"
                : null;
        if (key == null) return;
        g.setTooltipForNextFrame(font, List.of(Component.translatable(key), Component.translatable(key + ".tooltip").withStyle(ChatFormatting.GRAY)),
                Optional.empty(), mouseX, mouseY);
    }

    /**
     * Fluids in ghost slots draw as the fluid with its amount, not as the marker item. An item the network can already
     * craft (a pattern for it is in an Autocrafter or Pattern Provider) gets the same small green corner as in the
     * storage grid, whether it's an ingredient or the result.
     */
    @Override
    protected void renderSlotContents(GuiGraphicsExtractor g, ItemStack stack, Slot slot, @Nullable String itemCount) {
        FluidStack fluid = GhostFluid.fluid(stack);
        if (fluid.isEmpty()) {
            super.renderSlotContents(g, stack, slot, itemCount);
            if (PatternTerminalMenu.isGhost(slot.index) && craftable(stack)) g.fill(slot.x, slot.y, slot.x + 2, slot.y + 2, CRAFTABLE_MARK);
            return;
        }
        FluidRender.icon(g, FluidResource.of(fluid), slot.x, slot.y);
        GuiUtil.smallCount(g, font, FluidRender.shortAmount(fluid.getAmount()), slot.x, slot.y);
    }

    /**
     * Scrolling over a processing slot changes its amount: items by 1 (8 with shift), fluids by a bucket
     * (100 mB with shift).
     */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        Slot slot = editableGhost();
        if (slot != null && slot.hasItem() && menu.isProcessing() && scrollY != 0) {
            int sign = (int) Math.signum(scrollY);
            ItemStack stack = slot.getItem();
            FluidStack fluid = GhostFluid.fluid(stack);
            if (!fluid.isEmpty()) {
                int step = minecraft.hasShiftDown() ? 100 : FluidType.BUCKET_VOLUME;
                // Snap to whole steps first, so 250 mB scrolls to 1,000 rather than 1,250
                int amount = fluid.getAmount();
                int next = sign > 0 ? (amount / step + 1) * step : ((amount + step - 1) / step - 1) * step;
                next = Math.clamp(next, step, GhostFluid.MAX_AMOUNT);
                if (next != amount) setGhost(slot.index, GhostFluid.stack(FluidResource.of(fluid), next));
                return true;
            }
            int step = (minecraft.hasShiftDown() ? 8 : 1) * sign;
            int count = Math.clamp(stack.getCount() + step, 1, PatternEncoder.MAX_AMOUNT);
            if (count != stack.getCount()) setGhost(slot.index, stack.copyWithCount(count));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /** Sets a ghost slot here and on the server (JEI drags, scrolling). */
    public void setGhost(int slot, ItemStack stack) {
        if (!menu.isEditableGhost(slot)) return;
        menu.setGhost(slot, stack);
        ClientPacketDistributor.sendToServer(new SetPatternSlotPayload(menu.containerId, slot, stack));
    }
}

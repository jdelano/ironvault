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

/**
 * Pattern Encoding Terminal: a terminal with a ghost grid for writing crafting, processing, stonecutting and smithing
 * patterns. Four mode buttons sit 2x2 left of the grid, the current one pressed in; under them, the Faces button
 * (processing: inputs pick the face they go into) or the tree button, and Clear.
 */
public class PatternTerminalScreen extends GridScreen<PatternTerminalMenu> {
    private @Nullable IconButton encodeButton;
    private @Nullable IconButton substitutesButton;
    private @Nullable IconButton facesButton;
    private @Nullable IconButton treeButton;
    /** Processing mode: amounts times 2 (or 3 with Shift) above the arrow, divided below it. */
    private @Nullable IconButton timesButton;
    private @Nullable IconButton divideButton;
    private PatternEncoder.@Nullable Mode laidOutMode;
    /** Letters for the faces an input can go into, by {@link net.minecraft.core.Direction} ordinal. */
    private static final String[] FACE_KEYS = {"down", "up", "north", "south", "west", "east"};

    public PatternTerminalScreen(PatternTerminalMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected @Nullable Component sectionLabel() {
        return Component.translatable(switch (menu.mode()) {
            case PROCESSING -> "gui.ironvault.section.processing";
            case STONECUTTING -> "gui.ironvault.section.stonecutting_pattern";
            case SMITHING -> "gui.ironvault.section.smithing_pattern";
            default -> "gui.ironvault.section.crafting_pattern";
        });
    }

    private void button(int id) {
        if (menu.clickMenuButton(minecraft.player, id)) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    protected void initSection() {
        int x = leftPos + layout.sectionX();
        int y = topPos + layout.sectionY();
        laidOutMode = menu.mode();
        int mx = x + PatternTerminalMenu.MODE_X;
        // The four modes, 2x2, the current one pressed in
        PatternEncoder.Mode[] modes = PatternEncoder.Mode.values();
        for (int i = 0; i < modes.length; i++) {
            PatternEncoder.Mode mode = modes[i];
            String key = "gui.ironvault.pattern.mode." + mode.name().toLowerCase(java.util.Locale.ROOT);
            addRenderableWidget(new IconButton(mx + (i % 2) * MODE_STEP, y - 1 + (i / 2) * MODE_STEP, MODE_SIZE, MODE_SIZE, () -> modeIcon(mode), null,
                    () -> menu.mode() == mode, () -> Component.translatable(key).append("\n")
                    .append(Component.translatable(key + ".tooltip").withStyle(ChatFormatting.GRAY)),
                    b -> button(modeButton(mode))));
        }
        // Under them: encode and upload, on or off
        addRenderableWidget(new IconButton(mx, y + 25, MODE_SIZE, MODE_SIZE, () -> Icons.UPLOAD, null, menu::upload,
                () -> Component.translatable(menu.upload() ? "gui.ironvault.pattern.upload.on" : "gui.ironvault.pattern.upload.off").append("\n")
                        .append(Component.translatable("gui.ironvault.pattern.upload.tooltip").withStyle(ChatFormatting.GRAY)),
                b -> button(PatternTerminalMenu.BUTTON_UPLOAD)));
        // Under that: Faces (processing) or the pattern tree, and Clear
        int toolsY = y + 38;
        facesButton = addRenderableWidget(new IconButton(mx, toolsY, MODE_SIZE, MODE_SIZE, () -> Icons.FACES, null, menu::editingFaces,
                () -> Component.translatable(menu.editingFaces() ? "gui.ironvault.pattern.faces.on" : "gui.ironvault.pattern.faces.off").append("\n")
                        .append(Component.translatable("gui.ironvault.pattern.faces.tooltip").withStyle(ChatFormatting.GRAY)),
                b -> button(PatternTerminalMenu.BUTTON_FACES)));
        facesButton.visible = menu.isProcessing();
        // In the same place outside processing mode: encode this pattern and the patterns for its parts
        treeButton = addRenderableWidget(new IconButton(mx, toolsY, MODE_SIZE, MODE_SIZE, () -> Icons.TREE, null, () -> false,
                () -> Component.translatable("gui.ironvault.tree.button").append("\n")
                        .append(Component.translatable("gui.ironvault.tree.button.tooltip").withStyle(ChatFormatting.GRAY)),
                b -> minecraft.setScreen(new PatternTreeScreen(this, menu))));
        treeButton.visible = !menu.isProcessing();
        addRenderableWidget(IconButton.of(mx + MODE_STEP, toolsY, Icons.CLEAR, () -> Component.translatable("gui.ironvault.clear_grid"),
                b -> button(PatternTerminalMenu.BUTTON_CLEAR)));
        substitutesButton = addRenderableWidget(new IconButton(x + PatternTerminalMenu.OUT_X + 1, y + 40, 14, 14, () -> Icons.SUBSTITUTES, null,
                menu::substitutes, () -> Component.translatable(menu.substitutes() ? "gui.ironvault.pattern.substitutes.on" : "gui.ironvault.pattern.substitutes.off")
                        .append("\n").append(Component.translatable("gui.ironvault.pattern.substitutes.tooltip").withStyle(ChatFormatting.GRAY)),
                b -> button(PatternTerminalMenu.BUTTON_SUBSTITUTES)));
        // On: green arrows. Off: the arrows struck through
        substitutesButton.tint(c -> menu.substitutes() ? (GuiUtil.system7() ? 0xFF1E8C2E : 0xFF55E05A) : c)
                .overlay(() -> menu.substitutes() ? null : Icons.STRIKE, c -> GuiUtil.system7() ? 0xFFC0392B : 0xFFFF5555);
        substitutesButton.visible = menu.mode() == PatternEncoder.Mode.CRAFTING;
        // Processing: above the arrow, every amount times 2 (Shift: 3); below it, divided
        int scaleX = x + PatternTerminalMenu.ARROW_X + 6;
        timesButton = addRenderableWidget(new IconButton(scaleX, y + 4, 13, 11, () -> minecraft.hasShiftDown() ? Icons.TIMES_3 : Icons.TIMES_2, null,
                () -> false, () -> Component.translatable("gui.ironvault.pattern.times").append("\n")
                .append(Component.translatable("gui.ironvault.pattern.times.tooltip").withStyle(ChatFormatting.GRAY)),
                b -> button(minecraft.hasShiftDown() ? PatternTerminalMenu.BUTTON_TIMES_3 : PatternTerminalMenu.BUTTON_TIMES_2)));
        divideButton = addRenderableWidget(new IconButton(scaleX, y + 39, 13, 11, () -> minecraft.hasShiftDown() ? Icons.DIVIDE_3 : Icons.DIVIDE_2, null,
                () -> false, () -> Component.translatable("gui.ironvault.pattern.divide").append("\n")
                .append(Component.translatable("gui.ironvault.pattern.divide.tooltip").withStyle(ChatFormatting.GRAY)),
                b -> button(minecraft.hasShiftDown() ? PatternTerminalMenu.BUTTON_DIVIDE_3 : PatternTerminalMenu.BUTTON_DIVIDE_2)));
        timesButton.visible = divideButton.visible = menu.isProcessing();
        // Centred in the gap between the blank and the encoded pattern slots
        int gapTop = PatternTerminalMenu.BLANK_Y + 17;
        int gapBottom = PatternTerminalMenu.ENCODED_Y - 1;
        encodeButton = addRenderableWidget(new IconButton(x + PatternTerminalMenu.PATTERN_X + 1, y + (gapTop + gapBottom - 14) / 2, 14, 14, () -> Icons.CHECK, null,
                () -> false, () -> Component.translatable("gui.ironvault.pattern.encode").append("\n")
                .append(Component.translatable("gui.ironvault.pattern.encode.tooltip").withStyle(ChatFormatting.GRAY)),
                b -> button(PatternTerminalMenu.BUTTON_ENCODE)));
        updateEncodeButton();
    }

    /** The mode buttons: 12 pixels square, a pixel apart. */
    private static final int MODE_SIZE = 12;
    private static final int MODE_STEP = MODE_SIZE + 1;

    private static String[] modeIcon(PatternEncoder.Mode mode) {
        return switch (mode) {
            case PROCESSING -> Icons.MODE_PROCESSING;
            case STONECUTTING -> Icons.MODE_STONECUTTING;
            case SMITHING -> Icons.MODE_SMITHING;
            default -> Icons.MODE_CRAFTING;
        };
    }

    private static int modeButton(PatternEncoder.Mode mode) {
        return switch (mode) {
            case PROCESSING -> PatternTerminalMenu.BUTTON_PROCESSING;
            case STONECUTTING -> PatternTerminalMenu.BUTTON_STONECUTTING;
            case SMITHING -> PatternTerminalMenu.BUTTON_SMITHING;
            default -> PatternTerminalMenu.BUTTON_CRAFTING;
        };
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
        if (laidOutMode != menu.mode()) {
            laidOutMode = menu.mode();
            menu.applyLayout(layout);
        }
        if (substitutesButton != null) substitutesButton.visible = menu.mode() == PatternEncoder.Mode.CRAFTING;
        if (facesButton != null) facesButton.visible = menu.isProcessing();
        if (timesButton != null && divideButton != null) {
            timesButton.visible = divideButton.visible = menu.isProcessing();
            boolean shift = minecraft.hasShiftDown();
            timesButton.active = menu.isProcessing() && menu.encoder().canScale(shift ? 3 : 2, false);
            divideButton.active = menu.isProcessing() && menu.encoder().canScale(shift ? 3 : 2, true);
        }
        if (treeButton != null) {
            treeButton.visible = !menu.isProcessing();
            treeButton.active = menu.encoder().pattern() != null;
        }
        updateEncodeButton();
    }

    @Override
    protected void extractSection(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int x = leftPos + layout.sectionX();
        int y = topPos + layout.sectionY();
        GuiUtil.bigArrow(g, x + PatternTerminalMenu.ARROW_X, y + 20, GuiUtil.label());
        if (!menu.isProcessing()) GuiUtil.bigCell(g, x + PatternTerminalMenu.OUT_X, y + 18);
        // With Faces on, a tint over the inputs says clicks pick faces now
        if (menu.editingFaces()) {
            for (int i = 0; i < dev.ironvault.crafting.PatternData.INPUTS; i++) {
                Slot s = menu.slots.get(PatternTerminalMenu.INPUT_START + i);
                g.fill(leftPos + s.x, topPos + s.y, leftPos + s.x + 16, topPos + s.y + 16, 0x30B58CFF);
            }
        }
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
        return !stack.isEmpty() && !GuiUtil.bucketed(stack)
                && menu.getClientCraftables().contains(net.neoforged.neoforge.transfer.item.ItemResource.of(stack));
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = new ArrayList<>(super.getTooltipFromContainerItem(stack));
        Slot slot = hoveredSlot;
        if (slot != null && PatternTerminalMenu.isGhost(slot.index) && craftable(stack)) {
            lines.add(Component.translatable("gui.ironvault.pattern.craftable").withStyle(ChatFormatting.DARK_GREEN));
        }
        if (slot != null && PatternTerminalMenu.isGhost(slot.index) && slot.index < PatternTerminalMenu.OUTPUT_START && menu.isProcessing()) {
            int face = menu.encoder().face(slot.index - PatternTerminalMenu.INPUT_START);
            if (face != dev.ironvault.crafting.PatternData.AUTO || menu.editingFaces()) lines.add(faceLine(face));
        }
        if (slot != null && menu.editingFaces() && slot.index < PatternTerminalMenu.OUTPUT_START) {
            lines.add(Component.translatable("gui.ironvault.pattern.face_hint").withStyle(ChatFormatting.GRAY));
        } else if (slot != null && slot.index == PatternTerminalMenu.OUTPUT_START && menu.mode() == PatternEncoder.Mode.STONECUTTING) {
            PatternEncoder encoder = menu.encoder();
            lines.add(Component.translatable("gui.ironvault.pattern.stone_choice", encoder.stoneChoice() + 1, encoder.stoneOptions())
                    .withStyle(ChatFormatting.GRAY));
            if (encoder.stoneOptions() > 1) lines.add(Component.translatable("gui.ironvault.pattern.stone_hint").withStyle(ChatFormatting.GRAY));
        } else if (slot != null && PatternTerminalMenu.isGhost(slot.index)) {
            if (menu.isEditableGhost(slot.index)) {
                if (menu.isProcessing()) {
                    lines.add(Component.translatable(GuiUtil.bucketed(stack) ? "gui.ironvault.pattern.fluid_amount_hint"
                            : "gui.ironvault.pattern.amount_hint").withStyle(ChatFormatting.GRAY));
                }
                lines.add(Component.translatable("gui.ironvault.pattern.clear_hint").withStyle(ChatFormatting.GRAY));
            } else {
                lines.add(Component.translatable("gui.ironvault.pattern.result_hint").withStyle(ChatFormatting.GRAY));
            }
        }
        return lines;
    }

    /** "Goes into: the north face" (or any face). */
    private static Component faceLine(int face) {
        return Component.translatable("gui.ironvault.pattern.face", Component.translatable(face == dev.ironvault.crafting.PatternData.AUTO
                ? "gui.ironvault.pattern.face.any" : "gui.ironvault.pattern.face." + FACE_KEYS[face])).withStyle(ChatFormatting.LIGHT_PURPLE);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        Slot slot = hoveredSlot;
        if (slot == null || slot.hasItem() || !menu.getCarried().isEmpty()) return;
        String key = slot.index == PatternTerminalMenu.BLANK_SLOT ? "gui.ironvault.pattern.blank_slot"
                : slot.index == PatternTerminalMenu.ENCODED_SLOT ? "gui.ironvault.pattern.encoded_slot"
                : !menu.isEditableGhost(slot.index) ? null
                : menu.mode() == PatternEncoder.Mode.SMITHING ? "gui.ironvault.pattern.smithing_slot." + slot.index
                : menu.mode() == PatternEncoder.Mode.STONECUTTING ? "gui.ironvault.pattern.ghost_slot_stonecutting"
                : menu.isProcessing() ? "gui.ironvault.pattern.ghost_slot_processing" : "gui.ironvault.pattern.ghost_slot";
        if (key == null) return;
        List<Component> lines = new ArrayList<>(List.of(Component.translatable(key), Component.translatable(key + ".tooltip").withStyle(ChatFormatting.GRAY)));
        if (menu.editingFaces() && slot.index < PatternTerminalMenu.OUTPUT_START) {
            lines.add(faceLine(menu.encoder().face(slot.index - PatternTerminalMenu.INPUT_START)));
            lines.add(Component.translatable("gui.ironvault.pattern.face_hint").withStyle(ChatFormatting.GRAY));
        }
        g.setTooltipForNextFrame(font, lines, Optional.empty(), mouseX, mouseY);
    }

    /**
     * Fluids in ghost slots draw as the fluid with its amount, not as the marker item. An item the network can already
     * craft (a pattern for it is in an Autocrafter or Pattern Provider) gets the same small green corner as in the
     * storage grid, whether it's an ingredient or the result.
     */
    @Override
    protected void renderSlotContents(GuiGraphicsExtractor g, ItemStack stack, Slot slot, @Nullable String itemCount) {
        FluidStack fluid = GhostFluid.fluid(stack);
        var chemical = dev.ironvault.crafting.GhostChemical.resource(stack);
        if (!chemical.isEmpty()) {
            ChemicalRender.icon(g, chemical, slot.x, slot.y);
            GuiUtil.smallCount(g, font, FluidRender.shortAmount(dev.ironvault.crafting.GhostChemical.amount(stack)), slot.x, slot.y);
        } else if (fluid.isEmpty()) {
            super.renderSlotContents(g, stack, slot, itemCount);
            if (PatternTerminalMenu.isGhost(slot.index) && craftable(stack)) g.fill(slot.x, slot.y, slot.x + 2, slot.y + 2, CRAFTABLE_MARK);
        } else {
            FluidRender.icon(g, FluidResource.of(fluid), slot.x, slot.y);
            GuiUtil.smallCount(g, font, FluidRender.shortAmount(fluid.getAmount()), slot.x, slot.y);
        }
        faceBadge(g, slot);
    }

    /**
     * A processing input's face as a small letter in its top-right corner (D, U, N, S, W, E); with Faces on, every input
     * shows one, "*" for any face.
     */
    private void faceBadge(GuiGraphicsExtractor g, Slot slot) {
        if (!menu.isProcessing() || slot.index < PatternTerminalMenu.INPUT_START || slot.index >= PatternTerminalMenu.OUTPUT_START) return;
        int face = menu.encoder().face(slot.index - PatternTerminalMenu.INPUT_START);
        if (face == dev.ironvault.crafting.PatternData.AUTO && !menu.editingFaces()) return;
        String letter = face == dev.ironvault.crafting.PatternData.AUTO ? "*"
                : Component.translatable("gui.ironvault.pattern.face.letter." + FACE_KEYS[face]).getString();
        g.pose().pushMatrix();
        g.pose().translate(slot.x, slot.y);
        g.pose().scale(0.5f, 0.5f);
        g.text(font, letter, 32 - font.width(letter) - 1, 1, 0xFFD8B4FF, true);
        g.pose().popMatrix();
    }

    /**
     * Scrolling over a processing slot changes its amount: items by 1 (8 with shift), fluids by a bucket
     * (100 mB with shift).
     */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        // Scrolling over the stonecutter's result picks another one
        Slot hovered = hoveredSlot;
        if (hovered != null && hovered.index == PatternTerminalMenu.OUTPUT_START && menu.mode() == PatternEncoder.Mode.STONECUTTING && scrollY != 0) {
            button(scrollY < 0 ? PatternTerminalMenu.BUTTON_STONE_NEXT : PatternTerminalMenu.BUTTON_STONE_PREV);
            return true;
        }
        Slot slot = editableGhost();
        if (slot != null && slot.hasItem() && menu.isProcessing() && scrollY != 0) {
            int sign = (int) Math.signum(scrollY);
            ItemStack stack = slot.getItem();
            FluidStack fluid = GhostFluid.fluid(stack);
            var chemical = dev.ironvault.crafting.GhostChemical.resource(stack);
            if (!chemical.isEmpty()) {
                // A chemical by buckets (100 mB with Shift), as a fluid
                int step = minecraft.hasShiftDown() ? 100 : FluidType.BUCKET_VOLUME;
                int amount = dev.ironvault.crafting.GhostChemical.amount(stack);
                int next = sign > 0 ? (amount / step + 1) * step : ((amount + step - 1) / step - 1) * step;
                next = Math.clamp(next, step, GhostFluid.MAX_AMOUNT);
                if (next != amount) setGhost(slot.index, dev.ironvault.crafting.GhostChemical.stack(chemical, next));
                return true;
            }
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

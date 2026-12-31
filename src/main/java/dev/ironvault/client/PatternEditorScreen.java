package dev.ironvault.client;

import dev.ironvault.client.widget.IconButton;
import dev.ironvault.client.widget.Icons;
import dev.ironvault.client.widget.ThemedButton;
import dev.ironvault.menu.PatternEditorMenu;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * The Pattern Editor: 27 pattern slots; under them the factor with Multiply and Divide, then what to replace, what takes
 * its place and Replace; then a line saying how many patterns the last button changed (the ones it left as they were are
 * marked red).
 */
public class PatternEditorScreen extends IronvaultScreen<PatternEditorMenu> {
    private static final int STATUS_LINES = 3;
    private static final int LINE_H = 9;

    public PatternEditorScreen(PatternEditorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, PatternEditorMenu.WIDTH, PatternEditorMenu.INVENTORY_Y + 82);
    }

    private void button(int id) {
        if (menu.clickMenuButton(minecraft.player, id)) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    protected void init() {
        super.init();
        int x = leftPos;
        int y = topPos + PatternEditorMenu.AMOUNTS_Y;
        Tooltip stepTip = Tooltip.create(Component.translatable("gui.ironvault.pattern_editor.factor.tooltip"));
        addRenderableWidget(ThemedButton.builder(Component.literal("<"), b -> button(minecraft.hasShiftDown()
                ? PatternEditorMenu.BUTTON_FACTOR_DOWN_10 : PatternEditorMenu.BUTTON_FACTOR_DOWN)).bounds(x + 22, y, 12, 14).tooltip(stepTip).build());
        addRenderableWidget(ThemedButton.builder(Component.literal(">"), b -> button(minecraft.hasShiftDown()
                ? PatternEditorMenu.BUTTON_FACTOR_UP_10 : PatternEditorMenu.BUTTON_FACTOR_UP)).bounds(x + 56, y, 12, 14).tooltip(stepTip).build());
        addRenderableWidget(ThemedButton.builder(Component.translatable("gui.ironvault.pattern_editor.multiply"), b -> button(PatternEditorMenu.BUTTON_MULTIPLY))
                .bounds(x + 72, y, 50, 14).tooltip(Tooltip.create(Component.translatable("gui.ironvault.pattern_editor.multiply.tooltip"))).build());
        addRenderableWidget(ThemedButton.builder(Component.translatable("gui.ironvault.pattern_editor.divide"), b -> button(PatternEditorMenu.BUTTON_DIVIDE))
                .bounds(x + 124, y, 44, 14).tooltip(Tooltip.create(Component.translatable("gui.ironvault.pattern_editor.divide.tooltip"))).build());
        int ry = topPos + PatternEditorMenu.REPLACE_Y;
        addRenderableWidget(IconButton.of(x + 64, ry + 2, Icons.SWAP, () -> Component.translatable("gui.ironvault.pattern_editor.swap"),
                b -> button(PatternEditorMenu.BUTTON_SWAP)));
        addRenderableWidget(ThemedButton.builder(Component.translatable("gui.ironvault.pattern_editor.replace"), b -> button(PatternEditorMenu.BUTTON_REPLACE))
                .bounds(x + 82, ry, 86, 16).tooltip(Tooltip.create(Component.translatable("gui.ironvault.pattern_editor.replace.tooltip"))).build());
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        extractWindow(g);
        GuiUtil.slots(g, menu, leftPos, topPos);
        // From the thing replaced to what takes its place
        int ax = leftPos + PatternEditorMenu.FROM_X + 19;
        int ay = topPos + PatternEditorMenu.REPLACE_Y + 4;
        int color = GuiUtil.label();
        g.fill(ax, ay + 3, ax + 9, ay + 5, color);
        for (int i = 0; i < 4; i++) g.fill(ax + 9 + i, ay + i, ax + 10 + i, ay + 8 - i, color);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        // Patterns the last button left as they were
        for (int i = 0; i < PatternEditorMenu.PATTERNS; i++) {
            Slot s = menu.slots.get(i);
            if (s.hasItem() && menu.leftUnchanged(i)) g.fill(s.x, s.y, s.x + 16, s.y + 16, 0x70FF2A2A);
        }
        int y = PatternEditorMenu.AMOUNTS_Y + 3;
        g.text(font, Component.translatable("gui.ironvault.pattern_editor.by"), 8, y, GuiUtil.label(), false);
        String factor = "×" + menu.factor();
        g.text(font, factor, 45 - font.width(factor) / 2, y, GuiUtil.label(), false);
        List<FormattedCharSequence> lines = statusLines();
        // A translation too long for the three lines ends with "..."; hovering shows it whole
        statusCut = lines.size() > STATUS_LINES;
        int sy = PatternEditorMenu.STATUS_Y;
        for (int i = 0; i < Math.min(STATUS_LINES, lines.size()); i++) {
            FormattedCharSequence line = lines.get(i);
            if (statusCut && i == STATUS_LINES - 1) line = FormattedCharSequence.composite(line, Component.literal("...").getVisualOrderText());
            g.text(font, line, 8, sy + i * LINE_H, GuiUtil.label(), false);
        }
    }

    /** Whether the status didn't fit, so hovering it shows it whole. */
    private boolean statusCut;

    private List<FormattedCharSequence> statusLines() {
        List<FormattedCharSequence> lines = new ArrayList<>();
        for (Component line : status()) lines.addAll(font.split(line, imageWidth - 16 - (statusCut ? font.width("...") : 0)));
        return lines;
    }

    /** What the last button did, or what to do first. */
    private List<Component> status() {
        boolean s7 = GuiUtil.system7();
        ChatFormatting green = s7 ? ChatFormatting.DARK_GREEN : ChatFormatting.GREEN;
        ChatFormatting red = s7 ? ChatFormatting.DARK_RED : ChatFormatting.RED;
        ChatFormatting gray = s7 ? ChatFormatting.DARK_GRAY : ChatFormatting.GRAY;
        return switch (menu.lastAction()) {
            case PatternEditorMenu.NEEDS_PATTERNS -> List.of(Component.translatable("gui.ironvault.pattern_editor.needs_patterns").withStyle(red));
            case PatternEditorMenu.NEEDS_REPLACE_PAIR -> List.of(Component.translatable("gui.ironvault.pattern_editor.needs_pair").withStyle(red));
            case PatternEditorMenu.DID_MULTIPLY, PatternEditorMenu.DID_DIVIDE, PatternEditorMenu.DID_REPLACE -> {
                List<Component> lines = new ArrayList<>();
                lines.add(Component.translatable("gui.ironvault.pattern_editor.changed", menu.changed()).withStyle(green)
                        .append(Component.literal("   "))
                        .append(Component.translatable("gui.ironvault.pattern_editor.unchanged", menu.unchanged())
                                .withStyle(menu.unchanged() > 0 ? red : gray)));
                if (menu.unchanged() > 0) {
                    String why = switch (menu.lastAction()) {
                        case PatternEditorMenu.DID_MULTIPLY -> "multiply";
                        case PatternEditorMenu.DID_DIVIDE -> "divide";
                        default -> "replace";
                    };
                    lines.add(Component.translatable("gui.ironvault.pattern_editor.why." + why).withStyle(gray));
                }
                yield lines;
            }
            default -> List.of(Component.translatable("gui.ironvault.pattern_editor.hint").withStyle(gray));
        };
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        Slot slot = hoveredSlot;
        if (slot != null && !slot.hasItem() && menu.getCarried().isEmpty()
                && (slot.index == PatternEditorMenu.FROM_SLOT || slot.index == PatternEditorMenu.TO_SLOT)) {
            String key = slot.index == PatternEditorMenu.FROM_SLOT ? "gui.ironvault.pattern_editor.from" : "gui.ironvault.pattern_editor.to";
            List<FormattedCharSequence> lines = new ArrayList<>();
            lines.add(Component.translatable(key).getVisualOrderText());
            lines.addAll(font.split(Component.translatable("gui.ironvault.pattern_editor.ghost.tooltip").withStyle(ChatFormatting.GRAY), 200));
            g.setTooltipForNextFrame(font, lines, mouseX, mouseY);
            return;
        }
        if (statusCut && menu.getCarried().isEmpty()
                && isHovering(8, PatternEditorMenu.STATUS_Y, imageWidth - 16, STATUS_LINES * LINE_H, mouseX, mouseY)) {
            List<FormattedCharSequence> lines = new ArrayList<>();
            for (Component line : status()) lines.addAll(font.split(line, 200));
            g.setTooltipForNextFrame(font, lines, mouseX, mouseY);
            return;
        }
        super.extractTooltip(g, mouseX, mouseY);
    }
}

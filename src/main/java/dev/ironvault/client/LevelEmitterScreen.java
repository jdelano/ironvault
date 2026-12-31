package dev.ironvault.client;

import dev.ironvault.bus.LevelEmitterPart;
import dev.ironvault.client.widget.ThemedButton;
import dev.ironvault.crafting.GhostFluid;
import dev.ironvault.crafting.Resources;
import dev.ironvault.menu.LevelEmitterMenu;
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
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/**
 * Level Emitter: what to watch; the mode (a button across the window); the amount, and for Latched the amount it goes off
 * at, or what the crafting modes do; and whether the signal is on.
 */
public class LevelEmitterScreen extends IronvaultScreen<LevelEmitterMenu> {
    private static final int MODE_Y = 41;
    private static final int ROW_Y = 62;
    private static final int ROW2_Y = 80;
    private static final int FIELD_X = 70;
    private static final int FIELD_W = 54;
    private static final int LAMP_Y = 96;

    private final FieldSet fields;
    private Button modeButton;
    private EditBox thresholdBox;
    private EditBox untilBox;

    public LevelEmitterScreen(LevelEmitterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, LevelEmitterMenu.INVENTORY_Y + 82);
        fields = new FieldSet(menu.containerId);
    }

    @Override
    protected void init() {
        super.init();
        modeButton = addRenderableWidget(ThemedButton.builder(modeLabel(), b -> {
                    int id = minecraft.hasShiftDown() ? LevelEmitterMenu.BUTTON_MODE_BACK : LevelEmitterMenu.BUTTON_MODE;
                    if (menu.clickMenuButton(minecraft.player, id)) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
                }).bounds(leftPos + 7, topPos + MODE_Y, imageWidth - 14, 16)
                .tooltip(Tooltip.create(Component.translatable("gui.ironvault.level_emitter.mode.tooltip"))).build());
        thresholdBox = addRenderableWidget(fields.add(font, leftPos + FIELD_X, topPos + ROW_Y, FIELD_W, LevelEmitterMenu.FIELD_THRESHOLD,
                Long.toString(menu.threshold()), 9, s -> s.isEmpty() || s.matches("\\d+"), Component.translatable("gui.ironvault.level_emitter.threshold")));
        thresholdBox.setTooltip(Tooltip.create(Component.translatable("gui.ironvault.level_emitter.threshold.tooltip")));
        untilBox = addRenderableWidget(fields.add(font, leftPos + FIELD_X, topPos + ROW2_Y, FIELD_W, LevelEmitterMenu.FIELD_UNTIL,
                Long.toString(menu.until()), 9, s -> s.isEmpty() || s.matches("\\d+"), Component.translatable("gui.ironvault.level_emitter.off_at")));
        untilBox.setTooltip(Tooltip.create(Component.translatable("gui.ironvault.level_emitter.until.tooltip")));
        showFields();
    }

    private Component modeLabel() {
        return Component.translatable(switch (menu.mode()) {
            case LevelEmitterPart.MODE_BELOW -> "gui.ironvault.level_emitter.below";
            case LevelEmitterPart.MODE_LATCHED -> "gui.ironvault.level_emitter.latched";
            case LevelEmitterPart.MODE_WHILE_CRAFTING -> "gui.ironvault.level_emitter.while_crafting";
            case LevelEmitterPart.MODE_TO_CRAFT -> "gui.ironvault.level_emitter.to_craft";
            default -> "gui.ironvault.level_emitter.at_least";
        });
    }

    /** Whether the mode counts what's stored (so it has an amount); the crafting modes don't. */
    private boolean counts() {
        return menu.mode() < LevelEmitterPart.MODE_WHILE_CRAFTING;
    }

    private void showFields() {
        thresholdBox.visible = counts();
        untilBox.visible = menu.mode() == LevelEmitterPart.MODE_LATCHED;
    }

    private boolean watchesFluid() {
        return GuiUtil.bucketed(menu.watched());
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        modeButton.setMessage(modeLabel());
        showFields();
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

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        extractWindow(g);
        GuiUtil.slots(g, menu, leftPos, topPos);
        fields.drawFrames(g);
        // The signal lamp: a redstone-red square when on
        int x = leftPos + 8, y = topPos + LAMP_Y;
        GuiUtil.inset(g, x, y, 9, 9);
        g.fill(x + 1, y + 1, x + 8, y + 8, menu.lit() ? 0xFFFF2A1A : 0xFF4A1410);
        if (menu.lit()) g.fill(x + 2, y + 2, x + 4, y + 4, 0xFFFFB8A8);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractLabels(g, mouseX, mouseY);
        int textX = LevelEmitterMenu.SLOT_X + 22;
        ItemStack watched = menu.watched();
        if (watched.isEmpty()) {
            GuiUtil.fittedText(g, font, Component.translatable("gui.ironvault.level_emitter.empty"), textX, LevelEmitterMenu.SLOT_Y + 4,
                    imageWidth - textX - 8, GuiUtil.hint());
        } else {
            FluidResource fluid = GhostFluid.resource(watched);
            Component name = fluid.isEmpty() ? watched.getHoverName() : fluid.getHoverName();
            GuiUtil.fittedText(g, font, name, textX, LevelEmitterMenu.SLOT_Y - 1, imageWidth - textX - 8, GuiUtil.label());
            String amount = !GuiUtil.bucketed(watched) ? String.format(java.util.Locale.ROOT, "%,d", menu.stored()) : Resources.fluidAmount(menu.stored());
            g.text(font, Component.translatable("gui.ironvault.level_emitter.stored", amount), textX, LevelEmitterMenu.SLOT_Y + 9,
                    GuiUtil.hint(), false);
        }
        Component unit = Component.translatable(watchesFluid() ? "gui.ironvault.level_emitter.buckets" : "gui.ironvault.level_emitter.items");
        if (counts()) {
            boolean latched = menu.mode() == LevelEmitterPart.MODE_LATCHED;
            GuiUtil.fittedText(g, font, Component.translatable(latched ? "gui.ironvault.level_emitter.below" : "gui.ironvault.level_emitter.threshold"),
                    8, ROW_Y + 3, FIELD_X - 12, GuiUtil.label());
            g.text(font, unit, FIELD_X + FIELD_W + 4, ROW_Y + 3, GuiUtil.label(), false);
            if (latched) {
                GuiUtil.fittedText(g, font, Component.translatable("gui.ironvault.level_emitter.off_at"), 8, ROW2_Y + 3, FIELD_X - 12, GuiUtil.label());
                g.text(font, unit, FIELD_X + FIELD_W + 4, ROW2_Y + 3, GuiUtil.label(), false);
            }
        } else {
            // What the crafting modes do, in the rows the amounts use
            String key = menu.mode() == LevelEmitterPart.MODE_TO_CRAFT ? "gui.ironvault.level_emitter.to_craft.hint"
                    : "gui.ironvault.level_emitter.while_crafting.hint";
            List<net.minecraft.util.FormattedCharSequence> lines = font.split(Component.translatable(key), imageWidth - 16);
            // A translation too long for three lines ends with "..."; hovering shows it whole
            hintCut = lines.size() > HINT_LINES;
            if (hintCut) lines = font.split(Component.translatable(key), imageWidth - 16 - font.width("..."));
            for (int i = 0; i < Math.min(HINT_LINES, lines.size()); i++) {
                net.minecraft.util.FormattedCharSequence line = lines.get(i);
                if (hintCut && i == HINT_LINES - 1) line = net.minecraft.util.FormattedCharSequence.composite(line, Component.literal("...").getVisualOrderText());
                g.text(font, line, 8, ROW_Y + i * 10, GuiUtil.hint(), false);
            }
        }
        Component state = switch (menu.status()) {
            case LevelEmitterPart.STATUS_OFFLINE -> Component.translatable("gui.ironvault.status.no_power");
            case LevelEmitterPart.STATUS_NOTHING -> Component.translatable("gui.ironvault.level_emitter.nothing");
            default -> Component.translatable(menu.lit() ? "gui.ironvault.level_emitter.on" : "gui.ironvault.level_emitter.off");
        };
        GuiUtil.fittedText(g, font, state, 22, LAMP_Y + 1, imageWidth - 30,
                menu.status() == LevelEmitterPart.STATUS_OFFLINE ? GuiUtil.alert() : GuiUtil.label());
    }

    private static final int HINT_LINES = 3;
    /** Whether the crafting mode's explanation didn't fit, so hovering it shows it whole. */
    private boolean hintCut;

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        if (hintCut && !counts() && menu.getCarried().isEmpty() && isHovering(8, ROW_Y, imageWidth - 16, HINT_LINES * 10, mouseX, mouseY)) {
            String key = menu.mode() == LevelEmitterPart.MODE_TO_CRAFT ? "gui.ironvault.level_emitter.to_craft.hint"
                    : "gui.ironvault.level_emitter.while_crafting.hint";
            g.setTooltipForNextFrame(font, font.split(Component.translatable(key), 200), mouseX, mouseY);
            return;
        }
        if (menu.getCarried().isEmpty() && hoveredSlot != null && hoveredSlot.index == 0) {
            List<Component> lines = new java.util.ArrayList<>();
            if (hoveredSlot.hasItem()) {
                FluidResource fluid = GhostFluid.resource(hoveredSlot.getItem());
                lines.add(fluid.isEmpty() ? hoveredSlot.getItem().getHoverName() : fluid.getHoverName());
            }
            lines.add(Component.translatable("gui.ironvault.level_emitter.slot").withStyle(ChatFormatting.GRAY));
            g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
            return;
        }
        super.extractTooltip(g, mouseX, mouseY);
    }
}

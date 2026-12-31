package dev.ironvault.client;

import dev.ironvault.menu.GridMenu;
import dev.ironvault.packet.CraftPlanPayload;
import dev.ironvault.packet.CraftRequestPayload;
import dev.ironvault.crafting.Resources;
import dev.ironvault.packet.ResourceEntry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import dev.ironvault.client.widget.ThemedButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;
import org.jspecify.annotations.Nullable;

/**
 * Choose how many of an item to craft (or how much of a fluid or chemical, in mB), preview what it will use (and what is
 * missing), then start. The terminal stays open underneath; Escape or Back returns to it.
 */
public class CraftAmountScreen extends Screen {
    private static final int W = 220;
    private static final int H = 212;
    /** Content starts below the title bar. */
    private static final int TOP = 18;

    private final Screen parent;
    private final GridMenu menu;
    private final Resource resource;
    private final ItemStack icon;
    /** One unit: an item, or a bucket (1,000 mB) of a fluid or chemical. */
    private final int unit;
    private final int max;
    private EditBox amountBox;
    private Button startButton;
    private Button previewButton;
    private @Nullable CraftPlanPayload plan;
    private int requestedAmount = -1;
    /** What's typed in the amount box, kept when the screen is rebuilt (back from the preview, or the window resized). */
    private String amountText = "1";
    /** Ticks until a typed amount is previewed (-1: nothing to preview), so typing "250" asks once, not three times. */
    private int previewIn = -1;
    private static final int TYPING_PAUSE = 6;

    static {
        CraftPlanPayload.clientHandler = payload -> {
            var screen = net.minecraft.client.Minecraft.getInstance().screen;
            if (screen instanceof CraftPreviewScreen preview) screen = preview.parent();
            if (screen instanceof CraftAmountScreen amount) amount.onPlan(payload);
        };
    }

    public CraftAmountScreen(Screen parent, GridMenu menu, Resource resource) {
        this(parent, menu, resource, Resources.bucketed(resource) ? 1_000 : 1);
    }

    /** Opens with {@code amount} filled in (mB for a fluid or chemical). */
    public CraftAmountScreen(Screen parent, GridMenu menu, Resource resource, int amount) {
        super(Component.translatable("gui.ironvault.craft.title"));
        this.parent = parent;
        this.menu = menu;
        this.resource = resource;
        this.icon = Resources.icon(resource);
        this.unit = Resources.bucketed(resource) ? 1_000 : 1;
        this.max = GridMenu.maxRequest(resource);
        this.amountText = Integer.toString(Math.max(1, Math.min(max, amount)));
    }

    /**
     * Asks for each of {@code items} in turn, over the terminal showing {@code menu}: a Request Crafting screen for the
     * first, and when it's started (or Back is pressed) the next, then the terminal again. False, opening nothing, while
     * the terminal isn't the screen shown.
     */
    public static boolean requestAll(GridMenu menu, java.util.Map<ItemResource, Integer> items) {
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
        if (!(mc.screen instanceof GridScreen<?> terminal) || terminal.getMenu() != menu) return false;
        if (items.isEmpty()) return true;
        List<java.util.Map.Entry<ItemResource, Integer>> list = new ArrayList<>(items.entrySet());
        Screen next = terminal;
        for (int i = list.size() - 1; i >= 0; i--) next = new CraftAmountScreen(next, menu, list.get(i).getKey(), list.get(i).getValue());
        mc.setScreen(next);
        return true;
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return (height - H) / 2;
    }

    @Override
    protected void init() {
        int x = left();
        int y = top();
        amountBox = new dev.ironvault.client.widget.FlatEditBox(font, x + 63, y + TOP + 32, 94, 10, Component.translatable("gui.ironvault.craft.amount"));
        amountBox.setBordered(false);
        amountBox.setTextColor(GuiUtil.fieldText());
        amountBox.setTextShadow(!GuiUtil.system7());
        // Up to 100,000 items, or 100,000 buckets of a fluid or chemical typed in mB
        amountBox.setFilter(s -> s.isEmpty() || (s.matches(unit > 1 ? "\\d{1,9}" : "\\d{1,6}")));
        amountBox.setValue(amountText);
        amountBox.setResponder(s -> {
            amountText = s;
            plan = null;
            startButton.active = false;
            previewButton.active = false;
            previewIn = TYPING_PAUSE;
        });
        addRenderableWidget(amountBox);
        setInitialFocus(amountBox);
        // Steps of 1, 10 and 64: items, or buckets of a fluid or chemical
        int[] deltas = {-64, -10, -1, 1, 10, 64};
        for (int i = 0; i < deltas.length; i++) {
            int d = deltas[i];
            String label = (d > 0 ? "+" : "") + d + (unit > 1 ? " B" : "");
            addRenderableWidget(ThemedButton.builder(Component.literal(label), b -> adjust(d * unit))
                    .bounds(x + 10 + i * 34, y + TOP + 48, 32, 16).build());
        }
        // The summary above updates by itself; Preview opens the full itemized list
        previewButton = addRenderableWidget(ThemedButton.builder(Component.translatable("gui.ironvault.craft.preview"),
                b -> minecraft.setScreen(new CraftPreviewScreen(this))).bounds(x + 10, y + H - 26, 64, 18)
                .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("gui.ironvault.craft.preview.tooltip"))).build());
        previewButton.active = plan != null;
        // Start last, on the right
        addRenderableWidget(ThemedButton.builder(Component.translatable("gui.back"), b -> onClose())
                .bounds(x + 78, y + H - 26, 64, 18).build());
        startButton = addRenderableWidget(ThemedButton.builder(Component.translatable("gui.ironvault.craft.start"), b -> send(true))
                .bounds(x + 146, y + H - 26, 64, 18).build());
        startButton.active = false;
        send(false);
    }

    /** The latest preview from the server (null while one is being worked out). */
    @Nullable CraftPlanPayload plan() {
        return plan;
    }

    boolean canStart() {
        return startButton != null && startButton.active;
    }

    /** Starts the job (from this screen or the itemized preview). */
    void start() {
        if (canStart()) send(true);
    }

    Resource resource() {
        return resource;
    }

    ItemStack icon() {
        return icon;
    }

    int amount() {
        try {
            return Math.max(1, Math.min(max, Integer.parseInt(amountBox.getValue())));
        } catch (NumberFormatException e) {
            return unit;
        }
    }

    private void adjust(int delta) {
        int value = (int) Math.max(1, Math.min(max, (long) amount() + delta));
        if (amount() == unit && delta > unit) value = delta; // 1 + 64 -> 64 (1 B + 64 B -> 64 B), which is what people expect
        amountBox.setValue(Integer.toString(value));
        send(false);
    }

    @Override
    public void tick() {
        super.tick();
        if (previewIn > 0 && --previewIn == 0) send(false);
    }

    private void send(boolean start) {
        previewIn = -1;
        requestedAmount = amount();
        ClientPacketDistributor.sendToServer(new CraftRequestPayload(menu.containerId, resource, requestedAmount, start));
    }

    void onPlan(CraftPlanPayload payload) {
        if (!payload.resource().equals(resource)) return;
        if (payload.state() == CraftPlanPayload.STARTED) {
            onClose();
            return;
        }
        plan = payload;
        startButton.active = payload.state() == CraftPlanPayload.OK && payload.amount() == amount();
        if (previewButton != null) previewButton.active = true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == 257 || event.key() == 335) { // Enter
            send(startButton.active);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0 && GuiUtil.onCloseBox(event.x(), event.y(), left(), top())) {
            onClose();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        int x = left();
        int y = top();
        GuiUtil.window(g, font, x, y, W, H, title, false, mouseX, mouseY);
        GuiUtil.slot(g, x + 9, y + TOP + 4);
        GuiUtil.resourceIcon(g, resource, x + 10, y + TOP + 5);
        g.text(font, Resources.name(resource), x + 32, y + TOP + 9, GuiUtil.label(), false);
        g.text(font, Component.translatable("gui.ironvault.craft.amount"), x + 10, y + TOP + 33, GuiUtil.label(), false);
        GuiUtil.textField(g, x + 60, y + TOP + 30, 100, 13);
        // A fluid or chemical is typed in millibuckets
        if (unit > 1) g.text(font, "mB", x + 164, y + TOP + 33, GuiUtil.label(), false);
        GuiUtil.well(g, x + 9, y + TOP + 70, W - 18, H - TOP - 100);

        List<Component> lines = new ArrayList<>();
        if (plan == null) {
            lines.add(Component.translatable("gui.ironvault.craft.calculating").withStyle(ChatFormatting.GRAY));
        } else {
            switch (plan.state()) {
                case CraftPlanPayload.NO_NETWORK -> lines.add(Component.translatable("gui.ironvault.craft.no_network").withStyle(ChatFormatting.RED));
                case CraftPlanPayload.NO_CRAFTER -> lines.add(Component.translatable("gui.ironvault.craft.no_crafter").withStyle(ChatFormatting.RED));
                case CraftPlanPayload.NO_AUTOCRAFTER -> lines.add(Component.translatable("gui.ironvault.craft.no_autocrafter").withStyle(ChatFormatting.RED));
                case CraftPlanPayload.CHANGED -> lines.add(Component.translatable("gui.ironvault.craft.changed").withStyle(ChatFormatting.RED));
                default -> {
                }
            }
            boolean light = GuiUtil.system7();
            CraftPlanPayload.Memory memory = plan.memory();
            if (plan.state() == CraftPlanPayload.NO_MEMORY) {
                ChatFormatting red = light ? ChatFormatting.DARK_RED : ChatFormatting.RED;
                lines.add(Component.translatable("gui.ironvault.craft.no_memory").withStyle(red, ChatFormatting.BOLD));
                if (!memory.fitsItems()) {
                    lines.add(Component.translatable("gui.ironvault.craft.memory_needs", count(memory.items())).withStyle(red));
                    lines.add(Component.translatable("gui.ironvault.craft.memory_best", count(memory.bestItems())).withStyle(red));
                    if (memory.types() > memory.bestTypes()) {
                        lines.add(Component.translatable("gui.ironvault.craft.memory_kinds", memory.types(), memory.bestTypes()).withStyle(red));
                    }
                }
                if (!memory.fitsFluid()) {
                    lines.add(Component.translatable("gui.ironvault.craft.memory_fluid_needs", Resources.fluidAmount(memory.fluid())).withStyle(red));
                    lines.add(Component.translatable("gui.ironvault.craft.memory_fluid_best", Resources.fluidAmount(memory.bestFluid())).withStyle(red));
                    if (memory.fluidTypes() > memory.bestFluidTypes()) {
                        lines.add(Component.translatable("gui.ironvault.craft.memory_fluid_kinds", memory.fluidTypes(), memory.bestFluidTypes())
                                .withStyle(red));
                    }
                }
                lines.add(Component.translatable(memory.fitsItems() ? "gui.ironvault.craft.memory_fluid_hint" : "gui.ironvault.craft.memory_hint")
                        .withStyle(red));
            } else if (plan.missing().isEmpty()) {
                ChatFormatting gray = light ? ChatFormatting.DARK_GRAY : ChatFormatting.GRAY;
                if (memory.items() > 0) lines.add(Component.translatable("gui.ironvault.craft.memory", count(memory.items())).withStyle(gray));
                if (memory.fluid() > 0) {
                    lines.add(Component.translatable("gui.ironvault.craft.memory_fluid", Resources.fluidAmount(memory.fluid())).withStyle(gray));
                }
            }
            addSection(lines, "gui.ironvault.craft.missing", plan.missing(), light ? ChatFormatting.DARK_RED : ChatFormatting.RED);
            addSection(lines, "gui.ironvault.craft.crafts", plan.crafted(), light ? ChatFormatting.DARK_GREEN : ChatFormatting.GREEN);
            addSection(lines, "gui.ironvault.craft.uses", plan.used(), light ? ChatFormatting.DARK_GRAY : ChatFormatting.GRAY);
        }
        // Long lines wrap inside the box; a wrapped line keeps its indent
        List<FormattedCharSequence> rows = new ArrayList<>();
        int width = W - 26;
        for (Component line : lines) {
            List<FormattedCharSequence> parts = font.split(line, width);
            for (int i = 0; i < parts.size(); i++) {
                rows.add(i == 0 ? parts.get(i) : FormattedCharSequence.composite(INDENT, parts.get(i)));
            }
        }
        int maxLines = (H - TOP - 106) / 10;
        int listY = y + TOP + 74;
        // When the list is too long, the last line says how many more there are instead
        int shown = rows.size() > maxLines ? maxLines - 1 : rows.size();
        for (int i = 0; i < shown; i++) {
            g.text(font, rows.get(i), x + 13, listY + i * 10, GuiUtil.fieldText(), false);
        }
        if (rows.size() > maxLines) {
            g.text(font, Component.translatable("gui.ironvault.craft.more", rows.size() - shown), x + 13, listY + shown * 10, 0xFF888888, false);
        }
    }

    private static final FormattedCharSequence INDENT = Component.literal("  ").getVisualOrderText();

    private static String count(long n) {
        return String.format("%,d", n);
    }

    private static void addSection(List<Component> lines, String key, List<ResourceEntry> entries, ChatFormatting color) {
        if (entries.isEmpty()) return;
        lines.add(Component.translatable(key).withStyle(color, ChatFormatting.BOLD));
        for (ResourceEntry e : entries) {
            lines.add(Component.literal("  ").append(Resources.line(e.resource(), e.amount())).withStyle(color));
        }
    }
}

package dev.ironvault.client;

import dev.ironvault.menu.GridMenu;
import dev.ironvault.packet.CraftPlanPayload;
import dev.ironvault.packet.CraftRequestPayload;
import dev.ironvault.packet.GridEntry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jspecify.annotations.Nullable;

/**
 * Choose how many of an item to craft, preview what it will use (and what is missing), then start.
 * The terminal stays open underneath; Escape or Back returns to it.
 */
public class CraftAmountScreen extends Screen {
    private static final int W = 220;
    private static final int H = 200;

    private final Screen parent;
    private final GridMenu menu;
    private final ItemResource resource;
    private final ItemStack icon;
    private EditBox amountBox;
    private Button startButton;
    private @Nullable CraftPlanPayload plan;
    private int requestedAmount = -1;

    static {
        CraftPlanPayload.clientHandler = payload -> {
            if (net.minecraft.client.Minecraft.getInstance().screen instanceof CraftAmountScreen screen) screen.onPlan(payload);
        };
    }

    public CraftAmountScreen(Screen parent, GridMenu menu, ItemResource resource) {
        super(Component.translatable("gui.ironvault.craft.title"));
        this.parent = parent;
        this.menu = menu;
        this.resource = resource;
        this.icon = resource.toStack(1);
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
        amountBox = new EditBox(font, x + 60, y + 30, 100, 16, Component.translatable("gui.ironvault.craft.amount"));
        amountBox.setFilter(s -> s.isEmpty() || (s.matches("\\d{1,6}")));
        amountBox.setValue("1");
        amountBox.setResponder(s -> {
            plan = null;
            startButton.active = false;
        });
        addRenderableWidget(amountBox);
        setInitialFocus(amountBox);
        int[] deltas = {-64, -10, -1, 1, 10, 64};
        for (int i = 0; i < deltas.length; i++) {
            int d = deltas[i];
            addRenderableWidget(Button.builder(Component.literal((d > 0 ? "+" : "") + d), b -> adjust(d))
                    .bounds(x + 10 + i * 34, y + 52, 32, 16).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.ironvault.craft.preview"), b -> send(false))
                .bounds(x + 10, y + H - 26, 64, 18).build());
        startButton = addRenderableWidget(Button.builder(Component.translatable("gui.ironvault.craft.start"), b -> send(true))
                .bounds(x + 78, y + H - 26, 64, 18).build());
        startButton.active = false;
        addRenderableWidget(Button.builder(Component.translatable("gui.back"), b -> onClose())
                .bounds(x + 146, y + H - 26, 64, 18).build());
        send(false);
    }

    private int amount() {
        try {
            return Math.max(1, Math.min(100_000, Integer.parseInt(amountBox.getValue())));
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    private void adjust(int delta) {
        int value = Math.max(1, Math.min(100_000, amount() + delta));
        if (amount() == 1 && delta > 1) value = delta; // 1 + 64 -> 64, which is what people expect
        amountBox.setValue(Integer.toString(value));
        send(false);
    }

    private void send(boolean start) {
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
        GuiUtil.panel(g, x, y, W, H);
        GuiUtil.slot(g, x + 9, y + 9);
        g.item(icon, x + 10, y + 10);
        g.text(font, Component.translatable("gui.ironvault.craft.title"), x + 32, y + 9, GuiUtil.LABEL, false);
        g.text(font, icon.getHoverName(), x + 32, y + 19, 0xFF202020, false);
        g.text(font, Component.translatable("gui.ironvault.craft.amount"), x + 10, y + 34, GuiUtil.LABEL, false);
        GuiUtil.inset(g, x + 9, y + 73, W - 18, H - 104);

        List<Component> lines = new ArrayList<>();
        if (plan == null) {
            lines.add(Component.translatable("gui.ironvault.craft.calculating").withStyle(ChatFormatting.GRAY));
        } else {
            switch (plan.state()) {
                case CraftPlanPayload.NO_NETWORK -> lines.add(Component.translatable("gui.ironvault.craft.no_network").withStyle(ChatFormatting.RED));
                case CraftPlanPayload.NO_CRAFTER -> lines.add(Component.translatable("gui.ironvault.craft.no_crafter").withStyle(ChatFormatting.RED));
                case CraftPlanPayload.CHANGED -> lines.add(Component.translatable("gui.ironvault.craft.changed").withStyle(ChatFormatting.RED));
                default -> {
                }
            }
            addSection(lines, "gui.ironvault.craft.missing", plan.missing(), ChatFormatting.RED);
            addSection(lines, "gui.ironvault.craft.crafts", plan.crafted(), ChatFormatting.DARK_GREEN);
            addSection(lines, "gui.ironvault.craft.uses", plan.used(), ChatFormatting.DARK_GRAY);
        }
        int maxLines = (H - 108) / 10;
        for (int i = 0; i < Math.min(lines.size(), maxLines); i++) {
            g.text(font, lines.get(i), x + 13, y + 77 + i * 10, 0xFFFFFFFF, false);
        }
        if (lines.size() > maxLines) {
            g.text(font, Component.translatable("gui.ironvault.craft.more", lines.size() - maxLines + 1), x + 13, y + 77 + (maxLines - 1) * 10, 0xFFAAAAAA, false);
        }
    }

    private static void addSection(List<Component> lines, String key, List<GridEntry> entries, ChatFormatting color) {
        if (entries.isEmpty()) return;
        lines.add(Component.translatable(key).withStyle(color, ChatFormatting.BOLD));
        for (GridEntry e : entries) {
            lines.add(Component.literal("  " + String.format("%,d", e.amount()) + " x ").append(e.resource().getHoverName()).withStyle(color));
        }
    }
}

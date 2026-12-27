package dev.ironvault.client;

import dev.ironvault.client.widget.ThemedButton;
import dev.ironvault.crafting.PatternUpload;
import dev.ironvault.menu.PatternTerminalMenu;
import dev.ironvault.packet.UploadPickPayload;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/**
 * Encode and upload, when it couldn't tell which Pattern Provider a processing pattern is for: the providers with room,
 * each named after the machine it feeds (those beside one of the recipe's machines first). Picking one uploads the
 * pattern there; going back leaves it in the terminal's encoded slot.
 */
public class UploadTargetScreen extends Screen {
    private static final int W = 230;
    private static final int TOP = 18;
    private static final int ROW_H = 20;
    private static final int HEAD = TOP + 22;
    private static final int FOOT = 30;

    private final @Nullable Screen parent;
    private final PatternTerminalMenu menu;
    private final List<PatternUpload.View> choices;
    private int visible;
    private int offset;
    private int h;

    /** Opens the picker over the Pattern Encoding Terminal the choices are for. */
    public static void open(dev.ironvault.packet.UploadChoicesPayload payload) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player != null && mc.player.containerMenu instanceof PatternTerminalMenu m && m.containerId == payload.containerId()) {
            mc.setScreen(new UploadTargetScreen(mc.screen, m, payload.choices()));
        }
    }

    public UploadTargetScreen(@Nullable Screen parent, PatternTerminalMenu menu, List<PatternUpload.View> choices) {
        super(Component.translatable("gui.ironvault.upload.title"));
        this.parent = parent;
        this.menu = menu;
        this.choices = choices;
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return (height - h) / 2;
    }

    @Override
    protected void init() {
        visible = Math.max(1, Math.min(choices.size(), (Math.min(260, height - 16) - HEAD - FOOT) / ROW_H));
        h = HEAD + visible * ROW_H + 2 + FOOT;
        offset = Mth.clamp(offset, 0, Math.max(0, choices.size() - visible));
        addRenderableWidget(ThemedButton.builder(Component.translatable("gui.ironvault.upload.keep"), b -> onClose())
                .bounds(left() + W / 2 - 60, top() + h - 24, 120, 18).build());
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        int x = left();
        int y = top();
        GuiUtil.window(g, font, x, y, W, h, title, false, mouseX, mouseY);
        GuiUtil.fittedText(g, font, Component.translatable("gui.ironvault.upload.which"), x + 8, y + TOP + 6, W - 16, GuiUtil.label());
        int listY = y + HEAD;
        GuiUtil.inset(g, x + 7, listY - 1, W - 14, visible * ROW_H + 2);
        boolean s7 = GuiUtil.system7();
        int green = s7 ? 0xFF107010 : 0xFF55FF55;
        for (int r = 0; r < visible && offset + r < choices.size(); r++) {
            PatternUpload.View c = choices.get(offset + r);
            int ry = listY + r * ROW_H;
            if (mouseX >= x + 8 && mouseX < x + W - 8 && mouseY >= ry && mouseY < ry + ROW_H) g.fill(x + 8, ry, x + W - 8, ry + ROW_H, 0x30FFFFFF);
            g.item(c.icon(), x + 10, ry + 2);
            Component free = Component.translatable("gui.ironvault.upload.free", c.free());
            int freeW = font.width(free);
            g.text(font, free, x + W - 12 - freeW, ry + 6, GuiUtil.hint(), false);
            int nameW = W - 12 - freeW - 4 - (x + 30 - x);
            Component name = c.matches() ? Component.empty().append(c.name()).append(Component.translatable("gui.ironvault.upload.match")) : c.name();
            GuiUtil.fittedText(g, font, name, x + 30, ry + 6, nameW, c.matches() ? green : GuiUtil.label());
        }
        if (choices.size() > visible) {
            Component more = Component.translatable("gui.ironvault.upload.scroll", offset + 1, Math.min(choices.size(), offset + visible), choices.size());
            GuiUtil.fittedText(g, font, more, x + 8, listY + visible * ROW_H + 4, W - 16, GuiUtil.hint());
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            if (GuiUtil.onCloseBox(event.x(), event.y(), left(), top())) {
                onClose();
                return true;
            }
            int listY = top() + HEAD;
            for (int r = 0; r < visible && offset + r < choices.size(); r++) {
                int ry = listY + r * ROW_H;
                if (event.x() >= left() + 8 && event.x() < left() + W - 8 && event.y() >= ry && event.y() < ry + ROW_H) {
                    PatternUpload.View c = choices.get(offset + r);
                    ClientPacketDistributor.sendToServer(new UploadPickPayload(menu.containerId, c.pos(), c.side()));
                    onClose();
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        offset = Mth.clamp(offset - (int) Math.signum(scrollY), 0, Math.max(0, choices.size() - visible));
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Back to the terminal; the pattern stays in its encoded slot. */
    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}

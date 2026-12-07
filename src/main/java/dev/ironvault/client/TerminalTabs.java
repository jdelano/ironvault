package dev.ironvault.client;

import dev.ironvault.Ironvault;
import dev.ironvault.menu.TerminalKind;
import dev.ironvault.menu.TerminalMenu;
import dev.ironvault.packet.SwitchTabPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** The column of tabs left of a Universal Terminal's window: one per mode, the current one pressed in. */
public final class TerminalTabs {
    public static final int SIZE = 22;
    private static final int GAP = 2;
    /** Where the column starts below the window's top edge (under the title bar). */
    private static final int TOP = 18;
    /** How far a wireless terminal's card panel pushes the column left. */
    public static final int PANEL_ROOM = 28;

    private TerminalTabs() {
    }

    /** Adds the tabs for a menu shown inside a Universal Terminal; returns the area they cover (empty otherwise). */
    public static List<Rect2i> add(Object menu, int left, int top, Consumer<AbstractWidget> adder) {
        if (!(menu instanceof TerminalMenu terminal) || terminal.universalTab() == null) return List.of();
        TerminalKind current = terminal.universalTab();
        int x = left - SIZE - 1 - (terminal.wireless() ? PANEL_ROOM : 0);
        int y = top + TOP;
        for (TerminalKind kind : TerminalKind.TABS) {
            adder.accept(new Tab(x, y, kind, kind == current));
            y += SIZE + GAP;
        }
        List<Rect2i> areas = new ArrayList<>();
        areas.add(new Rect2i(x, top + TOP, SIZE, TerminalKind.TABS.size() * (SIZE + GAP)));
        return areas;
    }

    /** The front texture of the terminal a tab stands for. */
    private static Identifier face(TerminalKind kind) {
        String name = switch (kind) {
            case PATTERN -> "pattern_terminal";
            case ACCESS -> "pattern_access_terminal";
            case STATUS -> "crafting_status_terminal";
            default -> "crafting_terminal";
        };
        return Ironvault.id("textures/block/" + name + "_front.png");
    }

    /** One tab: a tool button showing the terminal's screen, pressed in while it is the current mode. */
    private static final class Tab extends Button {
        private final Identifier face;
        private final boolean current;

        Tab(int x, int y, TerminalKind kind, boolean current) {
            super(x, y, SIZE, SIZE, Component.translatable("gui.ironvault.tab." + kind.getSerializedName()), b -> {
                if (!current) ClientPacketDistributor.sendToServer(new SwitchTabPayload(kind.ordinal()));
            }, DEFAULT_NARRATION);
            this.face = face(kind);
            this.current = current;
            setTooltip(Tooltip.create(getMessage()));
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
            boolean pressed = isHovered() && Minecraft.getInstance().mouseHandler.isLeftPressed();
            GuiUtil.toolFace(g, getX(), getY(), getWidth(), getHeight(), true, isHoveredOrFocused(), pressed, current);
            int shift = (pressed || current) && GuiUtil.system7() ? 1 : 0;
            g.blit(RenderPipelines.GUI_TEXTURED, face, getX() + 3 + shift, getY() + 3 + shift, 0, 0, 16, 16, 16, 16);
        }
    }
}

package dev.ironvault.client;

import dev.ironvault.crafting.JobRequesterBlockEntity;
import dev.ironvault.crafting.JobRequesterMenu;
import dev.ironvault.packet.JobRequesterEditPayload;
import dev.ironvault.setup.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import static dev.ironvault.crafting.JobRequesterBlockEntity.*;
import static dev.ironvault.crafting.JobRequesterMenu.*;

/**
 * The Job Requester: rows of job slots, each with a tick box (and a status light) under it; the chosen job's
 * settings on the right; the Stack Upgrade slot beside the inventory. Rows a Stack Upgrade hasn't opened are
 * striped out, like the Advanced Autocrafter's.
 */
public class JobRequesterScreen extends IronvaultScreen<JobRequesterMenu> {
    private static final int W = 280;
    private static final int H = 240;
    private static final int EDITOR_X = 160;
    private static final int EDITOR_W = W - 8 - EDITOR_X;
    private static final int FIELD_X = EDITOR_X + 56;
    private static final int FIELD_W = EDITOR_W - 56;
    private static final int[] FIELD_Y = {50, 65, 80};
    /** Ticks after the last keystroke before an edit is sent. */
    private static final int TYPING_PAUSE = 8;

    private static final int LIGHT_OFF = 0xFF7A7A7A;
    private static final int LIGHT_GREEN = 0xFF3FD14A;
    private static final int LIGHT_BLUE = 0xFF4A90E2;
    private static final int LIGHT_AMBER = 0xFFE0A030;
    private static final int LIGHT_RED = 0xFFD03030;
    private static final int SELECTED = 0xFF2A5DB0;

    private final EditBox[] fields = new EditBox[3];
    private int selected;
    private int editIn = -1;
    /** Ticks after sending an edit during which the fields aren't refilled from the (not yet updated) server state. */
    private int hold;
    /** Set while the fields are filled in from the server, so that doesn't count as typing. */
    private boolean loading;
    /** The job the fields were last filled from. */
    private int shownJob = -1;

    public JobRequesterScreen(JobRequesterMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, W, H);
    }

    @Override
    protected void init() {
        super.init();
        String[] keys = {"batch", "max", "keep"};
        for (int i = 0; i < fields.length; i++) {
            EditBox box = new dev.ironvault.client.widget.FlatEditBox(font, leftPos + FIELD_X + 3, topPos + FIELD_Y[i] + 2, FIELD_W - 5, 10,
                    Component.translatable("gui.ironvault.requester." + keys[i]));
            box.setBordered(false);
            box.setTextColor(GuiUtil.fieldText());
            box.setTextShadow(!GuiUtil.system7());
            box.setMaxLength(i == 0 ? 6 : 9);
            box.setFilter(s -> s.isEmpty() || s.matches("\\d+"));
            box.setResponder(s -> {
                if (!loading) editIn = TYPING_PAUSE;
            });
            fields[i] = addRenderableWidget(box);
        }
        shownJob = -1;
    }

    // ------------------------------------------------------------------ editing

    private boolean hasTarget(int job) {
        return job >= 0 && job < menu.unlockedJobs() && !menu.target(job).isEmpty();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (selected >= menu.unlockedJobs()) select(0);
        boolean editable = hasTarget(selected);
        for (EditBox box : fields) {
            box.visible = editable;
            box.setEditable(editable);
        }
        if (editIn > 0 && --editIn == 0) sendEdit();
        if (hold > 0) hold--;
        // Show the server's values, except in a field being typed in or just sent
        JobRequesterMenu.JobView job = menu.job(selected);
        int[] values = {job.batch(), job.max(), job.keep()};
        boolean reload = shownJob != selected;
        loading = true;
        for (int i = 0; i < fields.length; i++) {
            String text = Integer.toString(values[i]);
            if ((reload || !fields[i].isFocused() && editIn < 0 && hold == 0) && !fields[i].getValue().equals(text)) fields[i].setValue(text);
        }
        loading = false;
        if (reload) {
            shownJob = selected;
            editIn = -1;
        }
    }

    private void select(int job) {
        if (job == selected) return;
        if (editIn > 0) sendEdit();
        hold = 0;
        selected = job;
        for (EditBox box : fields) box.setFocused(false);
        setFocused(null);
    }

    /** Sends the fields' values (an empty field keeps what the job had). */
    private void sendEdit() {
        editIn = -1;
        hold = 20;
        if (!hasTarget(selected)) return;
        JobRequesterMenu.JobView job = menu.job(selected);
        int[] values = {job.batch(), job.max(), job.keep()};
        for (int i = 0; i < fields.length; i++) {
            String text = fields[i].getValue();
            if (!text.isEmpty()) {
                try {
                    values[i] = Integer.parseInt(text);
                } catch (NumberFormatException e) {
                    // Too long for an int: the server clamps whatever comes in anyway
                    values[i] = Integer.MAX_VALUE;
                }
            }
        }
        ClientPacketDistributor.sendToServer(new JobRequesterEditPayload(menu.containerId, selected, values[0], values[1], values[2]));
    }

    @Override
    public void removed() {
        if (editIn > 0) sendEdit();
        super.removed();
    }

    private boolean typing() {
        for (EditBox box : fields) if (box.isFocused()) return true;
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (typing() && !event.isEscape()) {
            if (event.key() == 257 || event.key() == 335 || event.key() == 258) { // Enter, keypad Enter, Tab
                if (editIn > 0) sendEdit();
                int at = -1;
                for (int i = 0; i < fields.length; i++) if (fields[i].isFocused()) at = i;
                for (EditBox box : fields) box.setFocused(false);
                if (event.key() == 258 && at >= 0) {
                    EditBox next = fields[(at + 1) % fields.length];
                    setFocused(next);
                    next.setFocused(true);
                } else {
                    setFocused(null);
                }
                return true;
            }
            for (EditBox box : fields) if (box.isFocused()) box.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        int box = checkboxAt(event.x(), event.y());
        if (box >= 0 && event.button() == 0) {
            select(box);
            if (hasTarget(box) && menu.clickMenuButton(minecraft.player, box)) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, box);
            }
            return true;
        }
        int job = jobAt(event.x(), event.y());
        if (job >= 0) select(job);
        boolean onField = false;
        for (EditBox f : fields) if (f.visible && f.isMouseOver(event.x(), event.y())) onField = true;
        if (!onField) {
            if (editIn > 0) sendEdit();
            for (EditBox f : fields) f.setFocused(false);
        }
        return super.mouseClicked(event, doubleClick);
    }

    /** The unlocked job slot under the mouse, or -1. */
    private int jobAt(double mx, double my) {
        for (int i = 0; i < menu.unlockedJobs(); i++) {
            if (isHovering(slotX(i), slotY(i), 16, 16, mx, my)) return i;
        }
        return -1;
    }

    /** The unlocked job whose tick box is under the mouse, or -1. */
    private int checkboxAt(double mx, double my) {
        for (int i = 0; i < menu.unlockedJobs(); i++) {
            if (isHovering(slotX(i), slotY(i) + 17, 9, 9, mx, my)) return i;
        }
        return -1;
    }

    private static int slotX(int job) {
        return GRID_X + (job % COLUMNS) * 18;
    }

    private static int slotY(int job) {
        return GRID_Y + (job / COLUMNS) * ROW_H;
    }

    // ------------------------------------------------------------------ drawing

    private static int light(int status) {
        return switch (status) {
            case STATUS_CRAFTING -> LIGHT_GREEN;
            case STATUS_STOCKED -> LIGHT_BLUE;
            case STATUS_KEEPING, STATUS_BUSY -> LIGHT_AMBER;
            case STATUS_NO_PATTERN, STATUS_MISSING, STATUS_NO_MEMORY, STATUS_NO_AUTOCRAFTER, STATUS_OFFLINE -> LIGHT_RED;
            case STATUS_WAITING -> 0xFFD8D8D8;
            default -> LIGHT_OFF;
        };
    }

    /** Status text colour: the light's colour, darkened enough to read on the window. */
    private static int statusColor(int status) {
        return switch (status) {
            case STATUS_CRAFTING -> 0xFF1E8A28;
            case STATUS_STOCKED -> 0xFF2A5DB0;
            case STATUS_KEEPING, STATUS_BUSY -> 0xFFB07000;
            case STATUS_NO_PATTERN, STATUS_MISSING, STATUS_NO_MEMORY, STATUS_NO_AUTOCRAFTER, STATUS_OFFLINE -> GuiUtil.alert();
            default -> GuiUtil.hint();
        };
    }

    private static String statusKey(int status) {
        return switch (status) {
            case STATUS_WAITING -> "waiting";
            case STATUS_STOCKED -> "stocked";
            case STATUS_CRAFTING -> "crafting";
            case STATUS_NO_PATTERN -> "no_pattern";
            case STATUS_KEEPING -> "keeping";
            case STATUS_MISSING -> "missing";
            case STATUS_BUSY -> "busy";
            case STATUS_NO_MEMORY -> "no_memory";
            case STATUS_NO_AUTOCRAFTER -> "no_autocrafter";
            case STATUS_OFFLINE -> "offline";
            default -> "off";
        };
    }

    private Component statusText(int index, JobRequesterMenu.JobView job) {
        String key = "gui.ironvault.requester.status." + statusKey(job.status());
        return job.status() == STATUS_CRAFTING ? Component.translatable(key, amount(index, job.crafting())) : Component.translatable(key);
    }

    /** Whether a job keeps a fluid in stock (its amounts are in mB). */
    private boolean isFluid(int job) {
        return dev.ironvault.crafting.GhostFluid.isFluid(menu.target(job));
    }

    /** An amount of a job's item ("1,234") or fluid ("1.5 B"). */
    private String amount(int job, long n) {
        return isFluid(job) ? dev.ironvault.crafting.Resources.fluidAmount(n) : String.format("%,d", n);
    }

    /** A job's item, or its fluid. */
    private void drawTarget(GuiGraphicsExtractor g, ItemStack target, int x, int y) {
        var fluid = dev.ironvault.crafting.GhostFluid.resource(target);
        if (fluid.isEmpty()) g.item(target, x, y);
        else FluidRender.icon(g, fluid, x, y);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        extractWindow(g);
        GuiUtil.slots(g, menu, leftPos, topPos);
        int dividerColor = GuiUtil.system7() ? 0xFF888888 : 0xFF8B8B8B;
        g.fill(leftPos + EDITOR_X - 5, topPos + 18, leftPos + EDITOR_X - 4, topPos + INVENTORY_Y - 6, dividerColor);
        extractLockedRows(g);
        for (int i = 0; i < menu.unlockedJobs(); i++) extractCheckbox(g, i);
        if (selected < menu.unlockedJobs()) {
            int x = leftPos + slotX(selected);
            int y = topPos + slotY(selected);
            g.outline(x - 1, y - 1, 18, 18, SELECTED);
            g.outline(x, y, 16, 16, SELECTED);
        }
        if (hasTarget(selected)) {
            for (int y : FIELD_Y) GuiUtil.textField(g, leftPos + FIELD_X, topPos + y, FIELD_W, 13);
        }
        // A faded Stack Upgrade in its slot while it's empty
        if (!menu.slots.get(UPGRADE_SLOT).hasItem()) {
            int x = leftPos + UPGRADE_X;
            int y = topPos + UPGRADE_Y;
            g.item(new ItemStack(ModItems.STACK_UPGRADE.get()), x, y);
            g.fill(x, y, x + 16, y + 16, GuiUtil.system7() ? 0xAADDDDDD : 0xAA8B8B8B);
        }
    }

    /** A job's tick box (System 7 marks a ticked box with an X) and the status light beside it. */
    private void extractCheckbox(GuiGraphicsExtractor g, int job) {
        int x = leftPos + slotX(job) + 1;
        int y = topPos + slotY(job) + 18;
        boolean active = hasTarget(job);
        JobRequesterMenu.JobView view = menu.job(job);
        boolean s7 = GuiUtil.system7();
        int edge = active ? (s7 ? 0xFF000000 : 0xFF373737) : 0xFF999999;
        g.outline(x, y, 7, 7, edge);
        g.fill(x + 1, y + 1, x + 6, y + 6, s7 ? 0xFFFFFFFF : (active ? 0xFF8B8B8B : 0xFFA8A8A8));
        if (active && view.enabled()) {
            int mark = s7 ? 0xFF000000 : 0xFFFFFFFF;
            for (int i = 0; i < 5; i++) {
                g.fill(x + 1 + i, y + 1 + i, x + 2 + i, y + 2 + i, mark);
                g.fill(x + 5 - i, y + 1 + i, x + 6 - i, y + 2 + i, mark);
            }
        }
        if (active) {
            g.fill(x + 9, y + 2, x + 15, y + 5, 0xFF000000);
            g.fill(x + 10, y + 3, x + 14, y + 4, light(view.status()));
        }
    }

    private static final String[] PADLOCK = {
            ".###.",
            "#...#",
            "#...#",
            "#####",
            "##.##",
            "#####"};

    /** Rows a Stack Upgrade hasn't opened: striped, with any job left in them faded and padlocked. */
    private void extractLockedRows(GuiGraphicsExtractor g) {
        boolean s7 = GuiUtil.system7();
        int shade = s7 ? 0xA0DDDDDD : 0xA08B8B8B;
        int stripe = s7 ? 0x40000000 : 0x40373737;
        for (int i = menu.unlockedJobs(); i < MAX_JOBS; i++) {
            int x = leftPos + slotX(i);
            int y = topPos + slotY(i);
            GuiUtil.slot(g, x - 1, y - 1);
            ItemStack target = menu.target(i);
            if (!target.isEmpty()) drawTarget(g, target, x, y);
            g.fill(x, y, x + 16, y + 16, shade);
            for (int r = 1; r < 16; r += 2) g.fill(x, y + r, x + 16, y + r + 1, stripe);
            if (!target.isEmpty()) {
                g.fill(x + 9, y, x + 16, y + 8, 0xFFFFFFFF);
                g.outline(x + 9, y, 7, 8, 0xFF000000);
                GuiUtil.icon(g, PADLOCK, x + 10, y + 1, 5, 6, 0xFF000000);
            }
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        // No "Inventory" label: the window is as tall as it can be at the smallest screen size
        int x = EDITOR_X;
        if (!hasTarget(selected)) {
            Component hint = Component.translatable(selected < menu.unlockedJobs() ? "gui.ironvault.requester.empty" : "gui.ironvault.requester.locked");
            int y = 20;
            for (var line : font.split(hint, EDITOR_W)) {
                g.text(font, line, x, y, GuiUtil.hint(), false);
                y += font.lineHeight + 1;
            }
        } else {
            ItemStack target = menu.target(selected);
            JobRequesterMenu.JobView job = menu.job(selected);
            drawTarget(g, target, x, 18);
            GuiUtil.fittedText(g, font, target.getHoverName(), x + 20, 22, EDITOR_W - 20, GuiUtil.label());
            GuiUtil.fittedText(g, font, statusText(selected, job), x, 37, EDITOR_W, statusColor(job.status()));
            String[] keys = {"batch", "max", "keep"};
            for (int i = 0; i < keys.length; i++) {
                Component label = Component.translatable("gui.ironvault.requester." + keys[i]);
                g.text(font, label, x, FIELD_Y[i] + 3, GuiUtil.label(), false);
                // A fluid job's batch and stop level are in mB
                if (i < 2 && isFluid(selected)) g.text(font, " mB", x + font.width(label), FIELD_Y[i] + 3, GuiUtil.hint(), false);
            }
            g.text(font, Component.translatable("gui.ironvault.requester.stock", amount(selected, job.stock())), x, 97, GuiUtil.label(), false);
            int y = 110;
            if (hasShortfall(job)) {
                // What it's short of, in place of the help text
                g.text(font, shortHeader(job), x, y, statusColor(job.status()), false);
                y += font.lineHeight + 1;
                for (int i = 0; i < job.shortOf().size() && y <= INVENTORY_Y - 16; i++) {
                    boolean last = y + font.lineHeight + 1 > INVENTORY_Y - 16 && i < job.shortOf().size() - 1;
                    Component line = last ? Component.translatable("gui.ironvault.requester.short.more", job.shortOf().size() - i)
                            : shortItem(job.shortOf().get(i));
                    GuiUtil.fittedText(g, font, line, x, y, EDITOR_W, last ? GuiUtil.hint() : GuiUtil.label());
                    y += font.lineHeight + 1;
                }
            } else {
                for (var line : font.split(Component.translatable("gui.ironvault.requester.help." + statusKey(job.status()),
                        amount(selected, job.max()), String.format("%,d", job.keep())), EDITOR_W)) {
                    if (y > INVENTORY_Y - 16) break;
                    g.text(font, line, x, y, GuiUtil.hint(), false);
                    y += font.lineHeight + 1;
                }
            }
        }
        g.text(font, Component.translatable("gui.ironvault.requester.upgrades"), UPGRADE_X, UPGRADE_Y - 15, GuiUtil.label(), false);
        g.text(font, Component.translatable("gui.ironvault.requester.rows", menu.unlockedRows(), MAX_ROWS), UPGRADE_X + 22, UPGRADE_Y + 5,
                GuiUtil.hint(), false);
    }

    // ------------------------------------------------------------------ tooltips

    @Override
    protected void extractTooltip(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        super.extractTooltip(g, mouseX, mouseY);
        if (!menu.getCarried().isEmpty()) return;
        int box = checkboxAt(mouseX, mouseY);
        if (box >= 0 && hasTarget(box)) {
            JobRequesterMenu.JobView job = menu.job(box);
            List<Component> lines = new ArrayList<>(List.of(
                    Component.translatable(job.enabled() ? "gui.ironvault.requester.untick" : "gui.ironvault.requester.tick"),
                    statusText(box, job).copy().withStyle(ChatFormatting.GRAY)));
            lines.addAll(shortLines(job));
            g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
            return;
        }
        // The chosen job's status line in the editor
        if (hasTarget(selected) && isHovering(EDITOR_X, 36, EDITOR_W, 10, mouseX, mouseY)) {
            List<Component> lines = shortLines(menu.job(selected));
            if (!lines.isEmpty()) {
                g.setComponentTooltipForNextFrame(font, lines, mouseX, mouseY);
                return;
            }
        }
        for (int i = 0; i < FIELD_Y.length; i++) {
            if (hasTarget(selected) && isHovering(EDITOR_X, FIELD_Y[i], EDITOR_W, 13, mouseX, mouseY) && !fields[i].isFocused()) {
                String key = "gui.ironvault.requester." + new String[]{"batch", "max", "keep"}[i] + ".tooltip";
                g.setTooltipForNextFrame(font, font.split(Component.translatable(key), 180), mouseX, mouseY);
                return;
            }
        }
        Slot slot = hoveredSlot;
        if (slot == null || slot.hasItem()) return;
        if (slot.index < MAX_JOBS) {
            g.setComponentTooltipForNextFrame(font, List.of(Component.translatable("gui.ironvault.requester.slot"),
                    Component.translatable("gui.ironvault.requester.slot.hint").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
        } else if (slot.index == UPGRADE_SLOT) {
            g.setComponentTooltipForNextFrame(font, upgradeTooltip(List.of()), mouseX, mouseY);
        }
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = super.getTooltipFromContainerItem(stack);
        if (hoveredSlot == null) return lines;
        if (hoveredSlot.index == UPGRADE_SLOT) return upgradeTooltip(lines);
        if (hoveredSlot.index < MAX_JOBS) {
            JobRequesterMenu.JobView job = menu.job(hoveredSlot.index);
            lines = new ArrayList<>(lines.subList(0, 1));
            int index = hoveredSlot.index;
            lines.add(statusText(index, job).copy().withStyle(ChatFormatting.GRAY));
            lines.addAll(shortLines(job));
            lines.add(Component.translatable("gui.ironvault.requester.slot.levels", amount(index, job.stock()), amount(index, job.max()),
                    amount(index, job.batch())).withStyle(ChatFormatting.GRAY));
            if (job.keep() > 0) {
                lines.add(Component.translatable("gui.ironvault.requester.slot.keep", String.format("%,d", job.keep())).withStyle(ChatFormatting.GRAY));
            }
            lines.add(Component.translatable("gui.ironvault.requester.slot.clear").withStyle(ChatFormatting.DARK_GRAY));
        }
        return lines;
    }

    /**
     * What a job waiting for ingredients is short of: "Short of:" (or, when it is holding back to keep a safety
     * stock, how far each ingredient would drop below it), then one line per ingredient. Empty otherwise.
     */
    private static List<Component> shortLines(JobRequesterMenu.JobView job) {
        if (!hasShortfall(job)) return List.of();
        List<Component> lines = new ArrayList<>();
        lines.add(shortHeader(job).copy().withStyle(job.status() == STATUS_KEEPING ? ChatFormatting.GOLD : ChatFormatting.RED));
        for (dev.ironvault.packet.ResourceEntry e : job.shortOf()) {
            lines.add(Component.literal("  ").append(shortItem(e)).withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    private static boolean hasShortfall(JobRequesterMenu.JobView job) {
        return !job.shortOf().isEmpty() && (job.status() == STATUS_MISSING || job.status() == STATUS_KEEPING);
    }

    private static Component shortHeader(JobRequesterMenu.JobView job) {
        return job.status() == STATUS_KEEPING
                ? Component.translatable("gui.ironvault.requester.short.keep", String.format("%,d", job.keep()))
                : Component.translatable("gui.ironvault.requester.short");
    }

    /** "64x Raw Iron", or "2 B Lava" for a fluid. */
    private static Component shortItem(dev.ironvault.packet.ResourceEntry e) {
        String amount = dev.ironvault.crafting.Resources.isFluid(e.resource())
                ? dev.ironvault.crafting.Resources.fluidAmount(e.amount()) : String.format("%,dx", e.amount());
        return Component.literal(amount + " ").append(dev.ironvault.crafting.Resources.name(e.resource()));
    }

    private List<Component> upgradeTooltip(List<Component> itemLines) {
        List<Component> lines = new ArrayList<>(itemLines);
        if (lines.isEmpty()) lines.add(Component.translatable("gui.ironvault.requester.upgrades"));
        lines.add(Component.translatable("gui.ironvault.requester.upgrades.hint").withStyle(ChatFormatting.GRAY));
        return lines;
    }
}

package dev.ironvault.client;

import dev.ironvault.crafting.PatternData;
import dev.ironvault.crafting.Resources;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.resource.Resource;

/**
 * The picture a pattern's tooltip shows while Shift is held: what goes in, an arrow, and what comes out, as
 * icons with amounts. A crafting pattern shows its 3x3 grid; a processing pattern its inputs (items, then
 * fluids) in rows of up to {@value #INPUT_COLUMNS}.
 */
public final class PatternTooltip implements ClientTooltipComponent {
    /** The tooltip's data: the pattern to draw. */
    public record Data(PatternData pattern) implements TooltipComponent {
    }

    private static final int CELL = 18;
    private static final int INPUT_COLUMNS = 5;
    private static final int OUTPUT_COLUMNS = 3;
    private static final int ARROW_W = 16;
    private static final int CELL_COLOR = 0x30FFFFFF;
    private static final int ARROW_COLOR = 0xFFAAAAAA;

    /** One cell: an item or fluid and how much (0 for an empty crafting-grid cell). */
    private record Entry(Resource resource, long amount) {
    }

    private final List<Entry> inputs = new ArrayList<>();
    private final List<Entry> outputs = new ArrayList<>();
    private final int inputColumns;

    public PatternTooltip(Data data) {
        PatternData pattern = data.pattern();
        if (pattern.processing()) {
            pattern.ingredients().forEach((r, a) -> inputs.add(new Entry(r, a)));
            inputColumns = Math.min(INPUT_COLUMNS, Math.max(1, inputs.size()));
        } else {
            // The grid as encoded, blanks included, so the shape reads at a glance
            for (ItemStack stack : pattern.inputs()) {
                inputs.add(stack.isEmpty() ? new Entry(null, 0) : new Entry(ItemResource.of(stack), stack.getCount()));
            }
            inputColumns = 3;
        }
        for (Map.Entry<Resource, Long> e : pattern.results().entrySet()) outputs.add(new Entry(e.getKey(), e.getValue()));
    }

    private int inputRows() {
        return Math.max(1, (inputs.size() + inputColumns - 1) / inputColumns);
    }

    private int outputColumns() {
        return Math.min(OUTPUT_COLUMNS, Math.max(1, outputs.size()));
    }

    private int outputRows() {
        return Math.max(1, (outputs.size() + OUTPUT_COLUMNS - 1) / OUTPUT_COLUMNS);
    }

    @Override
    public int getHeight(Font font) {
        return Math.max(inputRows(), outputRows()) * CELL + 4;
    }

    @Override
    public int getWidth(Font font) {
        return (inputColumns + outputColumns()) * CELL + ARROW_W + 4;
    }

    @Override
    public void extractImage(Font font, int x, int y, int w, int h, GuiGraphicsExtractor g) {
        int top = y + 2;
        int rows = Math.max(inputRows(), outputRows());
        int inTop = top + (rows - inputRows()) * CELL / 2;
        for (int i = 0; i < inputs.size(); i++) {
            cell(g, font, inputs.get(i), x + (i % inputColumns) * CELL, inTop + (i / inputColumns) * CELL);
        }
        // Arrow, centred between the two blocks
        int ax = x + inputColumns * CELL + 2;
        int ay = top + rows * CELL / 2 - 1;
        g.fill(ax + 1, ay, ax + ARROW_W - 4, ay + 2, ARROW_COLOR);
        for (int i = 0; i < 4; i++) g.fill(ax + ARROW_W - 6 + i, ay - 3 + i, ax + ARROW_W - 5 + i, ay + 5 - i, ARROW_COLOR);
        int outLeft = ax + ARROW_W;
        int outTop = top + (rows - outputRows()) * CELL / 2;
        for (int i = 0; i < outputs.size(); i++) {
            cell(g, font, outputs.get(i), outLeft + (i % OUTPUT_COLUMNS) * CELL, outTop + (i / OUTPUT_COLUMNS) * CELL);
        }
    }

    private static void cell(GuiGraphicsExtractor g, Font font, Entry e, int x, int y) {
        g.fill(x, y, x + CELL - 1, y + CELL - 1, CELL_COLOR);
        if (e.resource() == null) return;
        if (e.resource() instanceof FluidResource fluid) {
            FluidRender.icon(g, fluid, x, y);
            GuiUtil.smallCount(g, font, FluidRender.shortAmount(e.amount()), x, y);
            return;
        }
        ItemStack icon = Resources.icon(e.resource());
        g.item(icon, x, y);
        if (e.amount() > 1) g.itemDecorations(font, icon, x, y, GuiUtil.formatCount(e.amount()));
    }
}

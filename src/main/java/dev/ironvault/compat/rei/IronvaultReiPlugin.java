package dev.ironvault.compat.rei;

import dev.architectury.event.CompoundEventResult;
import dev.ironvault.client.GhostTargets;
import dev.ironvault.client.GridScreen;
import dev.ironvault.client.IronvaultScreen;
import dev.ironvault.client.SearchSync;
import dev.ironvault.setup.ModItems;
import java.util.List;
import java.util.stream.Stream;
import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.REIRuntime;
import me.shedaniel.rei.api.client.entry.filtering.base.BasicFilteringRule;
import me.shedaniel.rei.api.client.gui.drag.DraggableStack;
import me.shedaniel.rei.api.client.gui.drag.DraggableStackVisitor;
import me.shedaniel.rei.api.client.gui.drag.DraggedAcceptorResult;
import me.shedaniel.rei.api.client.gui.drag.DraggingContext;
import me.shedaniel.rei.api.client.gui.widgets.TextField;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.screen.ExclusionZones;
import me.shedaniel.rei.api.client.registry.screen.ScreenRegistry;
import me.shedaniel.rei.api.client.registry.transfer.TransferHandlerRegistry;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.util.EntryStacks;
import me.shedaniel.rei.forge.REIPluginClient;
import me.shedaniel.rei.plugin.common.BuiltinPlugin;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Optional REI support, loaded only when REI is installed. It matches the JEI support:
 * <ul>
 *     <li>REI's "+" button fills the Crafting Terminal grid from the network, and fills the Pattern
 *     Encoding Terminal from any recipe.</li>
 *     <li>Recipe lookup works on items and fluids in a Terminal's grid.</li>
 *     <li>Items and fluids can be dragged from REI into filter and target slots.</li>
 *     <li>REI's panels keep clear of tabs and side panels, and the terminal can sync its search with REI's.</li>
 * </ul>
 */
@REIPluginClient
public class IronvaultReiPlugin implements REIClientPlugin {
    @Override
    public String getPluginProviderName() {
        return "Iron Vault";
    }

    @Override
    public void registerCategories(CategoryRegistry registry) {
        registry.addWorkstations(BuiltinPlugin.CRAFTING, EntryStacks.of(ModItems.CRAFTING_TERMINAL.get()),
                EntryStacks.of(ModItems.WIRELESS_CRAFTING_TERMINAL.get()), EntryStacks.of(ModItems.PATTERN_TERMINAL.get()),
                EntryStacks.of(ModItems.UNIVERSAL_TERMINAL.get()));
    }

    @Override
    public void registerBasicEntryFiltering(BasicFilteringRule<?> rule) {
        // The fluid marker only lives in the pattern encoder's grid
        rule.hide(() -> List.<EntryStack<?>>of(EntryStacks.of(ModItems.FLUID_GHOST.get())));
    }

    @Override
    public void registerTransferHandlers(TransferHandlerRegistry registry) {
        registry.register(new ReiTransferHandlers.CraftingTerminal());
        registry.register(new ReiTransferHandlers.PatternTerminal());
    }

    @Override
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void registerExclusionZones(ExclusionZones zones) {
        zones.register((Class) IronvaultScreen.class, screen -> rectangles(((IronvaultScreen<?>) screen).getExtraAreas()));
    }

    @Override
    public void registerScreens(ScreenRegistry registry) {
        registry.registerFocusedStack((screen, point) -> {
            if (screen instanceof GridScreen<?> grid) {
                FluidStack fluid = grid.getFluidUnderMouse(point.x, point.y);
                if (fluid != null) return CompoundEventResult.interruptTrue(ReiStacks.entry(fluid));
                ItemStack stack = grid.getStackUnderMouse(point.x, point.y);
                if (stack != null) return CompoundEventResult.interruptTrue(EntryStacks.of(stack));
            }
            return CompoundEventResult.pass();
        });
        registry.registerDraggableStackVisitor(new GhostVisitor());
        SearchSync.setBridge(new SearchSync.Bridge() {
            @Override
            public String get() {
                TextField field = REIRuntime.getInstance().getSearchTextField();
                return field == null ? "" : field.getText();
            }

            @Override
            public void set(String text) {
                TextField field = REIRuntime.getInstance().getSearchTextField();
                if (field != null) field.setText(text);
            }
        });
    }

    private static List<Rectangle> rectangles(List<Rect2i> areas) {
        return areas.stream().map(IronvaultReiPlugin::rectangle).toList();
    }

    private static Rectangle rectangle(Rect2i r) {
        return new Rectangle(r.getX(), r.getY(), r.getWidth(), r.getHeight());
    }

    /** Drag an item or fluid from REI onto a filter or target slot to set it; see {@link GhostTargets} for where. */
    private static final class GhostVisitor implements DraggableStackVisitor<Screen> {
        @Override
        public <R extends Screen> boolean isHandingScreen(R screen) {
            return screen instanceof IronvaultScreen<?>;
        }

        @Override
        public DraggedAcceptorResult acceptDraggedStack(DraggingContext<Screen> context, DraggableStack stack) {
            Point at = context.getCurrentPosition();
            if (at == null) return DraggedAcceptorResult.PASS;
            for (GhostTargets.Target t : targets(context.getScreen(), stack.getStack())) {
                if (t.area().contains(at.x, at.y)) {
                    t.accept().run();
                    return DraggedAcceptorResult.CONSUMED;
                }
            }
            return DraggedAcceptorResult.PASS;
        }

        @Override
        public Stream<BoundsProvider> getDraggableAcceptingBounds(DraggingContext<Screen> context, DraggableStack stack) {
            return targets(context.getScreen(), stack.getStack()).stream()
                    .map(t -> BoundsProvider.ofRectangle(rectangle(t.area())));
        }

        private static List<GhostTargets.Target> targets(Screen screen, EntryStack<?> entry) {
            return GhostTargets.of(screen, ReiStacks.item(entry), ReiStacks.fluid(entry));
        }
    }
}

package dev.ironvault.crafting;

import dev.ironvault.setup.ModComponents;
import dev.ironvault.setup.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * What a Pattern Encoding Terminal holds: the ghost input grid and outputs (which only record what to
 * encode, never real items), the Blank Pattern slot, the encoded pattern slot and the mode. Kept by the
 * terminal block or part, so it is still there next time.
 */
public class PatternEncoder {
    public static final int BLANK = 0;
    public static final int ENCODED = 1;
    /** Largest amount a processing slot can ask for. */
    public static final int MAX_AMOUNT = 99;

    private final Runnable onChange;
    public final Ghosts inputs = new Ghosts(PatternData.INPUTS);
    public final Ghosts outputs = new Ghosts(PatternData.OUTPUTS);
    public final SimpleContainer patterns = new SimpleContainer(2) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return slot == BLANK ? stack.is(ModItems.BLANK_PATTERN.get()) : stack.is(ModItems.ENCODED_PATTERN.get());
        }

        @Override
        public void setChanged() {
            super.setChanged();
            onChange.run();
        }
    };
    private boolean processing;

    public PatternEncoder(Runnable onChange) {
        this.onChange = onChange;
    }

    /** A container of ghost stacks: up to {@link #MAX_AMOUNT} of an item, whatever its stack size. */
    public class Ghosts extends SimpleContainer {
        Ghosts(int size) {
            super(size);
        }

        @Override
        public int getMaxStackSize() {
            return MAX_AMOUNT;
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            return MAX_AMOUNT;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            onChange.run();
        }
    }

    public boolean isProcessing() {
        return processing;
    }

    /** Switches mode. Crafting grids use one of each item, so amounts drop back to 1. */
    public void setProcessing(boolean processing) {
        if (this.processing == processing) return;
        this.processing = processing;
        if (!processing) {
            for (int i = 0; i < inputs.getContainerSize(); i++) {
                ItemStack s = inputs.getItem(i);
                if (s.getCount() > 1) inputs.setItem(i, s.copyWithCount(1));
            }
        }
        onChange.run();
    }

    public void clear() {
        inputs.clearContent();
        outputs.clearContent();
        onChange.run();
    }

    /** Recomputes the crafting result (crafting mode only, server side). */
    public void refresh(ServerLevel level) {
        if (processing) return;
        ItemStack result = ItemStack.EMPTY;
        List<ItemStack> grid = new ArrayList<>();
        for (int i = 0; i < inputs.getContainerSize(); i++) grid.add(inputs.getItem(i).copyWithCount(Math.min(1, inputs.getItem(i).getCount())));
        CraftingInput input = CraftingInput.of(3, 3, grid);
        Optional<RecipeHolder<CraftingRecipe>> recipe = level.getServer().getRecipeManager()
                .getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, level);
        if (recipe.isPresent()) result = recipe.get().value().assemble(input);
        if (!ItemStack.matches(result, outputs.getItem(0))) outputs.setItem(0, result);
    }

    /** The pattern the grid describes, or null if it is not a complete pattern. */
    public @Nullable PatternData pattern() {
        List<ItemStack> in = new ArrayList<>();
        boolean any = false;
        for (int i = 0; i < inputs.getContainerSize(); i++) {
            ItemStack s = inputs.getItem(i);
            in.add(s.copy());
            any |= !s.isEmpty();
        }
        if (!any) return null;
        if (!processing) {
            ItemStack result = outputs.getItem(0);
            return result.isEmpty() ? null : new PatternData(in, result);
        }
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < outputs.getContainerSize(); i++) out.add(outputs.getItem(i).copy());
        if (out.stream().allMatch(ItemStack::isEmpty)) return null;
        return PatternData.processing(in, out);
    }

    /**
     * Writes the grid onto a pattern: rewrites the pattern in the encoded slot if there is one, or uses up a
     * Blank Pattern. Returns whether a pattern was written.
     */
    public boolean encode(ServerLevel level) {
        refresh(level);
        PatternData data = pattern();
        if (data == null) return false;
        ItemStack encoded = patterns.getItem(ENCODED);
        if (encoded.isEmpty()) {
            ItemStack blank = patterns.getItem(BLANK);
            if (blank.isEmpty()) return false;
            blank.shrink(1);
            encoded = new ItemStack(ModItems.ENCODED_PATTERN.get());
        } else {
            encoded = encoded.copy();
        }
        encoded.set(ModComponents.PATTERN.get(), data);
        patterns.setItem(ENCODED, encoded);
        patterns.setChanged();
        return true;
    }

    /** Copies an encoded pattern back into the grid, so it can be changed and encoded again. */
    public void load(PatternData data) {
        processing = data.processing();
        for (int i = 0; i < inputs.getContainerSize(); i++) inputs.setItem(i, data.inputs().get(i).copy());
        List<ItemStack> outs = data.outputs();
        for (int i = 0; i < outputs.getContainerSize(); i++) outputs.setItem(i, i < outs.size() ? outs.get(i).copy() : ItemStack.EMPTY);
        onChange.run();
    }

    /** The real items inside (the patterns); the ghost stacks are never dropped. */
    public List<ItemStack> drops() {
        List<ItemStack> list = new ArrayList<>();
        for (int i = 0; i < patterns.getContainerSize(); i++) if (!patterns.getItem(i).isEmpty()) list.add(patterns.getItem(i).copy());
        return list;
    }

    public void save(ValueOutput output) {
        output.putBoolean("processing", processing);
        ContainerHelper.saveAllItems(output.child("inputs"), inputs.getItems());
        ContainerHelper.saveAllItems(output.child("outputs"), outputs.getItems());
        ContainerHelper.saveAllItems(output.child("patterns"), patterns.getItems());
    }

    public void load(ValueInput input) {
        processing = input.getBooleanOr("processing", false);
        inputs.getItems().clear();
        outputs.getItems().clear();
        patterns.getItems().clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("inputs"), inputs.getItems());
        ContainerHelper.loadAllItems(input.childOrEmpty("outputs"), outputs.getItems());
        ContainerHelper.loadAllItems(input.childOrEmpty("patterns"), patterns.getItems());
    }
}

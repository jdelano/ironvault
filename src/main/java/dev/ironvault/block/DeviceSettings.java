package dev.ironvault.block;

import dev.ironvault.setup.ModComponents;
import java.util.function.Consumer;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * A device's settings carried on its item when it's broken ({@link ModComponents#DEVICE_SETTINGS}), and put back when
 * it's placed. A device writes only what differs from new, so one left as it came keeps nothing and still stacks.
 */
public final class DeviceSettings {
    private DeviceSettings() {
    }

    /** The settings {@code write} saves, or null for none. */
    public static @Nullable CustomData of(HolderLookup.Provider registries, Consumer<ValueOutput> write) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        write.accept(output);
        CompoundTag tag = output.buildResult();
        return tag.isEmpty() ? null : CustomData.of(tag);
    }

    public static void collect(DataComponentMap.Builder components, HolderLookup.Provider registries, Consumer<ValueOutput> write) {
        CustomData data = of(registries, write);
        if (data != null) components.set(ModComponents.DEVICE_SETTINGS.get(), data);
    }

    public static void put(ItemStack stack, HolderLookup.Provider registries, Consumer<ValueOutput> write) {
        CustomData data = of(registries, write);
        if (data != null) stack.set(ModComponents.DEVICE_SETTINGS.get(), data);
    }

    /** Reads the settings an item carries, if it carries any. */
    public static void apply(@Nullable CustomData data, HolderLookup.Provider registries, Consumer<ValueInput> read) {
        if (data == null) return;
        read.accept(TagValueInput.create(ProblemReporter.DISCARDING, registries, data.copyTag()));
    }

    public static void apply(DataComponentGetter components, HolderLookup.Provider registries, Consumer<ValueInput> read) {
        apply(components.get(ModComponents.DEVICE_SETTINGS.get()), registries, read);
    }
}

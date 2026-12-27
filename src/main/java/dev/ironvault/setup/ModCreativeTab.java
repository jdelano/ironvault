package dev.ironvault.setup;

import dev.ironvault.Ironvault;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTab {
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Ironvault.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.ironvault"))
            .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
            .icon(() -> ModItems.TERMINAL.get().getDefaultInstance())
            .displayItems((params, out) -> {
                ModItems.ITEMS.getEntries().forEach(e -> {
                    if (e.get() == ModItems.FACADE.get() || e.get() == ModItems.ENCODED_PATTERN.get()
                            || e.get() == ModItems.FLUID_GHOST.get() || e.get() == ModItems.CHEMICAL_GHOST.get()) return;
                    // Chemical disks are only listed with Mekanism there to fill them
                    boolean chemical = e.get() instanceof dev.ironvault.item.ChemicalDiskItem || e.get() == ModItems.CHEMICAL_DISK_HOUSING.get();
                    if (!chemical || dev.ironvault.storage.Chemicals.available()) out.accept(e.get());
                });
                for (net.minecraft.world.level.block.Block b : new net.minecraft.world.level.block.Block[]{
                        net.minecraft.world.level.block.Blocks.STONE, net.minecraft.world.level.block.Blocks.STONE_BRICKS,
                        net.minecraft.world.level.block.Blocks.OAK_PLANKS, net.minecraft.world.level.block.Blocks.SMOOTH_STONE,
                        net.minecraft.world.level.block.Blocks.DEEPSLATE_TILES, net.minecraft.world.level.block.Blocks.WHITE_CONCRETE}) {
                    out.accept(dev.ironvault.bus.FacadeItem.create(b.defaultBlockState()));
                }
            })
            .build());

    private ModCreativeTab() {
    }
}

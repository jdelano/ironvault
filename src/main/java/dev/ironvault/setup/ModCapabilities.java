package dev.ironvault.setup;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;

public final class ModCapabilities {
    private ModCapabilities() {
    }

    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlockEntities.POWER_CELL.get(), (be, side) -> be.getEnergyHandler());
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlockEntities.COAL_GENERATOR.get(), (be, side) -> be.getEnergyHandler());
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlockEntities.SOLAR_PANEL.get(), (be, side) -> be.getEnergyHandler());
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlockEntities.POTATO_BATTERY.get(), (be, side) -> be.getEnergyHandler());
        // Interfaces: pipes put anything into the network, and take out what each keeps ready.
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.INTERFACE.get(), (be, side) -> be.logic().itemHandler());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.INTERFACE.get(), (be, side) -> be.logic().fluidHandler());
        // Generators beside a cable (on a side with no part) charge the network's Power Cells through it.
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlockEntities.CABLE_BUS.get(),
                (be, side) -> side != null && be.getPart(side) != null ? null : new dev.ironvault.power.NetworkEnergyInput(be.getLevel(), be.getBlockPos()));
        // Lets hoppers and pipes feed fuel into the Coal Generator.
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.COAL_GENERATOR.get(), (be, side) -> VanillaContainerWrapper.of(be.getFuel()));
        // Machines and hoppers hand finished items back through the Pattern Provider.
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.PATTERN_PROVIDER.get(), (be, side) -> be.logic().itemHandler());
        // ...and through a Pattern Provider part, on the side it is mounted on.
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.CABLE_BUS.get(),
                (be, side) -> side != null && be.getPart(side) instanceof dev.ironvault.bus.PatternProviderPart p ? p.logic().itemHandler() : null);
        // Fluid results come back the same way.
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.PATTERN_PROVIDER.get(), (be, side) -> be.logic().fluidHandler());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.CABLE_BUS.get(),
                (be, side) -> side != null && be.getPart(side) instanceof dev.ironvault.bus.PatternProviderPart p ? p.logic().fluidHandler() : null);
    }
}

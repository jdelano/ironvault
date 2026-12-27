package dev.ironvault.setup;

import dev.ironvault.bus.InterfacePart;
import dev.ironvault.bus.PatternProviderPart;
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
        // The Disk Workbench as an IO Port: disks into the top slot, finished ones out of the second
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.DISK_WORKBENCH.get(), (be, side) -> be.pipes());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.INTERFACE.get(), (be, side) -> be.logic().fluidHandler());
        // Generators beside a cable (on a side with no part) charge the network's Power Cells through it.
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlockEntities.CABLE_BUS.get(),
                (be, side) -> side != null && be.getPart(side) != null ? null : new dev.ironvault.power.NetworkEnergyInput(be.getLevel(), be.getBlockPos()));
        // Lets hoppers and pipes feed fuel into the Coal Generator.
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.COAL_GENERATOR.get(), (be, side) -> VanillaContainerWrapper.of(be.getFuel()));
        // Machines and hoppers hand finished items back through the Pattern Provider.
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.PATTERN_PROVIDER.get(), (be, side) -> be.logic().itemHandler());
        // An Autocrafter working on its own: pipes put ingredients in and take results out
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.AUTOCRAFTER.get(), (be, side) -> be.standalone().pipes());
        event.registerBlockEntity(Capabilities.Energy.BLOCK, ModBlockEntities.AUTOCRAFTER.get(), (be, side) -> be.standaloneEnergy());
        // ...and through a Pattern Provider part, on the side it is mounted on. Slim Interfaces work through their
        // face the same way.
        event.registerBlockEntity(Capabilities.Item.BLOCK, ModBlockEntities.CABLE_BUS.get(), (be, side) -> side == null ? null : switch (be.getPart(side)) {
            case PatternProviderPart p -> p.logic().itemHandler();
            case InterfacePart i -> i.logic().itemHandler();
            case null, default -> null;
        });
        // Fluid results come back the same way.
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.PATTERN_PROVIDER.get(), (be, side) -> be.logic().fluidHandler());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, ModBlockEntities.CABLE_BUS.get(), (be, side) -> side == null ? null : switch (be.getPart(side)) {
            case PatternProviderPart p -> p.logic().fluidHandler();
            case InterfacePart i -> i.logic().fluidHandler();
            case null, default -> null;
        });
    }
}

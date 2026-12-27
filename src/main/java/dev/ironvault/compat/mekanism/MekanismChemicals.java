package dev.ironvault.compat.mekanism;

import dev.ironvault.storage.ChemicalHandler;
import dev.ironvault.storage.ChemicalResource;
import dev.ironvault.storage.Chemicals;
import mekanism.api.Action;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.ItemCapability;
import org.jspecify.annotations.Nullable;

/**
 * The Mekanism side of {@link Chemicals}: only loaded with Mekanism installed. It uses Mekanism's API package and
 * looks its chemical capability up by name, so nothing here reaches into Mekanism's internals.
 */
public final class MekanismChemicals implements Chemicals.Bridge {
    private static final Identifier CAPABILITY = Identifier.fromNamespaceAndPath("mekanism", "chemical_handler");
    public static final BlockCapability<IChemicalHandler, @Nullable Direction> BLOCK = BlockCapability.createSided(CAPABILITY, IChemicalHandler.class);
    public static final ItemCapability<IChemicalHandler, @Nullable Void> ITEM = ItemCapability.createVoid(CAPABILITY, IChemicalHandler.class);

    private MekanismChemicals() {
    }

    public static void install() {
        Chemicals.install(new MekanismChemicals());
    }

    /** Mekanism's pipes and machines see Iron Vault's chemical faces: Interfaces (block and slim) and Pattern Providers. */
    public static void registerCapabilities(net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(BLOCK, dev.ironvault.setup.ModBlockEntities.INTERFACE.get(), (be, side) -> new Exposed(be.logic().chemicalHandler()));
        event.registerBlockEntity(BLOCK, dev.ironvault.setup.ModBlockEntities.CABLE_BUS.get(), (be, side) -> side == null ? null
                : switch (be.getPart(side)) {
                    case dev.ironvault.bus.InterfacePart i -> new Exposed(i.logic().chemicalHandler());
                    case dev.ironvault.bus.PatternProviderPart p -> new Exposed(p.logic().chemicalHandler());
                    case null, default -> null;
                });
        event.registerBlockEntity(BLOCK, dev.ironvault.setup.ModBlockEntities.PATTERN_PROVIDER.get(), (be, side) -> new Exposed(be.logic().chemicalHandler()));
    }

    /** One of Iron Vault's chemical faces as Mekanism's handler. Tank indexes only matter for taking out. */
    record Exposed(ChemicalHandler handler) implements IChemicalHandler {
        @Override
        public int getChemicalTanks() {
            return Math.max(1, handler.tanks());
        }

        @Override
        public ChemicalStack getChemicalInTank(int tank) {
            return tank < handler.tanks() ? stack(handler.resource(tank), handler.amount(tank)) : ChemicalStack.EMPTY;
        }

        @Override
        public void setChemicalInTank(int tank, ChemicalStack stack) {
            // Contents only change through insert and extract
        }

        @Override
        public long getChemicalTankCapacity(int tank) {
            return Long.MAX_VALUE;
        }

        @Override
        public boolean isValid(int tank, ChemicalStack stack) {
            return true;
        }

        @Override
        public ChemicalStack insertChemical(int tank, ChemicalStack stack, Action action) {
            if (stack.isEmpty()) return stack;
            long done = handler.insert(MekanismChemicals.resource(stack), stack.getAmount(), action.simulate());
            return done >= stack.getAmount() ? ChemicalStack.EMPTY : stack.copyWithAmount(stack.getAmount() - done);
        }

        @Override
        public ChemicalStack extractChemical(int tank, long amount, Action action) {
            if (tank >= handler.tanks() || amount <= 0) return ChemicalStack.EMPTY;
            ChemicalResource chemical = handler.resource(tank);
            if (chemical.isEmpty()) return ChemicalStack.EMPTY;
            return stack(chemical, handler.extract(chemical, Math.min(amount, handler.amount(tank)), action.simulate()));
        }
    }

    public static Chemical chemical(ChemicalResource resource) {
        return MekanismAPI.CHEMICAL_REGISTRY.getValue(resource.id());
    }

    public static ChemicalResource resource(ChemicalStack stack) {
        if (stack.isEmpty()) return ChemicalResource.EMPTY;
        return stack.getChemicalHolder().unwrapKey().map(k -> ChemicalResource.of(k.identifier())).orElse(ChemicalResource.EMPTY);
    }

    public static ChemicalStack stack(ChemicalResource resource, long amount) {
        if (resource.isEmpty() || amount <= 0) return ChemicalStack.EMPTY;
        return MekanismAPI.CHEMICAL_REGISTRY.get(resource.id()).map(h -> new ChemicalStack(h, amount)).orElse(ChemicalStack.EMPTY);
    }

    @Override
    public Component name(ChemicalResource chemical) {
        return MekanismAPI.CHEMICAL_REGISTRY.get(chemical.id()).map(h -> h.value().getTextComponent())
                .orElseGet(() -> Component.literal(chemical.id().toString()));
    }

    @Override
    public boolean inTag(ChemicalResource chemical, Identifier tag) {
        TagKey<Chemical> key = TagKey.create(MekanismAPI.CHEMICAL_REGISTRY_NAME, tag);
        return MekanismAPI.CHEMICAL_REGISTRY.get(chemical.id()).map(h -> h.is(key)).orElse(false);
    }

    @Override
    public @Nullable ChemicalHandler block(Level level, BlockPos pos, @Nullable Direction side) {
        IChemicalHandler handler = level.getCapability(BLOCK, pos, side);
        return handler == null ? null : new Wrapped(handler);
    }

    @Override
    public @Nullable ChemicalHandler item(ItemStack stack) {
        IChemicalHandler handler = stack.getCapability(ITEM);
        return handler == null ? null : new Wrapped(handler);
    }

    @Override
    public ItemStack marker(Object ingredient) {
        if (!(ingredient instanceof ChemicalStack stack) || stack.isEmpty()) return ItemStack.EMPTY;
        return dev.ironvault.crafting.GhostChemical.stack(resource(stack), (int) Math.min(stack.getAmount(), dev.ironvault.crafting.GhostFluid.MAX_AMOUNT));
    }

    /** A Mekanism chemical handler seen as Iron Vault's. */
    record Wrapped(IChemicalHandler handler) implements ChemicalHandler {
        @Override
        public int tanks() {
            return handler.getChemicalTanks();
        }

        @Override
        public ChemicalResource resource(int tank) {
            return MekanismChemicals.resource(handler.getChemicalInTank(tank));
        }

        @Override
        public long amount(int tank) {
            return handler.getChemicalInTank(tank).getAmount();
        }

        @Override
        public long insert(ChemicalResource chemical, long amount, boolean simulate) {
            ChemicalStack offer = stack(chemical, amount);
            if (offer.isEmpty()) return 0;
            ChemicalStack left = handler.insertChemical(offer, Action.get(!simulate));
            return amount - left.getAmount();
        }

        @Override
        public long extract(ChemicalResource chemical, long amount, boolean simulate) {
            ChemicalStack want = stack(chemical, amount);
            if (want.isEmpty()) return 0;
            ChemicalStack got = handler.extractChemical(want, Action.get(!simulate));
            return got.isEmpty() || !MekanismChemicals.resource(got).equals(chemical) ? 0 : got.getAmount();
        }
    }
}

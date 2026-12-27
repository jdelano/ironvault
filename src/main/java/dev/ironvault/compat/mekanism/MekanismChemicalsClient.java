package dev.ironvault.compat.mekanism;

import dev.ironvault.client.ChemicalRender;
import dev.ironvault.storage.ChemicalResource;
import net.minecraft.resources.Identifier;

/** How chemicals look, from Mekanism: only loaded on the client with Mekanism installed. */
public final class MekanismChemicalsClient implements ChemicalRender.Look {
    private MekanismChemicalsClient() {
    }

    public static void install() {
        ChemicalRender.install(new MekanismChemicalsClient());
    }

    @Override
    public Identifier icon(ChemicalResource chemical) {
        return MekanismChemicals.chemical(chemical).getIcon();
    }

    @Override
    public int tint(ChemicalResource chemical) {
        return MekanismChemicals.chemical(chemical).getTint() & 0xFFFFFF;
    }
}

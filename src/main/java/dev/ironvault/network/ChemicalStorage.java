package dev.ironvault.network;

import dev.ironvault.storage.ChemicalResource;

/** A single source of Mekanism chemicals inside a network (a chemical disk, a tank behind a Storage Bus). Millibuckets. */
public interface ChemicalStorage extends ResourceStorage<ChemicalResource> {
}

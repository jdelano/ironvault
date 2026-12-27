package dev.ironvault.storage;

/**
 * Chemical tanks seen from Iron Vault: a Mekanism block's or item's chemical handler (through {@link Chemicals}), or one
 * Iron Vault offers to Mekanism's pipes. Amounts are in millibuckets.
 */
public interface ChemicalHandler {
    int tanks();

    ChemicalResource resource(int tank);

    long amount(int tank);

    /** @return how much went in (or would). */
    long insert(ChemicalResource chemical, long amount, boolean simulate);

    /** @return how much came out (or would). */
    long extract(ChemicalResource chemical, long amount, boolean simulate);

    /** Takes whatever is in the first tank holding something, up to {@code amount}. */
    default ChemicalResource firstStored() {
        for (int i = 0; i < tanks(); i++) {
            if (!resource(i).isEmpty() && amount(i) > 0) return resource(i);
        }
        return ChemicalResource.EMPTY;
    }
}

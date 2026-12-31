package dev.ironvault.storage;

/**
 * Storage disk tiers. Item disks count capacity in items and hold a limited number of item types.
 * Fluid disks of the same tier hold one bucket for every item an item disk holds, and fewer types.
 */
public enum DiskTier {
    COPPER("copper", 1_024, 32, 8),
    IRON("iron", 4_096, 64, 16),
    GOLD("gold", 16_384, 64, 16),
    DIAMOND("diamond", 65_536, 128, 32),
    NETHERITE("netherite", 262_144, 256, 64),
    /** End game: a million items. The chip takes a Nether Star, End Crystals and three Netherite chips. */
    STELLAR("stellar", 1_048_576, 512, 128),
    /** Past the end game: three Stellar chips, Shulker Shells and an Echo Shard. */
    GALACTIC("galactic", 4_194_304, 1_024, 256),
    /** Three Galactic chips, Dragon's Breath and a Heavy Core. */
    COSMIC("cosmic", 16_777_216, 2_048, 512),
    /** Three Cosmic chips round a Nether Star, with Netherite Ingots. */
    QUANTUM("quantum", 67_108_864, 4_096, 1_024),
    /** The largest disk: three Quantum chips round a Heavy Core, with Nether Stars. */
    SINGULARITY("singularity", 268_435_456, 8_192, 2_048);

    /** Millibuckets in a bucket. */
    public static final long BUCKET = 1_000;

    private final String name;
    private final long capacity;
    private final int maxTypes;
    private final int fluidTypes;

    DiskTier(String name, long capacity, int maxTypes, int fluidTypes) {
        this.name = name;
        this.capacity = capacity;
        this.maxTypes = maxTypes;
        this.fluidTypes = fluidTypes;
    }

    public String getSerializedName() {
        return name;
    }

    /** FE an FE disk of this tier holds: 1M for copper, four times as much each tier up, to 262G for singularity. */
    public long energyCapacity() {
        return 1_000_000L << (2 * ordinal());
    }

    public long capacity() {
        return capacity;
    }

    public int maxTypes() {
        return maxTypes;
    }

    /** Fluid disk capacity in millibuckets. */
    public long fluidCapacity() {
        return capacity * BUCKET;
    }

    public int fluidTypes() {
        return fluidTypes;
    }
}

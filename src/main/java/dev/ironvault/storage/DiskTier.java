package dev.ironvault.storage;

/** Storage disk tiers. Capacity is counted in items; each disk also holds a limited number of item types. */
public enum DiskTier {
    COPPER("copper", 1_024, 32),
    IRON("iron", 4_096, 64),
    GOLD("gold", 16_384, 64),
    DIAMOND("diamond", 65_536, 128),
    NETHERITE("netherite", 262_144, 256);

    private final String name;
    private final long capacity;
    private final int maxTypes;

    DiskTier(String name, long capacity, int maxTypes) {
        this.name = name;
        this.capacity = capacity;
        this.maxTypes = maxTypes;
    }

    public String getSerializedName() {
        return name;
    }

    public long capacity() {
        return capacity;
    }

    public int maxTypes() {
        return maxTypes;
    }
}

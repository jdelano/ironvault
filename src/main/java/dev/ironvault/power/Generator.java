package dev.ironvault.power;

import net.minecraft.core.Direction;

/**
 * A block that makes energy: a cable next to it reaches out to it (and takes its power to the network's
 * Power Cells), just as it reaches out to network devices.
 */
public interface Generator {
    /**
     * Whether a cable on the {@code side} of this generator draws an arm to it. A low block (a Solar Panel) only
     * meets a cable's arm from below; beside it the arm would hang in the air over it. Power flows either way.
     */
    default boolean cableReaches(Direction side) {
        return true;
    }
}

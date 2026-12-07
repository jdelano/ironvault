package dev.ironvault.power;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandlerUtil;
import org.jspecify.annotations.Nullable;

public final class EnergyUtil {
    private EnergyUtil() {
    }

    /** Pushes energy from {@code source} into every adjacent block that accepts FE (ours or any other mod's). */
    public static void pushToNeighbors(Level level, BlockPos pos, EnergyHandler source, int maxPerSide) {
        if (source.getAmountAsLong() <= 0) return;
        for (Direction dir : Direction.values()) {
            @Nullable EnergyHandler target = level.getCapability(Capabilities.Energy.BLOCK, pos.relative(dir), dir.getOpposite());
            if (target != null) EnergyHandlerUtil.move(source, target, maxPerSide, null);
            if (source.getAmountAsLong() <= 0) return;
        }
    }
}

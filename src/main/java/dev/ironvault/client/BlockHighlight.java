package dev.ironvault.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;

/**
 * Outlines a block in the world for a while, seen through walls, with a label over it: the Pattern Access Terminal uses
 * it to show where a machine is. Drawn with the game's gizmos, each frame.
 */
public final class BlockHighlight {
    /** How long an outline stays. */
    public static final int SECONDS = 15;
    private static final int STROKE = 0xFFFFC23D;
    private static final int FILL = 0x30FFC23D;

    private record Mark(ResourceKey<Level> dimension, BlockPos pos, String label, long until) {
    }

    private static final List<Mark> MARKS = new ArrayList<>();

    private BlockHighlight() {
    }

    /** Outlines {@code pos} in {@code dimension} for {@link #SECONDS} seconds (one outline per spot). */
    public static void show(ResourceKey<Level> dimension, BlockPos pos, String label) {
        MARKS.removeIf(m -> m.pos().equals(pos) && m.dimension().equals(dimension));
        MARKS.add(new Mark(dimension, pos.immutable(), label, Util.getMillis() + SECONDS * 1000L));
    }

    /** Each frame, while the level's gizmos are collected. */
    public static void onExtract(ExtractLevelRenderStateEvent event) {
        if (MARKS.isEmpty()) return;
        long now = Util.getMillis();
        MARKS.removeIf(m -> now > m.until());
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        for (Mark m : MARKS) {
            if (!m.dimension().equals(level.dimension())) continue;
            Gizmos.cuboid(m.pos(), 0.02f, GizmoStyle.strokeAndFill(STROKE, 3.0f, FILL)).setAlwaysOnTop();
            if (!m.label().isEmpty()) {
                Gizmos.billboardText(m.label(), Vec3.atLowerCornerWithOffset(m.pos(), 0.5, 1.3, 0.5),
                        TextGizmo.Style.whiteAndCentered().withScale(0.2f)).setAlwaysOnTop();
            }
        }
    }
}

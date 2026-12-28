package dev.ironvault.client;

import dev.ironvault.item.NetworkVisualizerItem;
import dev.ironvault.network.NetworkView;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;

/**
 * Draws what a held Network Visualizer shows (see {@link NetworkView}) over the world, through walls: cables as lines
 * along the sides they join, devices as coloured boxes, cable parts as small boxes on their side of the cable (Ferrite
 * Beads red), Wireless Hubs' reach as rings, and wireless links as arrows from hub to client, coloured by their state.
 */
public final class NetworkOverlay {
    public static final int CABLE = 0xFF4FD8FF;
    private static final int[] KIND = {
            0xFF4F8BFF, // storage
            0xFFFF9A3C, // crafting
            0xFFF2F2F2, // terminals
            0xFFB070FF, // interfaces
            0xFFFFE04A, // power
            0xFF5CE07A, // wireless
            0xFF3CD6B0, // import, export, break, place
            0xFFA0A0A0, // other
            0xFFFF4040, // Ferrite Bead
    };
    private static final int[] LINK = {0xFF5CE07A, 0xFFFFD24A, 0xFFFF4A4A, 0xFF9A9A9A};
    private static final String[] LINK_KEY = {"gui.ironvault.visualizer.link.connected", "gui.ironvault.visualizer.link.waiting",
            "gui.ironvault.visualizer.link.out_of_range", "gui.ironvault.visualizer.link.unloaded"};
    /** A view older than this (the server stopped sending: the item was put away) isn't drawn. */
    private static final long STALE_MS = 2500;

    private static NetworkView view = NetworkView.EMPTY;
    private static long received;

    private NetworkOverlay() {
    }

    /** A new view from the server. */
    public static void accept(NetworkView next) {
        view = next;
        received = Util.getMillis();
    }

    public static int color(byte kind) {
        return KIND[Math.floorMod(kind, KIND.length)];
    }

    private static boolean holding(Player player) {
        return player.getMainHandItem().getItem() instanceof NetworkVisualizerItem || player.getOffhandItem().getItem() instanceof NetworkVisualizerItem;
    }

    /** Each frame, while the level's gizmos are collected. */
    public static void onExtract(ExtractLevelRenderStateEvent event) {
        NetworkView v = view;
        if (v.isEmpty()) return;
        Player player = Minecraft.getInstance().player;
        if (player == null || !holding(player) || Util.getMillis() - received > STALE_MS) return;

        for (NetworkView.Cable cable : v.cables()) {
            Vec3 c = Vec3.atCenterOf(cable.pos());
            boolean any = false;
            for (Direction dir : Direction.values()) {
                if ((cable.joins() & (1 << dir.get3DDataValue())) == 0) continue;
                Gizmos.line(c, c.add(dir.getStepX() * 0.5, dir.getStepY() * 0.5, dir.getStepZ() * 0.5), CABLE, 3.0f).setAlwaysOnTop();
                any = true;
            }
            if (!any) Gizmos.point(c, CABLE, 6.0f).setAlwaysOnTop();
        }
        for (NetworkView.Device device : v.devices()) {
            int color = color(device.kind());
            Gizmos.cuboid(device.pos(), 0.04f, GizmoStyle.strokeAndFill(color, 2.0f, (color & 0x00FFFFFF) | 0x30000000)).setAlwaysOnTop();
        }
        for (NetworkView.Mark mark : v.parts()) {
            Direction face = Direction.from3DDataValue(mark.face());
            boolean bead = mark.kind() == NetworkView.BEAD;
            int color = color(mark.kind());
            Gizmos.cuboid(onFace(mark.pos(), face, bead ? 0.15 : 0.22, bead ? 0.3 : 0.2),
                    GizmoStyle.strokeAndFill(color, 2.0f, (color & 0x00FFFFFF) | 0x60000000)).setAlwaysOnTop();
        }
        if (!v.target().equals(BlockPos.ZERO)) {
            Gizmos.cuboid(v.target(), 0.08f, GizmoStyle.stroke(0xFFFFFFFF, 3.0f)).setAlwaysOnTop();
        }
        for (NetworkView.Ring ring : v.rings()) {
            Gizmos.circle(Vec3.atCenterOf(ring.hub()), ring.range(), GizmoStyle.stroke(0xA05CE07A, 2.0f)).setAlwaysOnTop();
        }
        for (NetworkView.Link link : v.links()) {
            int state = Math.floorMod(link.state(), LINK.length);
            int color = LINK[state];
            String status = Component.translatable(LINK_KEY[state]).getString();
            if (link.elsewhere().isEmpty()) {
                Vec3 hub = Vec3.atCenterOf(link.hub());
                Vec3 client = Vec3.atCenterOf(link.client());
                Gizmos.arrow(hub, client, color, 3.0f).setAlwaysOnTop();
                if (state != NetworkView.CONNECTED) {
                    // How far out of reach, when that's why
                    String text = state == NetworkView.OUT_OF_RANGE && link.range() > 0
                            ? Component.translatable("gui.ironvault.visualizer.link.too_far", (int) Math.round(Math.sqrt(link.hub().distSqr(link.client()))),
                            link.range()).getString() : status;
                    Gizmos.billboardText(text, hub.add(client).scale(0.5).add(0, 0.5, 0), TextGizmo.Style.forColorAndCentered(color).withScale(0.6f))
                            .setAlwaysOnTop();
                }
            } else {
                // The other end is in another dimension: say where, over the end that's here
                BlockPos here = link.hubHere() ? link.hub() : link.client();
                String text = Component.translatable(link.hubHere() ? "gui.ironvault.visualizer.link.client_at" : "gui.ironvault.visualizer.link.hub_at",
                        link.elsewhere(), status).getString();
                Gizmos.billboardText(text, Vec3.atLowerCornerWithOffset(here, 0.5, 1.4, 0.5), TextGizmo.Style.forColorAndCentered(color).withScale(0.6f))
                        .setAlwaysOnTop();
            }
        }
    }

    /** A box on side {@code face} of the block at {@code pos}: {@code half} wide each way from the side's centre, {@code depth} deep. */
    private static AABB onFace(BlockPos pos, Direction face, double half, double depth) {
        double[] min = new double[3];
        double[] max = new double[3];
        for (int axis = 0; axis < 3; axis++) {
            if (axis == face.getAxis().ordinal()) {
                boolean positive = face.getAxisDirection() == Direction.AxisDirection.POSITIVE;
                min[axis] = positive ? 1 - depth : 0;
                max[axis] = positive ? 1 : depth;
            } else {
                min[axis] = 0.5 - half;
                max[axis] = 0.5 + half;
            }
        }
        return new AABB(min[0], min[1], min[2], max[0], max[1], max[2]).move(pos);
    }
}

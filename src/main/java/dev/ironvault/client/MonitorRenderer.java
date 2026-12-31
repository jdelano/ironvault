package dev.ironvault.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.ironvault.bus.CableBusBlockEntity;
import dev.ironvault.bus.Part;
import dev.ironvault.bus.StorageMonitorPart;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import org.jspecify.annotations.Nullable;

/**
 * Draws what Storage and Conversion Monitors show on their screens: the item (a fluid as its bucket) above the network's
 * amount, lit like a screen whatever the light around. Cables without a monitor are skipped before anything is read.
 */
public class MonitorRenderer implements BlockEntityRenderer<CableBusBlockEntity, MonitorRenderer.State> {
    /** Full brightness: a screen gives its own light. */
    private static final int SCREEN_LIGHT = 0xF000F0;
    /** Phosphor green text, as on the terminals' fronts. */
    private static final int TEXT = 0xFF8EE07A;
    private static final int TEXT_OFFLINE = 0xFF6E7A66;

    private final ItemModelResolver items;
    private final Font font;

    public MonitorRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.itemModelResolver();
        this.font = context.font();
    }

    public static final class State extends BlockEntityRenderState {
        final List<Screen> screens = new ArrayList<>();
    }

    record Screen(Direction side, Direction facing, ItemStackRenderState icon, FormattedCharSequence text, int color) {
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public boolean shouldRender(CableBusBlockEntity bus, Vec3 camera) {
        return bus.hasMonitor() && BlockEntityRenderer.super.shouldRender(bus, camera);
    }

    @Override
    public void extractRenderState(CableBusBlockEntity bus, State state, float partialTicks, Vec3 camera,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(bus, state, partialTicks, camera, breakProgress);
        state.screens.clear();
        int seed = (int) bus.getBlockPos().asLong();
        for (Part part : bus.partList()) {
            if (!(part instanceof StorageMonitorPart monitor) || monitor.watched().isEmpty()) continue;
            ItemStack shown = monitor.watched();
            if (monitor.resource() instanceof FluidResource fluid) {
                ItemStack bucket = new ItemStack(fluid.getFluid().getBucket());
                shown = bucket.isEmpty() ? new ItemStack(Items.BUCKET) : bucket;
            }
            ItemStackRenderState icon = new ItemStackRenderState();
            items.updateForTopItem(icon, shown, ItemDisplayContext.GUI, bus.getLevel(), null, seed + part.side().ordinal());
            long amount = monitor.amount();
            String text = amount == StorageMonitorPart.OFFLINE ? "-"
                    : monitor.showsFluid() ? FluidRender.shortAmount(amount) : GuiUtil.formatCount(amount);
            state.screens.add(new Screen(part.side(), monitor.facing(), icon, Component.literal(text).getVisualOrderText(),
                    amount == StorageMonitorPart.OFFLINE ? TEXT_OFFLINE : TEXT));
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        for (Screen screen : state.screens) {
            pose.pushPose();
            pose.translate(0.5F, 0.5F, 0.5F);
            // Turn so the screen's face (north, -Z, in the part's model) points to its side
            switch (screen.side()) {
                case SOUTH -> pose.mulPose(Axis.YP.rotationDegrees(180));
                case WEST -> pose.mulPose(Axis.YP.rotationDegrees(90));
                case EAST -> pose.mulPose(Axis.YP.rotationDegrees(-90));
                case UP -> pose.mulPose(Axis.XP.rotationDegrees(90));
                case DOWN -> pose.mulPose(Axis.XP.rotationDegrees(-90));
                default -> { }
            }
            // On a floor or ceiling, the top of the screen points the way its setter faced
            if (screen.side().getAxis() == Direction.Axis.Y) {
                boolean up = screen.side() == Direction.UP;
                float turn = switch (screen.facing()) {
                    case EAST -> -90;
                    case SOUTH -> up ? 0 : 180;
                    case WEST -> 90;
                    default -> up ? 180 : 0;
                };
                pose.mulPose(Axis.ZP.rotationDegrees(turn));
            }
            // Just in front of the screen, facing out: +Z toward whoever looks at it
            pose.translate(0F, 0F, -0.503F);
            pose.mulPose(Axis.YP.rotationDegrees(180));
            // The item, in the upper part of the screen, flattened onto it
            pose.pushPose();
            pose.translate(0F, 0.07F, 0F);
            pose.scale(0.36F, 0.36F, 0.002F);
            screen.icon().submit(pose, out, SCREEN_LIGHT, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
            // The amount under it
            pose.pushPose();
            pose.translate(0F, -0.19F, -0.001F);
            float scale = 1F / 80F;
            int width = font.width(screen.text());
            if (width * scale > 0.66F) scale = 0.66F / width;
            pose.scale(scale, -scale, scale);
            out.submitText(pose, -width / 2F, -font.lineHeight / 2F, screen.text(), false, Font.DisplayMode.POLYGON_OFFSET,
                    SCREEN_LIGHT, screen.color(), 0, 0);
            pose.popPose();
            pose.popPose();
        }
    }
}

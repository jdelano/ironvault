package dev.ironvault.client;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.neoforged.neoforge.client.fluid.FluidTintSource;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

/** Draws fluids in GUIs: the fluid's still texture, tinted the way the world tints it. */
public final class FluidRender {
    private FluidRender() {
    }

    /** A 16x16 square of the fluid at (x, y). */
    public static void icon(GuiGraphicsExtractor g, FluidResource fluid, int x, int y) {
        if (fluid.isEmpty()) return;
        FluidModel model = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(fluid.getFluid().defaultFluidState());
        TextureAtlasSprite sprite = model.stillMaterial().sprite();
        FluidTintSource tint = model.fluidTintSource();
        int color = tint == null ? 0xFFFFFFFF : 0xFF000000 | tint.colorAsStack(fluid.toStack(1000));
        g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, 16, 16, color);
    }

    /** Short amount for a grid cell: "250mB", "12B", "1.5B", "64kB". */
    public static String shortAmount(long mB) {
        if (dev.ironvault.storage.InfiniteStorage.endless(mB)) return "\u221E";
        if (mB < 1_000) return mB + "mB";
        if (mB < 10_000) return String.format(Locale.ROOT, "%.1fB", mB / 1_000.0).replace(".0B", "B");
        return GuiUtil.formatCount(mB / 1_000) + "B";
    }

    /** Full amount for tooltips: "12,500 mB". */
    public static String longAmount(long mB) {
        if (dev.ironvault.storage.InfiniteStorage.endless(mB)) return "\u221E";
        return String.format(Locale.ROOT, "%,d mB", mB);
    }
}

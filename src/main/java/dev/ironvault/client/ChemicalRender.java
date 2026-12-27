package dev.ironvault.client;

import dev.ironvault.storage.ChemicalResource;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * Draws Mekanism chemicals in GUIs: the chemical's texture from the block atlas, in its colour. The texture and colour
 * come from Mekanism (installed by the Mekanism integration); without it a chemical is a plain gray square.
 */
public final class ChemicalRender {
    private ChemicalRender() {
    }

    /** What Mekanism says a chemical looks like. */
    public interface Look {
        Identifier icon(ChemicalResource chemical);

        /** RGB. */
        int tint(ChemicalResource chemical);
    }

    private static @Nullable Look look;

    public static void install(Look value) {
        look = value;
    }

    /** A 16x16 square of the chemical at (x, y). */
    public static void icon(GuiGraphicsExtractor g, ChemicalResource chemical, int x, int y) {
        if (chemical.isEmpty()) return;
        if (look == null) {
            g.fill(x + 1, y + 1, x + 15, y + 15, 0xFF8A8A8A);
            return;
        }
        TextureAtlasSprite sprite = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS).getSprite(look.icon(chemical));
        g.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, 16, 16, 0xFF000000 | look.tint(chemical));
    }
}

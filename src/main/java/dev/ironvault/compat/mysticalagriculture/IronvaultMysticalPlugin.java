package dev.ironvault.compat.mysticalagriculture;

import com.blakebr0.mysticalagriculture.api.IMysticalAgriculturePlugin;
import com.blakebr0.mysticalagriculture.api.MysticalAgriculturePlugin;
import com.blakebr0.mysticalagriculture.api.crop.Crop;
import com.blakebr0.mysticalagriculture.api.crop.CropModels;
import com.blakebr0.mysticalagriculture.api.crop.CropTier;
import com.blakebr0.mysticalagriculture.api.crop.CropType;
import com.blakebr0.mysticalagriculture.api.lib.LazyIngredient;
import com.blakebr0.mysticalagriculture.api.lib.PluginConfig;
import com.blakebr0.mysticalagriculture.api.registry.ICropRegistry;
import dev.ironvault.Ironvault;

/**
 * Adds a Ferrite crop to Mystical Agriculture. Mystical Agriculture finds this class by its
 * annotation and creates it only when it is installed, so Ironvault never loads it otherwise.
 *
 * <p>The seeds, essence and crop block are registered by Mystical Agriculture under its own
 * namespace ({@code mysticalagriculture:ferrite_seeds}, {@code ferrite_essence}, {@code ferrite_crop}),
 * drawn with its blank ingot textures in Ferrite's colour. The seeds are crafted from any
 * {@code c:ingots/ferrite}, so Ferrite from other mods works too. Eight essence craft into Ferrite
 * Ingots (data/ironvault/recipe/compat/mysticalagriculture/ferrite_ingot.json).
 */
@MysticalAgriculturePlugin
public final class IronvaultMysticalPlugin implements IMysticalAgriculturePlugin {
    /** Ferrite's grey-blue, used for the flower, essence and seeds. */
    private static final int FERRITE_COLOR = 0x6E7888;

    @Override
    public void configure(PluginConfig config) {
        config.setModId(Ironvault.MODID);
    }

    @Override
    public void onRegisterCrops(ICropRegistry registry) {
        registry.register(new Crop(Ironvault.id("ferrite"), CropTier.THREE, CropType.RESOURCE,
                new CropModels(CropModels.FLOWER_INGOT_BLANK, CropModels.ESSENCE_INGOT_BLANK, CropModels.SEED_BLANK),
                FERRITE_COLOR, LazyIngredient.tag("c:ingots/ferrite")));
    }
}

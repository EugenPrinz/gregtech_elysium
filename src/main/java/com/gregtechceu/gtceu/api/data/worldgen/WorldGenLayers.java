package com.gregtechceu.gtceu.api.data.worldgen;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTCEuAPI;
import com.gregtechceu.gtceu.api.addon.AddonFinder;
import com.gregtechceu.gtceu.api.addon.IGTAddon;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.worldgen.GTDeepWorld;
import com.gregtechceu.gtceu.data.recipe.CustomTags;
import com.gregtechceu.gtceu.integration.kjs.GTRegistryInfo;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.templatesystem.TagMatchTest;
import net.minecraftforge.fml.ModLoader;

import java.util.Set;

public class WorldGenLayers {

    static {
        GTRegistries.WORLD_GEN_LAYERS.unfreeze();
    }

    private static final Set<ResourceLocation> DEEP_WORLD = Set.of(GTDeepWorld.VEIN_DIMENSION.location());

    public static final SimpleWorldGenLayer STONE = new SimpleWorldGenLayer(
            GTCEu.id("stone"), () -> new TagMatchTest(BlockTags.STONE_ORE_REPLACEABLES),
            Set.of(Level.OVERWORLD.location()));

    public static final SimpleWorldGenLayer DEEPSLATE = new SimpleWorldGenLayer(
            GTCEu.id("deepslate"), () -> new TagMatchTest(BlockTags.DEEPSLATE_ORE_REPLACEABLES),
            Set.of(Level.OVERWORLD.location()));

    /**
     * Loose sand and gravel near the surface (rivers, beaches). Used for placer deposits.
     * Being a separate layer, placer veins never compete with bedrock-hosted veins for a grid cell.
     */
    public static final SimpleWorldGenLayer PLACER = new SimpleWorldGenLayer(
            GTCEu.id("placer"), () -> new TagMatchTest(CustomTags.PLACER_ORE_REPLACEABLES),
            DEEP_WORLD);

    // The strata of the deep world. A grid cell has one vein of every layer.
    // The two upper strata have a second layer, so that minerals do not take the place of metals
    public static final SimpleWorldGenLayer CRUST = new SimpleWorldGenLayer(
            GTCEu.id("crust"), () -> new TagMatchTest(CustomTags.CRUST_ORE_REPLACEABLES), DEEP_WORLD);
    public static final SimpleWorldGenLayer CRUST_MINERALS = new SimpleWorldGenLayer(
            GTCEu.id("crust_minerals"), () -> new TagMatchTest(CustomTags.CRUST_ORE_REPLACEABLES), DEEP_WORLD);
    public static final SimpleWorldGenLayer SLATE = new SimpleWorldGenLayer(
            GTCEu.id("slate"), () -> new TagMatchTest(CustomTags.CRUST_ORE_REPLACEABLES), DEEP_WORLD);
    public static final SimpleWorldGenLayer SLATE_MINERALS = new SimpleWorldGenLayer(
            GTCEu.id("slate_minerals"), () -> new TagMatchTest(CustomTags.CRUST_ORE_REPLACEABLES), DEEP_WORLD);
    public static final SimpleWorldGenLayer GREENSTONE = new SimpleWorldGenLayer(
            GTCEu.id("greenstone"), () -> new TagMatchTest(CustomTags.GREENSTONE_ORE_REPLACEABLES), DEEP_WORLD);
    public static final SimpleWorldGenLayer GABBRO = new SimpleWorldGenLayer(
            GTCEu.id("gabbro"), () -> new TagMatchTest(CustomTags.GABBRO_ORE_REPLACEABLES), DEEP_WORLD);
    public static final SimpleWorldGenLayer DEEP_GRANITE = new SimpleWorldGenLayer(
            GTCEu.id("deep_granite"), () -> new TagMatchTest(CustomTags.GRANITE_ORE_REPLACEABLES), DEEP_WORLD);
    public static final SimpleWorldGenLayer MANTLE = new SimpleWorldGenLayer(
            GTCEu.id("mantle"), () -> new TagMatchTest(CustomTags.MANTLE_ORE_REPLACEABLES), DEEP_WORLD);

    public static final SimpleWorldGenLayer NETHERRACK = new SimpleWorldGenLayer(
            GTCEu.id("netherrack"), () -> new TagMatchTest(BlockTags.NETHER_CARVER_REPLACEABLES),
            Set.of(Level.NETHER.location()));
    public static final SimpleWorldGenLayer ENDSTONE = new SimpleWorldGenLayer(
            GTCEu.id("endstone"), () -> WorldGeneratorUtils.END_ORE_REPLACEABLES,
            Set.of(Level.END.location()));

    public static void init() {
        AddonFinder.getAddons().forEach(IGTAddon::registerWorldgenLayers);
        ModLoader.get().postEvent(new GTCEuAPI.RegisterEvent<>(GTRegistries.WORLD_GEN_LAYERS, IWorldGenLayer.class));
        if (GTCEu.Mods.isKubeJSLoaded()) {
            GTRegistryInfo.registerFor(GTRegistries.WORLD_GEN_LAYERS.getRegistryName());
        }
        GTRegistries.WORLD_GEN_LAYERS.freeze();
    }
}

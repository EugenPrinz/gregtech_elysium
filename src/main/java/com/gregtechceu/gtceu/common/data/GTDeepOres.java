package com.gregtechceu.gtceu.common.data;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.data.worldgen.GTLayerPattern;
import com.gregtechceu.gtceu.api.data.worldgen.GTOreDefinition;
import com.gregtechceu.gtceu.api.data.worldgen.IWorldGenLayer;
import com.gregtechceu.gtceu.api.data.worldgen.WorldGenLayers;
import com.gregtechceu.gtceu.api.data.worldgen.generator.veins.DikeVeinGenerator.DikeBlockDefinition;
import com.gregtechceu.gtceu.api.data.worldgen.generator.veins.VeinedVeinGenerator.VeinBlockDefinition;
import com.gregtechceu.gtceu.api.registry.GTRegistries;

import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;

import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static com.gregtechceu.gtceu.api.data.worldgen.GeoProvince.*;
import static com.gregtechceu.gtceu.common.data.GTMaterials.*;

/**
 * Ore veins of the deep world type, see docs/design/ores.md and docs/design/deep-world.md.
 * <p>
 * The sea is at Y = 0, so a height is the depth below the sea. Depth is the tier gate:
 * <ul>
 * <li>crust: oxidized ores near the surface, steam age. Its veins are regional: every metal has a small chance
 * everywhere and a large one in the province where it belongs</li>
 * <li>slate: sulfides, MV</li>
 * <li>greenstone: HV, gabbro: EV, granite: IV, mantle: LuV</li>
 * </ul>
 * The grade is a property of the vein: density 0.2-0.35 is poor, ~0.5 normal, 0.7-1.0 rich.
 * It can only be compared between veins of the same shape.
 */
@SuppressWarnings("unused")
public class GTDeepOres {

    //////////////////////////////////////
    // ******** Crust, metals *********//
    //////////////////////////////////////

    /// Poor, near-surface bog iron
    public static final GTOreDefinition BOG_IRON = create("bog_iron_vein", WorldGenLayers.CRUST, 30, vein -> vein
            .clusterSize(UniformInt.of(40, 56)).density(0.3f)
            .heightRangeUniform(-23, 1).followsSurface(true)
            .provinceBonus(40, SEDIMENTARY_BASIN)
            .cuboidVeinGenerator(generator -> generator
                    .top(b -> b.mat(Goethite).size(2))
                    .middle(b -> b.mat(Goethite).size(2))
                    .bottom(b -> b.mat(Goethite).size(2))
                    .spread(b -> b.mat(Goethite)))
            .surfaceIndicatorGenerator(indicator -> indicator.surfaceRock(Goethite)));

    /// Rich bands of hematite and magnetite in old shields
    public static final GTOreDefinition BANDED_IRON_FORMATION = create("banded_iron_formation_vein",
            WorldGenLayers.CRUST, 8, vein -> layered(vein
                    .clusterSize(UniformInt.of(32, 40)).density(0.5f)
                    .heightRangeUniform(-55, 10)
                    .provinceBonus(120, GRANITE_SHIELD),
                    pattern -> pattern
                            .layer(l -> l.weight(3).mat(Hematite).size(1, 3))
                            .layer(l -> l.weight(2).state(Blocks.STONE::defaultBlockState).size(1, 2))
                            .layer(l -> l.weight(1).mat(Magnetite).size(1, 2)))
                    .surfaceIndicatorGenerator(indicator -> indicator.surfaceRock(Hematite)));

    /// Large, poor porphyry copper stock that brings its own andesite.
    /// Oxidized cap (malachite) on top, primary sulfides (chalcopyrite, pyrite) below.
    public static final GTOreDefinition PORPHYRY_COPPER = create("porphyry_copper_vein", WorldGenLayers.CRUST, 20,
            vein -> vein
                    .clusterSize(UniformInt.of(96, 112)).density(0.9f)
                    .heightRangeUniform(-60, 57).followsSurface(true)
                    .provinceBonus(120, VOLCANIC_BELT)
                    .dikeVeinGenerator(generator -> generator
                            .withBlock(new DikeBlockDefinition(hostRock(Blocks.ANDESITE), 3, -60, 57))
                            .withBlock(new DikeBlockDefinition(hostedOre(TagPrefix.oreAndesite, Malachite), 4, -28, 57))
                            .withBlock(
                                    new DikeBlockDefinition(hostedOre(TagPrefix.oreAndesite, Chalcopyrite), 4, -60, -23))
                            .withBlock(new DikeBlockDefinition(hostedOre(TagPrefix.oreAndesite, Pyrite), 1, -60, -28)))
                    .surfaceIndicatorGenerator(indicator -> indicator.surfaceRock(Malachite)));

    /// Cassiterite veins (greisen) in a granite intrusion that the vein brings along. Tin has no sulfide ore.
    public static final GTOreDefinition TIN_GREISEN = create("tin_greisen_vein", WorldGenLayers.CRUST, 15, vein -> vein
            .clusterSize(UniformInt.of(56, 64)).density(0.9f)
            .heightRangeUniform(-60, 27)
            .provinceBonus(90, GRANITE_SHIELD)
            .dikeVeinGenerator(generator -> generator
                    .withBlock(new DikeBlockDefinition(hostRock(Blocks.GRANITE), 3, -60, 27))
                    .withBlock(new DikeBlockDefinition(hostedOre(TagPrefix.oreGranite, Cassiterite), 2, -60, 27)))
            .surfaceIndicatorGenerator(indicator -> indicator.surfaceRock(Cassiterite)));

    /// Poor oxidized lead-zinc cap ("calamine"): smithsonite and cerussite in calcite bands
    public static final GTOreDefinition CALAMINE = create("calamine_vein", WorldGenLayers.CRUST, 25,
            vein -> layered(vein
                    .clusterSize(UniformInt.of(32, 40)).density(0.35f)
                    .heightRangeUniform(-33, 27).followsSurface(true)
                    .provinceBonus(50, SEDIMENTARY_BASIN).provinceBonus(60, FOLD_BELT),
                    pattern -> pattern
                            .layer(l -> l.weight(2).state(Blocks.CALCITE::defaultBlockState).size(1, 2))
                            .layer(l -> l.weight(3).mat(Smithsonite).size(1, 2))
                            .layer(l -> l.weight(2).mat(Cerussite).size(1, 2)))
                    .surfaceIndicatorGenerator(indicator -> indicator.surfaceRock(Smithsonite)));

    /// Wide horizontal coal seam with some pyrite
    public static final GTOreDefinition COAL_SEAM = create("coal_seam_vein", WorldGenLayers.CRUST, 50, vein -> vein
            .clusterSize(UniformInt.of(64, 80)).density(0.5f)
            .heightRangeUniform(-60, -3)
            .provinceBonus(130, SEDIMENTARY_BASIN)
            .cuboidVeinGenerator(generator -> generator
                    .top(b -> b.mat(Coal).size(3))
                    .middle(b -> b.mat(Coal).size(4))
                    .bottom(b -> b.mat(Coal).size(3))
                    .spread(b -> b.mat(Pyrite)))
            .surfaceIndicatorGenerator(indicator -> indicator.surfaceRock(Coal)));

    /// Magnetite with gold where intrusions met limestone
    public static final GTOreDefinition SKARN = create("skarn_vein", WorldGenLayers.CRUST, 20, vein -> layered(vein
            .clusterSize(UniformInt.of(36, 42)).density(0.15f)
            .heightRangeUniform(-55, 0)
            .provinceBonus(40, VOLCANIC_BELT).provinceBonus(30, FOLD_BELT),
            pattern -> pattern
                    .layer(l -> l.weight(3).mat(Magnetite).size(2, 4))
                    .layer(l -> l.weight(1).mat(VanadiumMagnetite).size(1, 1))
                    .layer(l -> l.weight(1).mat(Gold).size(1, 1)))
            .surfaceIndicatorGenerator(indicator -> indicator.surfaceRock(Magnetite)));

    /// Nickel and cobalt in weathered ocean floor rocks
    public static final GTOreDefinition LATERITE_NICKEL = create("laterite_nickel_vein", WorldGenLayers.CRUST, 8,
            vein -> layered(vein
                    .clusterSize(UniformInt.of(32, 40)).density(0.25f)
                    .heightRangeUniform(-60, 0)
                    .provinceBonus(90, OCEAN_FLOOR),
                    pattern -> pattern
                            .layer(l -> l.weight(3).mat(Garnierite).size(2, 4))
                            .layer(l -> l.weight(2).mat(Nickel).size(1, 1))
                            .layer(l -> l.weight(2).mat(Cobaltite).size(1, 1)))
                    .surfaceIndicatorGenerator(indicator -> indicator.surfaceRock(Nickel)));

    /// Cassiterite placer in river and beach sand and gravel. Sand beds are only a few blocks thick,
    /// so a filled `layered` body is used: a flat `cuboid` leaves almost nothing in them.
    public static final GTOreDefinition TIN_PLACER = create("tin_placer_vein", WorldGenLayers.PLACER, 60,
            vein -> layered(vein
                    .clusterSize(UniformInt.of(40, 48)).density(0.5f)
                    .heightRangeUniform(-9, 3)
                    .biomes(anyBiome(BiomeTags.IS_RIVER, BiomeTags.IS_BEACH)),
                    pattern -> pattern
                            .layer(l -> l.weight(1).mat(CassiteriteSand).size(1, 3))));

    //////////////////////////////////////
    // ***** Crust, other minerals *****//
    //////////////////////////////////////

    public static final GTOreDefinition PHOSPHORITE = create("phosphorite_vein", WorldGenLayers.CRUST_MINERALS, 20,
            vein -> layered(vein
                    .clusterSize(UniformInt.of(32, 40)).density(0.25f)
                    .heightRangeUniform(-50, 20)
                    .provinceBonus(40, SEDIMENTARY_BASIN),
                    pattern -> pattern
                            .layer(l -> l.weight(3).mat(Apatite).size(2, 4))
                            .layer(l -> l.weight(2).mat(TricalciumPhosphate).size(1, 1))
                            .layer(l -> l.weight(1).mat(Pyrochlore).size(1, 1)))
                    .surfaceIndicatorGenerator(indicator -> indicator.surfaceRock(Apatite)));

    public static final GTOreDefinition GARNET_SAND = create("garnet_sand_vein", WorldGenLayers.CRUST_MINERALS, 40,
            vein -> layered(vein
                    .clusterSize(UniformInt.of(32, 40)).density(0.3f)
                    .heightRangeUniform(-40, -3)
                    .provinceBonus(40, FOLD_BELT),
                    pattern -> pattern
                            .layer(l -> l.weight(2).mat(CassiteriteSand).size(1, 3))
                            .layer(l -> l.weight(3).mat(GTMaterials.GarnetSand).size(1, 2))
                            .layer(l -> l.weight(2).mat(Asbestos).size(1, 1))
                            .layer(l -> l.weight(1).mat(Diatomite).size(1, 1)))
                    .surfaceIndicatorGenerator(indicator -> indicator.surfaceRock(GTMaterials.GarnetSand)));

    public static final GTOreDefinition GARNET_CRYSTALS = create("garnet_crystal_vein", WorldGenLayers.CRUST_MINERALS,
            15, vein -> vein
                    .clusterSize(UniformInt.of(50, 64)).density(0.75f)
                    .heightRangeUniform(-60, 0)
                    .provinceBonus(40, FOLD_BELT).provinceBonus(10, VOLCANIC_BELT)
                    .dikeVeinGenerator(generator -> generator
                            .withBlock(new DikeBlockDefinition(GarnetRed, 3, -60, 0))
                            .withBlock(new DikeBlockDefinition(GarnetYellow, 2, -60, 0))
                            .withBlock(new DikeBlockDefinition(Amethyst, 2, -60, -41))
                            .withBlock(new DikeBlockDefinition(Opal, 1, -45, 0)))
                    .surfaceIndicatorGenerator(indicator -> indicator.surfaceRock(GarnetRed)));

    public static final GTOreDefinition TALC = create("talc_vein", WorldGenLayers.CRUST_MINERALS, 15,
            vein -> layered(vein
                    .clusterSize(UniformInt.of(25, 29)).density(0.25f)
                    .heightRangeUniform(-60, -10)
                    .provinceBonus(40, FOLD_BELT),
                    pattern -> pattern
                            .layer(l -> l.weight(3).mat(Soapstone).size(2, 4))
                            .layer(l -> l.weight(2).mat(Talc).size(1, 1))
                            .layer(l -> l.weight(2).mat(GlauconiteSand).size(1, 1)))
                    .surfaceIndicatorGenerator(indicator -> indicator.surfaceRock(Talc)));

    public static final GTOreDefinition HEAVY_SAND = create("heavy_sand_vein", WorldGenLayers.CRUST_MINERALS, 30,
            vein -> layered(vein
                    .clusterSize(UniformInt.of(32, 40)).density(0.2f)
                    .heightRangeUniform(-48, -3)
                    .provinceBonus(20, VOLCANIC_BELT),
                    pattern -> pattern
                            .layer(l -> l.weight(3).mat(BasalticMineralSand).size(2, 4))
                            .layer(l -> l.weight(2).mat(GraniticMineralSand).size(1, 1))
                            .layer(l -> l.weight(2).mat(FullersEarth).size(1, 1)))
                    .surfaceIndicatorGenerator(indicator -> indicator.surfaceRock(BasalticMineralSand)));

    /// Salts left behind by a dried up sea, with some lithium
    public static final GTOreDefinition EVAPORITE = create("evaporite_vein", WorldGenLayers.CRUST_MINERALS, 15,
            vein -> layered(vein
                    .clusterSize(UniformInt.of(32, 40)).density(0.25f)
                    .heightRangeUniform(-45, 5)
                    .provinceBonus(60, SEDIMENTARY_BASIN),
                    pattern -> pattern
                            .layer(l -> l.weight(3).mat(RockSalt).size(2, 4))
                            .layer(l -> l.weight(2).mat(Salt).size(1, 2))
                            .layer(l -> l.weight(2).mat(Gypsum).size(1, 2))
                            .layer(l -> l.weight(1).mat(Lepidolite).size(1, 1))
                            .layer(l -> l.weight(1).mat(Spodumene).size(1, 1)))
                    .surfaceIndicatorGenerator(indicator -> indicator.surfaceRock(Salt)));

    public static final GTOreDefinition TAR_SAND = create("tar_sand_vein", WorldGenLayers.CRUST_MINERALS, 12,
            vein -> layered(vein
                    .clusterSize(UniformInt.of(25, 29)).density(0.3f)
                    .heightRangeUniform(-45, 5)
                    .provinceBonus(50, SEDIMENTARY_BASIN),
                    pattern -> pattern
                            .layer(l -> l.weight(1).mat(Oilsands).size(2, 4)))
                    .surfaceIndicatorGenerator(indicator -> indicator.surfaceRock(Oilsands)));

    //////////////////////////////////////
    // ************ Slate *************//
    //////////////////////////////////////

    /// Rich massive sulfide copper. Gossan (goethite) on the surface hints at it.
    public static final GTOreDefinition MASSIVE_SULFIDE = create("massive_sulfide_vein", WorldGenLayers.SLATE, 50,
            vein -> netted(vein
                    .clusterSize(UniformInt.of(40, 52)).density(1.0f)
                    .heightRangeUniform(-230, -60)
                    .provinceBonus(70, VOLCANIC_BELT).provinceBonus(50, OCEAN_FLOOR),
                    new VeinBlockDefinition(Sphalerite, 1),
                    new VeinBlockDefinition(Chalcopyrite, 5), new VeinBlockDefinition(Pyrite, 3))
                    .surfaceIndicatorGenerator(indicator -> indicator.surfaceRock(Goethite)));

    /// Stratabound lead-zinc sulfides in calcite bands. Gossan (goethite) on the surface hints at it.
    public static final GTOreDefinition LEAD_ZINC = create("lead_zinc_vein", WorldGenLayers.SLATE, 30,
            vein -> layered(vein
                    .clusterSize(UniformInt.of(32, 40)).density(0.4f)
                    .heightRangeUniform(-230, -60)
                    .provinceBonus(60, SEDIMENTARY_BASIN).provinceBonus(50, FOLD_BELT),
                    pattern -> pattern
                            .layer(l -> l.weight(2).state(Blocks.CALCITE::defaultBlockState).size(1, 2))
                            .layer(l -> l.weight(3).mat(Galena).size(1, 2))
                            .layer(l -> l.weight(3).mat(Sphalerite).size(1, 2))
                            .layer(l -> l.weight(1).mat(Pyrite).size(1, 1)))
                    .surfaceIndicatorGenerator(indicator -> indicator.surfaceRock(Goethite)));

    /// The only early diamonds
    public static final GTOreDefinition LAMPROITE = create("lamproite_vein", WorldGenLayers.SLATE_MINERALS, 15,
            vein -> vein
                    .clusterSize(UniformInt.of(32, 40)).density(0.25f)
                    .heightRangeUniform(-230, -100)
                    .provinceBonus(50, GRANITE_SHIELD)
                    .classicVeinGenerator(generator -> generator
                            .primary(b -> b.mat(Graphite).size(4))
                            .secondary(b -> b.mat(Graphite).size(3))
                            .between(b -> b.mat(Diamond).size(3))
                            .sporadic(b -> b.mat(Coal))));

    public static final GTOreDefinition LAZURITE = create("lazurite_vein", WorldGenLayers.SLATE_MINERALS, 25,
            vein -> vein
                    .clusterSize(UniformInt.of(40, 52)).density(0.75f)
                    .heightRangeUniform(-200, -70)
                    .provinceBonus(40, FOLD_BELT)
                    .dikeVeinGenerator(generator -> generator
                            .withBlock(new DikeBlockDefinition(Lazurite, 3, -200, -70))
                            .withBlock(new DikeBlockDefinition(Sodalite, 2, -190, -80))
                            .withBlock(new DikeBlockDefinition(Lapis, 2, -190, -80))
                            .withBlock(new DikeBlockDefinition(Calcite, 1, -170, -70))));

    public static final GTOreDefinition SPESSARTINE = create("spessartine_vein", WorldGenLayers.SLATE_MINERALS, 15,
            vein -> vein
                    .clusterSize(UniformInt.of(50, 64)).density(0.75f)
                    .heightRangeUniform(-200, -70)
                    .provinceBonus(20, FOLD_BELT).provinceBonus(20, OCEAN_FLOOR)
                    .dikeVeinGenerator(generator -> generator
                            .withBlock(new DikeBlockDefinition(Grossular, 3, -200, -70))
                            .withBlock(new DikeBlockDefinition(GTMaterials.Spessartine, 2, -190, -90))
                            .withBlock(new DikeBlockDefinition(Pyrolusite, 2, -190, -90))
                            .withBlock(new DikeBlockDefinition(Tantalite, 1, -160, -80))));

    public static final GTOreDefinition MICA_SCHIST = create("mica_schist_vein", WorldGenLayers.SLATE_MINERALS, 15,
            vein -> layered(vein
                    .clusterSize(UniformInt.of(32, 40)).density(0.25f)
                    .heightRangeUniform(-230, -70)
                    .provinceBonus(30, FOLD_BELT).provinceBonus(20, GRANITE_SHIELD),
                    pattern -> pattern
                            .layer(l -> l.weight(3).mat(Kyanite).size(2, 4))
                            .layer(l -> l.weight(2).mat(Mica).size(1, 1))
                            .layer(l -> l.weight(2).mat(Bauxite).size(1, 1))
                            .layer(l -> l.weight(1).mat(Pollucite).size(1, 1))));

    public static final GTOreDefinition BENTONITE = create("bentonite_vein", WorldGenLayers.SLATE_MINERALS, 15,
            vein -> layered(vein
                    .clusterSize(UniformInt.of(32, 40)).density(0.25f)
                    .heightRangeUniform(-200, -70)
                    .provinceBonus(20, VOLCANIC_BELT).provinceBonus(30, OCEAN_FLOOR),
                    pattern -> pattern
                            .layer(l -> l.weight(3).mat(GTMaterials.Bentonite).size(2, 4))
                            .layer(l -> l.weight(2).mat(Magnesite).size(1, 1))
                            .layer(l -> l.weight(2).mat(Olivine).size(1, 1))
                            .layer(l -> l.weight(1).mat(GlauconiteSand).size(1, 1))));

    /// Redstone, ruby and mercury from hot springs under volcanoes
    public static final GTOreDefinition HYDROTHERMAL_REDSTONE = create("hydrothermal_redstone_vein",
            WorldGenLayers.SLATE_MINERALS, 40, vein -> layered(vein
                    .clusterSize(UniformInt.of(32, 40)).density(0.2f)
                    .heightRangeUniform(-230, -65)
                    .provinceBonus(50, VOLCANIC_BELT),
                    pattern -> pattern
                            .layer(l -> l.weight(3).mat(Redstone).size(2, 4))
                            .layer(l -> l.weight(2).mat(Ruby).size(1, 1))
                            .layer(l -> l.weight(1).mat(Cinnabar).size(1, 1))));

    public static final GTOreDefinition CORUNDUM = create("corundum_vein", WorldGenLayers.SLATE_MINERALS, 25,
            vein -> layered(vein
                    .clusterSize(UniformInt.of(25, 29)).density(0.25f)
                    .heightRangeUniform(-220, -65)
                    .provinceBonus(40, FOLD_BELT),
                    pattern -> pattern
                            .layer(l -> l.weight(3).mat(Almandine).size(2, 4))
                            .layer(l -> l.weight(2).mat(Pyrope).size(1, 1))
                            .layer(l -> l.weight(1).mat(Sapphire).size(1, 1))
                            .layer(l -> l.weight(1).mat(GreenSapphire).size(1, 1))));

    //////////////////////////////////////
    // ******** Greenstone, HV ********//
    //////////////////////////////////////

    // From here on the province does not matter. Height ranges end a little inside of the stratum,
    // its wavy boundary cuts off what still sticks out.

    /// Chromium for stainless steel
    public static final GTOreDefinition CHROMITE_SEAM = create("chromite_seam_vein", WorldGenLayers.GREENSTONE, 30,
            vein -> layered(vein
                    .clusterSize(UniformInt.of(32, 36)).density(0.3f)
                    .heightRangeUniform(-420, -250),
                    pattern -> pattern
                            .layer(l -> l.weight(3).mat(Chromite).size(1, 3))
                            .layer(l -> l.weight(1).mat(Olivine).size(1, 2))
                            .layer(l -> l.weight(1).mat(Magnetite).size(1, 1))));

    public static final GTOreDefinition KOMATIITE_NICKEL = create("komatiite_nickel_vein", WorldGenLayers.GREENSTONE,
            40, vein -> netted(vein
                    .clusterSize(UniformInt.of(40, 52)).density(1.0f)
                    .heightRangeUniform(-420, -250),
                    new VeinBlockDefinition(Cobaltite, 1),
                    new VeinBlockDefinition(Pentlandite, 4), new VeinBlockDefinition(Pyrite, 2),
                    new VeinBlockDefinition(Chalcopyrite, 1)));

    public static final GTOreDefinition VOLCANIC_MANGANESE = create("volcanic_manganese_vein",
            WorldGenLayers.GREENSTONE, 30, vein -> layered(vein
                    .clusterSize(UniformInt.of(32, 36)).density(0.3f)
                    .heightRangeUniform(-420, -250),
                    pattern -> pattern
                            .layer(l -> l.weight(3).mat(Pyrolusite).size(1, 3))
                            .layer(l -> l.weight(2).mat(GTMaterials.Spessartine).size(1, 2))
                            .layer(l -> l.weight(1).mat(Tantalite).size(1, 1))));

    public static final GTOreDefinition GOLD_QUARTZ = create("gold_quartz_vein", WorldGenLayers.GREENSTONE, 25,
            vein -> layered(vein
                    .clusterSize(UniformInt.of(28, 32)).density(0.35f)
                    .heightRangeUniform(-420, -250),
                    pattern -> pattern
                            .layer(l -> l.weight(3).mat(Quartzite).size(1, 3))
                            .layer(l -> l.weight(2).mat(Gold).size(1, 1))
                            .layer(l -> l.weight(1).mat(Silver).size(1, 1))));

    //////////////////////////////////////
    // ********** Gabbro, EV **********//
    //////////////////////////////////////

    /// Titanium and vanadium in the bands of a layered intrusion
    public static final GTOreDefinition TITANOMAGNETITE = create("titanomagnetite_vein", WorldGenLayers.GABBRO, 60,
            vein -> layered(vein
                    .clusterSize(UniformInt.of(34, 38)).density(0.25f)
                    .heightRangeUniform(-610, -440),
                    pattern -> pattern
                            .layer(l -> l.weight(3).mat(Ilmenite).size(1, 3))
                            .layer(l -> l.weight(3).mat(VanadiumMagnetite).size(1, 2))
                            .layer(l -> l.weight(1).mat(Magnetite).size(1, 1))
                            .layer(l -> l.weight(3).state(Blocks.DIORITE::defaultBlockState).size(1, 2))));

    public static final GTOreDefinition GABBRO_SULFIDE = create("gabbro_sulfide_vein", WorldGenLayers.GABBRO, 30,
            vein -> netted(vein
                    .clusterSize(UniformInt.of(40, 52)).density(1.0f)
                    .heightRangeUniform(-610, -440),
                    null,
                    new VeinBlockDefinition(Chalcopyrite, 3), new VeinBlockDefinition(Pentlandite, 2),
                    new VeinBlockDefinition(Cobaltite, 1)));

    //////////////////////////////////////
    // ********* Granite, IV **********//
    //////////////////////////////////////

    public static final GTOreDefinition TUNGSTEN_GREISEN = create("tungsten_greisen_vein", WorldGenLayers.DEEP_GRANITE,
            40, vein -> vein
                    .clusterSize(UniformInt.of(44, 52)).density(0.5f)
                    .heightRangeUniform(-800, -630)
                    .dikeVeinGenerator(generator -> generator
                            .withBlock(new DikeBlockDefinition(Scheelite, 3, -800, -630))
                            .withBlock(new DikeBlockDefinition(Tungstate, 2, -800, -630))
                            .withBlock(new DikeBlockDefinition(Cassiterite, 1, -720, -630))));

    public static final GTOreDefinition MOLYBDENUM_PORPHYRY = create("molybdenum_porphyry_vein",
            WorldGenLayers.DEEP_GRANITE, 30, vein -> netted(vein
                    .clusterSize(UniformInt.of(40, 52)).density(1.0f)
                    .heightRangeUniform(-800, -630),
                    null,
                    new VeinBlockDefinition(Molybdenite, 4), new VeinBlockDefinition(Powellite, 1),
                    new VeinBlockDefinition(Wulfenite, 1)));

    public static final GTOreDefinition URANIUM = create("uranium_vein", WorldGenLayers.DEEP_GRANITE, 25, vein -> vein
            .clusterSize(UniformInt.of(48, 64)).density(0.5f)
            .heightRangeUniform(-800, -630)
            .dikeVeinGenerator(generator -> generator
                    .withBlock(new DikeBlockDefinition(Pitchblende, 3, -800, -630))
                    .withBlock(new DikeBlockDefinition(Uraninite, 2, -800, -630))
                    .withBlock(new DikeBlockDefinition(Thorium, 1, -800, -710))));

    /// Rare earths
    public static final GTOreDefinition CARBONATITE = create("carbonatite_vein", WorldGenLayers.DEEP_GRANITE, 25,
            vein -> layered(vein
                    .clusterSize(UniformInt.of(30, 34)).density(0.35f)
                    .heightRangeUniform(-800, -630),
                    pattern -> pattern
                            .layer(l -> l.weight(3).mat(Bastnasite).size(1, 3))
                            .layer(l -> l.weight(2).mat(Monazite).size(1, 2))
                            .layer(l -> l.weight(1).mat(Neodymium).size(1, 1))));

    /// Lithium, caesium and beryllium
    public static final GTOreDefinition PEGMATITE = create("pegmatite_vein", WorldGenLayers.DEEP_GRANITE, 30,
            vein -> layered(vein
                    .clusterSize(UniformInt.of(30, 34)).density(0.3f)
                    .heightRangeUniform(-800, -630),
                    pattern -> pattern
                            .layer(l -> l.weight(3).mat(Spodumene).size(1, 3))
                            .layer(l -> l.weight(2).mat(Lepidolite).size(1, 2))
                            .layer(l -> l.weight(1).mat(Beryllium).size(1, 1))
                            .layer(l -> l.weight(1).mat(Pollucite).size(1, 1))));

    //////////////////////////////////////
    // ********* Mantle, LuV **********//
    //////////////////////////////////////

    /// Platinum group metals
    public static final GTOreDefinition PLATINUM_REEF = create("platinum_reef_vein", WorldGenLayers.MANTLE, 30,
            vein -> layered(vein
                    .clusterSize(UniformInt.of(28, 32)).density(0.15f)
                    .heightRangeUniform(-1005, -820),
                    pattern -> pattern
                            .layer(l -> l.weight(3).mat(Bornite).size(1, 3))
                            .layer(l -> l.weight(2).mat(Cooperite).size(1, 1))
                            .layer(l -> l.weight(2).mat(Platinum).size(1, 1))
                            .layer(l -> l.weight(1).mat(Palladium).size(1, 1))));

    /// Pipe with diamonds
    public static final GTOreDefinition KIMBERLITE = create("kimberlite_vein", WorldGenLayers.MANTLE, 30, vein -> vein
            .clusterSize(UniformInt.of(44, 52)).density(0.35f)
            .heightRangeUniform(-1005, -820)
            .dikeVeinGenerator(generator -> generator
                    .withBlock(new DikeBlockDefinition(Olivine, 4, -1005, -820))
                    .withBlock(new DikeBlockDefinition(Graphite, 2, -1005, -820))
                    .withBlock(new DikeBlockDefinition(Diamond, 1, -1005, -820))));

    private static GTOreDefinition create(String name, IWorldGenLayer layer, int weight,
                                          Consumer<GTOreDefinition> config) {
        return GTOres.create(GTCEu.id(name), vein -> config.accept(vein.layer(layer).weight(weight)));
    }

    /** A ball of parallel bands. */
    private static GTOreDefinition layered(GTOreDefinition vein, Consumer<GTLayerPattern.Builder> pattern) {
        return vein.layeredVeinGenerator(generator -> generator.buildLayerPattern(pattern::accept));
    }

    /** A net of thin veins. */
    private static GTOreDefinition netted(GTOreDefinition vein, VeinBlockDefinition rareBlock,
                                          VeinBlockDefinition... blocks) {
        return vein.veinedVeinGenerator(generator -> {
            for (VeinBlockDefinition block : blocks) generator.oreBlock(block);
            if (rareBlock != null) generator.rareBlock(rareBlock).rareBlockChance(0.1f);
            generator.veininessThreshold(0.01f).maxRichnessThreshold(0.175f)
                    .minRichness(0.7f).maxRichness(1.0f)
                    .edgeRoundoffBegin(3).maxEdgeRoundoff(0.1f);
        });
    }

    /**
     * A target that turns any rock of the crust into {@code material}'s ore of the given host rock.
     * Lets a vein bring its own host rock, e.g. andesite-hosted copper.
     */
    private static List<OreConfiguration.TargetBlockState> hostedOre(TagPrefix hostRock, Material material) {
        return hostRock(ChemicalHelper.getBlock(hostRock, material));
    }

    /**
     * A target that turns any rock of the crust into {@code block}. Used for the host rock a vein brings along.
     */
    private static List<OreConfiguration.TargetBlockState> hostRock(Block block) {
        return List.of(OreConfiguration.target(WorldGenLayers.CRUST.getTarget(), block.defaultBlockState()));
    }

    /**
     * All biomes in any of the given tags, resolved lazily against the current registries.
     */
    @SafeVarargs
    private static Supplier<HolderSet<Biome>> anyBiome(TagKey<Biome>... tags) {
        return () -> {
            var biomes = GTRegistries.builtinRegistry().lookupOrThrow(Registries.BIOME);
            return HolderSet.direct(Arrays.stream(tags)
                    .map(biomes::getOrThrow)
                    .flatMap(HolderSet::stream)
                    .distinct()
                    .toList());
        };
    }

    /** Creates the veins by loading this class. {@link GTOres} registers them. */
    public static void init() {}
}

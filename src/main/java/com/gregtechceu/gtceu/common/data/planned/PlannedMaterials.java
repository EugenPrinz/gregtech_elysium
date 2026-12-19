package com.gregtechceu.gtceu.common.data.planned;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialFlag;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialIconSet;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialIconType;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.fluids.FluidBuilder;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTMaterials;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialFlags.*;

/**
 * Materials that are only drawn so far: four solid ones and four fluids for every tier from ULV to PlV, real
 * ones up to UV. They have no recipes and no use.
 * <p>
 * Every one has an icon set of its own with the colors in the textures, so the materials themselves are white. The
 * textures are drawn by {@code tools/textures/make_tiers.py} and {@code make_planck.py}.
 * <p>
 * Then there are the real substances that the mod lacks. They have no
 * textures of their own: the common shapes of the mod get the color from
 * {@code assets/gtceu/planned/materials.tsv}.
 */
public final class PlannedMaterials {

    private static final MaterialFlag[] METAL = { DISABLE_MATERIAL_RECIPES, GENERATE_PLATE, GENERATE_DENSE, GENERATE_ROD,
            GENERATE_LONG_ROD, GENERATE_BOLT_SCREW, GENERATE_GEAR, GENERATE_SMALL_GEAR, GENERATE_FOIL, GENERATE_RING,
            GENERATE_SPRING, GENERATE_SPRING_SMALL, GENERATE_FINE_WIRE, GENERATE_ROTOR, GENERATE_ROUND };
    private static final MaterialFlag[] CRYSTAL = { DISABLE_MATERIAL_RECIPES, GENERATE_PLATE, GENERATE_ROD,
            GENERATE_LONG_ROD, GENERATE_BOLT_SCREW, GENERATE_GEAR, GENERATE_LENS };

    /** Lowest tier first. */
    private static final String[] METALS = {
            "Babbitt", "Phosphor Bronze", "Rose Metal", "Hadfield Steel", "Electrical Steel", "Chromel",
            "Alumel", "Stellite", "Alnico", "Monel", "Beryllium Bronze", "Zircaloy", "Ti-6Al-4V", "Duralumin",
            "Reactor Graphite", "Inconel 718", "Silver-Indium-Cadmium", "Niobium-Tin", "Nitinol", "BSCCO",
            "Metallic Glass", "Mu-Metal", "Cantor Alloy", "Nanotube Fiber",
            "Hafnium Isomer", "Flerovium-298", "Magnetar Iron", "Strange Matter", "Monopolium", "Cosmic String",
            "Holographite", "Ylem", "Singularite", "Nuclear Pasta",
            "Carbyne", "Degenerate Iron", "Hypernuclear Metal", "Brane Metal", "Mirror Matter", "Computronium", "Unified Metal",
            "Planckium",
    };
    private static final String[] CRYSTALS = {
            "Electrical Porcelain", "Silicon Carbide", "Boron Carbide", "Gallium Nitride", "Silicon Germanium",
            "Carbon-Carbon", "Aerogel", "Lanthanum Hydride", "Hafnium Carbonitride", "Photonic Crystal",
            "Topological Insulator", "Lonsdaleite",
            "White Dwarf Diamond", "Axion Crystal", "Vacuum Shard", "Time Crystal",
            "Polymeric Nitrogen", "Coulomb Crystal", "Accretion Crystal", "Exotic Matter", "Primordial Crystal", "Causality Crystal",
    };
    private static final String[] FLUID_NAMES = {
            "Blue Vitriol", "Shellac", "Latex", "Bitumen", "Transformer Oil", "Water Glass", "Acetylene",
            "Syngas", "Flotation Pulp", "Oleum", "Nickel Carbonyl", "Ozone", "Liquid Sodium",
            "Molten Cryolite", "Trichlorosilane", "Freon", "Lead-Bismuth", "Supercritical Water",
            "Heavy Water", "Boric Acid Solution", "Helium II", "Ionic Liquid", "Tungsten Hexafluoride",
            "Nitrogen Trifluoride", "Ferrofluid", "Liquid Crystal", "Liquid Lithium", "FLiBe",
            "Metallic Hydrogen", "Bose Condensate", "Dilution Mixture", "Liquid Xenon", "Liquid Light",
            "Perfluorocarbon", "Electron-Hole Liquid", "Spin Liquid",
            "Muonic Hydrogen",
            "Antiproton Plasma", "Neutron Superfluid", "Pulsar Wind", "Hawking Radiation", "Dark Energy",
            "Dark Matter", "Casimir Vacuum", "False Vacuum", "Negentropy", "Relic Light", "Dirac Sea",
            "Quark-Gluon Plasma", "Quantum Foam",
            "Ultracold Neutrons", "Positronium", "Magnetar Flare", "Neutrino Fog", "Accretion Plasma", "Spaghettified Matter",
            "Dark Photons", "Inflaton Field", "Tachyon Condensate", "Liquid Information", "Higgs Condensate", "Primordial Soup",
            "Liquid Time", "Zero-Point Energy",
    };

    /** Lines of id, English name, form, icon set, color and formula, with a tab between them. */
    private static final String TABLE = "/assets/gtceu/planned/materials.tsv";

    private static final List<MaterialIconSet> ICON_SETS = new ArrayList<>();
    public static final List<Material> SOLIDS = new ArrayList<>();
    public static final List<Material> FLUIDS = new ArrayList<>();
    /** The substances of the table, each with the one form that stands for it in the creative tab, null for fluids. */
    public static final Map<Material, TagPrefix> SUBSTANCES = new LinkedHashMap<>();
    /** Parts of single-block machines and steps of ore processing, each only for a few materials to look at. */
    public static final List<TagPrefix> PREFIXES = new ArrayList<>();

    private PlannedMaterials() {}

    /** Before the registry of the icon sets is frozen. */
    public static void initIconSets() {
        for (String[] names : new String[][] { METALS, CRYSTALS }) {
            for (String name : names) {
                ICON_SETS.add(new MaterialIconSet(GTCEu.id(getId(name)), MaterialIconSet.METALLIC));
            }
        }
    }

    public static void initMaterials() {
        int set = 0;
        for (String name : METALS) {
            SOLIDS.add(builder(name).ingot().iconSet(ICON_SETS.get(set++)).flags(METAL).buildAndRegister());
        }
        for (String name : CRYSTALS) {
            SOLIDS.add(builder(name).gem().iconSet(ICON_SETS.get(set++)).flags(CRYSTAL).buildAndRegister());
        }
        for (String name : FLUID_NAMES) {
            FLUIDS.add(builder(name).liquid(new FluidBuilder().customStill()).color(0xFFFFFF, false)
                    .flags(DISABLE_MATERIAL_RECIPES).buildAndRegister());
        }
        initSubstances();
    }

    private static void initSubstances() {
        try (InputStream stream = PlannedMaterials.class.getResourceAsStream(TABLE);
                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(Objects.requireNonNull(stream, TABLE), StandardCharsets.UTF_8))) {
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                initSubstance(line.split("\t", -1));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void initSubstance(String[] fields) {
        int color = Integer.parseInt(fields[4], 16);
        Material.Builder builder = new Material.Builder(GTCEu.id(fields[0])).langValue(fields[1])
                .color(color).flags(DISABLE_MATERIAL_RECIPES);
        if (!fields[5].isEmpty()) builder.formula(fields[5]);
        TagPrefix shown = switch (fields[2]) {
            case "ingot" -> {
                builder.ingot().flags(GENERATE_PLATE);
                yield TagPrefix.ingot;
            }
            case "polymer" -> {
                builder.ingot().polymer().flags(GENERATE_PLATE, GENERATE_FOIL);
                yield TagPrefix.plate;
            }
            case "fibre" -> {
                builder.ingot().polymer().flags(GENERATE_PLATE, GENERATE_FOIL, GENERATE_FINE_WIRE);
                yield TagPrefix.wireFine;
            }
            case "gem" -> {
                builder.gem();
                yield TagPrefix.gem;
            }
            case "plate" -> {
                builder.dust().flags(GENERATE_PLATE);
                yield TagPrefix.plate;
            }
            case "dust" -> {
                builder.dust();
                yield TagPrefix.dust;
            }
            case "liquid" -> {
                builder.liquid();
                yield null;
            }
            case "gas" -> {
                builder.gas();
                yield null;
            }
            default -> throw new IllegalArgumentException("Unknown form of " + fields[0] + ": " + fields[2]);
        };
        if (shown != null) {
            builder.iconSet(Objects.requireNonNull(GTRegistries.MATERIAL_ICON_SETS.get(GTCEu.id(fields[3])), fields[3]))
                    .secondaryColor(darken(color));
        }
        SUBSTANCES.put(builder.buildAndRegister(), shown);
    }

    /** The shapes of the mod have a second layer for the shadows. */
    private static int darken(int color) {
        return (color >> 16 & 0xFF) / 2 << 16 | (color >> 8 & 0xFF) / 2 << 8 | (color & 0xFF) / 2;
    }

    /** Before the registry of the tag prefixes is frozen. */
    public static void initPrefixes() {
        Set<Material> metals = Set.of(GTMaterials.Copper, GTMaterials.Bronze, GTMaterials.Steel,
                GTMaterials.StainlessSteel, GTMaterials.Titanium, GTMaterials.TungstenCarbide);
        part("striker", "%s Striker", metals);
        part("cutterBit", "%s Cutter Bit", metals);
        part("wireDie", "%s Wire Die", metals);
        part("sifterMesh", "%s Sifter Mesh", metals);
        part("electrode", "%s Electrodes", metals);
        part("windingCoil", "%s Winding", metals);
        part("heatingElement", "%s Heating Element", metals);

        Set<Material> sulfides = Set.of(GTMaterials.Chalcopyrite, GTMaterials.Galena, GTMaterials.Sphalerite,
                GTMaterials.Molybdenite);
        part("oreSorted", "Sorted %s", Set.of(GTMaterials.Hematite, GTMaterials.Chalcopyrite));
        part("orePanned", "Panned %s", Set.of(GTMaterials.Cassiterite, GTMaterials.Gold));
        part("oreBriquette", "%s Briquettes", Set.of(GTMaterials.Hematite, GTMaterials.Magnetite));
        part("oreConcentrate", "%s Concentrate", sulfides);
        part("oreRoasted", "Roasted %s", sulfides);
        part("oreMatte", "%s Matte", Set.of(GTMaterials.Chalcopyrite, GTMaterials.Pentlandite));
        part("oreLeached", "Leached %s", Set.of(GTMaterials.Malachite, GTMaterials.Uraninite));
        part("oreAnode", "%s Anode", Set.of(GTMaterials.Copper, GTMaterials.Nickel));
    }

    private static void part(String name, String langValue, Set<Material> materials) {
        PREFIXES.add(new TagPrefix(GTCEu.id(name))
                .langValue(langValue)
                .materialAmount(GTValues.M)
                .materialIconType(new MaterialIconType(name))
                .generateItem(true)
                .generationCondition(materials::contains));
    }

    private static Material.Builder builder(String name) {
        return new Material.Builder(GTCEu.id(getId(name))).langValue(name);
    }

    private static String getId(String name) {
        return name.toLowerCase(java.util.Locale.ROOT).replace(' ', '_').replace('-', '_');
    }
}

package com.gregtechceu.gtceu.common.data.planned;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialFlag;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialIconSet;
import com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialIconType;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.fluids.FluidBuilder;
import com.gregtechceu.gtceu.common.data.GTMaterials;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.gregtechceu.gtceu.api.data.chemical.material.info.MaterialFlags.*;

/**
 * Materials that are only drawn so far: two solid ones and two fluids for every tier up to UV, four from UHV to
 * PlV. They have no recipes and no use.
 * <p>
 * Every one has an icon set of its own with the colors in the textures, so the materials themselves are white. The
 * textures are drawn by {@code tools/textures/make_tiers.py} and {@code make_planck.py}.
 */
public final class PlannedMaterials {

    private static final MaterialFlag[] METAL = { DISABLE_MATERIAL_RECIPES, GENERATE_PLATE, GENERATE_DENSE, GENERATE_ROD,
            GENERATE_LONG_ROD, GENERATE_BOLT_SCREW, GENERATE_GEAR, GENERATE_SMALL_GEAR, GENERATE_FOIL, GENERATE_RING,
            GENERATE_SPRING, GENERATE_SPRING_SMALL, GENERATE_FINE_WIRE, GENERATE_ROTOR, GENERATE_ROUND };
    private static final MaterialFlag[] CRYSTAL = { DISABLE_MATERIAL_RECIPES, GENERATE_PLATE, GENERATE_ROD,
            GENERATE_LONG_ROD, GENERATE_BOLT_SCREW, GENERATE_GEAR, GENERATE_LENS };

    /** Lowest tier first. */
    private static final String[] METALS = {
            "Babbitt", "Phosphor Bronze", "Hadfield Steel", "Electrical Steel", "Stellite", "Alnico", "Zircaloy",
            "Reactor Graphite", "Inconel 718", "Niobium-Tin", "BSCCO", "Metallic Glass", "Programmable Matter",
            "Hafnium Isomer", "Flerovium-298", "Magnetar Iron", "Strange Matter", "Monopolium", "Cosmic String",
            "Holographite", "Ylem", "Singularite", "Nuclear Pasta",
            "Carbyne", "Degenerate Iron", "Hypernuclear Metal", "Brane Metal", "Mirror Matter", "Computronium", "Unified Metal",
            "Planckium",
    };
    private static final String[] CRYSTALS = {
            "Silicon Carbide", "Gallium Nitride", "Aerogel", "Lanthanum Hydride", "Photonic Crystal",
            "White Dwarf Diamond", "Axion Crystal", "Vacuum Shard", "Time Crystal",
            "Polymeric Nitrogen", "Coulomb Crystal", "Accretion Crystal", "Exotic Matter", "Primordial Crystal", "Causality Crystal",
    };
    private static final String[] FLUID_NAMES = {
            "Blue Vitriol", "Shellac", "Transformer Oil", "Water Glass", "Flotation Pulp", "Oleum", "Liquid Sodium",
            "Molten Cryolite", "Lead-Bismuth", "Supercritical Water", "Helium II", "Ionic Liquid", "Ferrofluid",
            "Liquid Crystal", "Metallic Hydrogen", "Bose Condensate", "Liquid Light", "Neural Gel", "Muonic Hydrogen",
            "Antiproton Plasma", "Neutron Superfluid", "Pulsar Wind", "Hawking Radiation", "Dark Energy",
            "Dark Matter", "Casimir Vacuum", "False Vacuum", "Negentropy", "Relic Light", "Dirac Sea",
            "Quark-Gluon Plasma", "Quantum Foam",
            "Ultracold Neutrons", "Positronium", "Magnetar Flare", "Neutrino Fog", "Accretion Plasma", "Spaghettified Matter",
            "Dark Photons", "Inflaton Field", "Tachyon Condensate", "Liquid Information", "Higgs Condensate", "Primordial Soup",
            "Liquid Time", "Zero-Point Energy",
    };

    private static final List<MaterialIconSet> ICON_SETS = new ArrayList<>();
    public static final List<Material> SOLIDS = new ArrayList<>();
    public static final List<Material> FLUIDS = new ArrayList<>();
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

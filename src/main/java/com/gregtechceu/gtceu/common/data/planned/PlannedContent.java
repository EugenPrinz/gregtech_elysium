package com.gregtechceu.gtceu.common.data.planned;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.block.property.GTBlockStateProperties;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.registry.GTRegistries;
import com.gregtechceu.gtceu.common.data.GTHighCircuits;
import com.gregtechceu.gtceu.common.data.models.GTModels;
import com.gregtechceu.gtceu.data.recipe.CustomTags;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.client.model.generators.ConfiguredModel;
import net.minecraftforge.client.model.generators.ModelFile;

import com.tterrag.registrate.providers.DataGenContext;
import com.tterrag.registrate.providers.RegistrateBlockstateProvider;
import com.tterrag.registrate.util.entry.BlockEntry;
import com.tterrag.registrate.util.entry.ItemEntry;
import com.tterrag.registrate.util.nullness.NonNullBiConsumer;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;

import static com.gregtechceu.gtceu.common.registry.GTRegistration.REGISTRATE;

/**
 * Items and blocks that are only drawn so far, and the creative tab with everything that is planned.
 * <p>
 * Nothing here has a recipe or a function. When something gets one, it moves out of this class.
 */
public final class PlannedContent {

    static {
        // they are only in the tab of the planned things, see fillCreativeTab
        REGISTRATE.creativeModeTab(() -> null);
        REGISTRATE.addRawLang("gtceu.planned.tooltip", "§8Planned: only its looks exist, there are no recipes");
        REGISTRATE.addRawLang("gtceu.planned.switch", "§8Click on it to see it running");
    }

    private static final List<ItemEntry<? extends Item>> ITEMS = new ArrayList<>();
    private static final List<BlockEntry<? extends Block>> BLOCKS = new ArrayList<>();

    private PlannedContent() {}

    public static void init() {
        // parts and tools of the ULV tier, waste of ore processing, the voltage coils above UV
        item("ulv_electric_motor", "Primitive Electric Motor");
        item("ulv_electric_piston", "Primitive Electric Piston");
        item("ulv_electric_pump", "Primitive Electric Pump");
        item("ulv_conveyor_module", "Primitive Conveyor");
        item("ulv_robot_arm", "Primitive Robot Arm");
        item("ulv_emitter", "Arc Lamp");
        item("ulv_sensor", "Crystal Receiver");
        item("telegraph_key", "Telegraph Key");
        item("dynamo_armature", "Dynamo Armature");
        item("flywheel", "Flywheel");
        item("glass_retort", "Glass Retort");
        item("lead_acid_battery", "Lead-Acid Battery");
        item("ore_tailings", "Tailings");
        item("ore_slag", "Slag");
        item("ore_flue_dust", "Flue Dust");
        item("ore_anode_sludge", "Anode Sludge");
        item("uhv_voltage_coil", "UHV Voltage Coil");
        item("uev_voltage_coil", "UEV Voltage Coil");
        item("uiv_voltage_coil", "UIV Voltage Coil");
        item("uxv_voltage_coil", "UXV Voltage Coil");
        item("opv_voltage_coil", "OpV Voltage Coil");
        item("max_voltage_coil", "MAX Voltage Coil");
        item("plv_voltage_coil", "PlV Voltage Coil");
        item("fungal_spores", "Fungal Spores");
        item("mycelium_culture", "Mycelium Culture");
        item("mycelium_sheet", "Mycelium Sheet");
        item("mycelium_circuit_board", "Mycelium Circuit Board");
        item("mycelium_printed_circuit_board", "Grown Mycelium Circuit Board");
        item("fungal_memristor", "Fungal Memristor");
        item("fungal_processor", "Fungal Processor");
        item("fungal_processor_assembly", "Fungal Processor Assembly");
        item("fungal_processor_computer", "Fungal Processor Supercomputer");
        item("fungal_processor_mainframe", "Fungal Processor Mainframe");
        item("fungal_soc", "Fungal SoC");
        item("bioware_soc", "Bioware SoC");
        item("optical_soc", "Optical SoC");
        item("optical_soc_wafer", "Optical SoC Wafer");
        item("nucleonic_soc", "Nucleonic SoC");
        item("nucleonic_soc_wafer", "Nucleonic SoC Wafer");
        item("pulsar_soc", "Pulsar SoC");
        item("pulsar_soc_wafer", "Pulsar SoC Wafer");
        item("horizon_soc", "Event Horizon SoC");
        item("horizon_soc_wafer", "Event Horizon SoC Wafer");
        item("pneumatic_valve", "Pneumatic Logic Valve");
        item("fluidic_plate", "Fluidic Plate");
        item("punched_card", "Punched Card");
        item("pneumatic_circuit", "Steam Logic Circuit");
        item("difference_engine", "Difference Engine");
        item("photonic_crystal_circuit_board", "Photonic Crystal Circuit Board");
        item("photonic_crystal_printed_circuit_board", "Photonic Crystal Printed Circuit Board");
        item("laser_diode", "Laser Diode");
        item("hafnium_isomer_circuit_board", "Hafnium Isomer Circuit Board");
        item("hafnium_isomer_printed_circuit_board", "Hafnium Isomer Printed Circuit Board");
        item("ion_trap_chip", "Ion Trap Chip");
        item("magnetar_iron_circuit_board", "Magnetar Iron Circuit Board");
        item("magnetar_iron_printed_circuit_board", "Magnetar Iron Printed Circuit Board");
        item("strangelet_capsule", "Strangelet Capsule");
        item("white_dwarf_diamond_circuit_board", "White Dwarf Diamond Circuit Board");
        item("white_dwarf_diamond_printed_circuit_board", "White Dwarf Diamond Printed Circuit Board");
        item("hawking_emitter", "Hawking Emitter");
        item("bioware_circuit_board", "Bioware Circuit Board");
        item("bioware_printed_circuit_board", "Bioware Printed Circuit Board");
        item("gene_processing_unit", "Gene Processing Unit");
        item("optical_smd_resistor", "Optical SMD Resistor");
        item("optical_smd_transistor", "Optical SMD Transistor");
        item("optical_smd_capacitor", "Optical SMD Capacitor");
        item("optical_smd_diode", "Optical SMD Diode");
        item("optical_smd_inductor", "Optical SMD Inductor");
        item("exotic_smd_resistor", "Exotic SMD Resistor");
        item("exotic_smd_transistor", "Exotic SMD Transistor");
        item("exotic_smd_capacitor", "Exotic SMD Capacitor");
        item("exotic_smd_diode", "Exotic SMD Diode");
        item("exotic_smd_inductor", "Exotic SMD Inductor");
        item("holographic_memory_chip", "Holographic Memory Chip");
        item("holographic_memory_wafer", "Holographic Memory Wafer");
        item("monopole_memory_chip", "Monopole Memory Chip");
        item("monopole_memory_wafer", "Monopole Memory Wafer");
        item("core_memory_plane", "Core Memory Plane");
        item("mercury_delay_line", "Mercury Delay Line");
        item("ring_resonator", "Ring Resonator");
        item("majorana_wire", "Majorana Nanowire");
        item("time_crystal_oscillator", "Time Crystal Oscillator");
        item("entanglement_pair", "Entangled Pair");
        item("metric_coil", "Metric Coil");
        item("knife_switch", "Knife Switch");
        item("cartridge_fuse", "Cartridge Fuse");
        item("carbon_filament_lamp", "Carbon Filament Lamp");
        item("electromagnetic_relay", "Electromagnetic Relay");
        item("thermocouple", "Thermocouple");
        item("mercury_switch", "Mercury Tilt Switch");
        item("vanadium_catalyst", "Vanadium Pentoxide Catalyst");
        item("bag_filter", "Bag Filter");
        item("gas_sensor", "Electrochemical Gas Sensor");
        item("ion_exchange_membrane", "Ion-Exchange Membrane");
        item("dimensionally_stable_anode", "Dimensionally Stable Anode");
        item("raschig_rings", "Raschig Rings");
        item("absorber_rod", "Absorber Rod");
        item("uranium_fuel_pellet", "Uranium Dioxide Pellet");
        item("ionization_chamber", "Ionization Chamber");
        item("fpga", "FPGA");
        item("optical_encoder", "Optical Encoder");
        item("harmonic_drive", "Harmonic Drive");
        item("supercapacitor", "Supercapacitor");
        item("ignitron", "Ignitron");
        item("divertor_tile", "Divertor Tile");
        item("srf_cavity", "Superconducting Cavity");
        item("squid", "SQUID");
        item("photomultiplier_tube", "Photomultiplier Tube");
        item("snspd", "Single-Photon Detector");
        item("quantum_cascade_laser", "Quantum Cascade Laser");
        item("optical_clock", "Optical Atomic Clock");
        item("raw_kaolinite", "Raw Kaolinite");
        item("raw_siderite", "Raw Siderite");
        item("raw_cuprite", "Raw Cuprite");
        item("raw_sylvite", "Raw Sylvite");
        item("raw_rhodochrosite", "Raw Rhodochrosite");
        item("raw_azurite", "Raw Azurite");
        item("raw_fluorite", "Raw Fluorite");
        item("raw_carnallite", "Raw Carnallite");
        item("raw_colemanite", "Raw Colemanite");
        item("raw_zircon", "Raw Zircon");
        item("raw_cryolite", "Raw Cryolite");
        item("raw_calaverite", "Raw Calaverite");
        item("raw_carnotite", "Raw Carnotite");
        item("raw_thorite", "Raw Thorite");
        item("raw_wolframite", "Raw Wolframite");
        item("raw_xenotime", "Raw Xenotime");
        item("raw_columbite", "Raw Columbite");
        item("raw_argyrodite", "Raw Argyrodite");
        item("raw_laurite", "Raw Laurite");
        item("raw_bertrandite", "Raw Bertrandite");
        item("raw_rheniite", "Raw Rheniite");
        item("raw_ringwoodite", "Raw Ringwoodite");
        item("raw_bridgmanite", "Raw Bridgmanite");
        item("raw_davemaoite", "Raw Davemaoite");
        item("raw_kamacite", "Raw Kamacite");
        item("raw_tetrataenite", "Raw Tetrataenite");
        item("raw_schreibersite", "Raw Schreibersite");
        item("antiproton_trap", "Antiproton Trap");
        item("polymeric_nitrogen_focus", "Polymeric Nitrogen Focus");
        item("carbyne_field_coil", "Carbyne Field Coil");
        item("neutron_flask", "Neutron Superfluid Flask");
        item("coulomb_crystal_focus", "Coulomb Crystal Focus");
        item("magnetar_iron_field_coil", "Magnetar Field Coil");
        item("accretion_trap", "Accretion Plasma Trap");
        item("white_dwarf_diamond_focus", "White Dwarf Focus");
        item("monopolium_field_coil", "Monopole Field Coil");
        item("dark_matter_jar", "Dark Matter Jar");
        item("axion_crystal_focus", "Axion Focus");
        item("cosmic_string_field_coil", "String Field Coil");
        item("false_vacuum_bubble", "False Vacuum Bubble");
        item("exotic_matter_focus", "Exotic Matter Focus");
        item("computronium_field_coil", "Computronium Field Coil");
        item("dirac_sea_cell", "Dirac Sea Cell");
        item("primordial_crystal_focus", "Primordial Focus");
        item("unified_metal_field_coil", "Unified Field Coil");
        item("liquid_time_capsule", "Liquid Time Capsule");
        item("causality_crystal_focus", "Causality Focus");
        item("planckium_field_coil", "Planckium Field Coil");
        item("raw_hafnon", "Raw Hafnon");
        item("raw_flerovite", "Raw Flerovite");
        item("raw_oganessite", "Raw Oganessite");
        item("raw_star_magnetite", "Raw Star Magnetite");
        item("raw_strangelet", "Raw Strangelets");
        item("raw_coulomb_vein", "Raw Coulomb Crystal");
        item("raw_dwarf_kimberlite", "Raw Dwarf Kimberlite");
        item("raw_monopole", "Raw Monopoles");
        item("raw_hypernuclear", "Raw Hypernuclei");
        item("raw_axionite", "Raw Axionite");
        item("raw_string_vein", "Raw String");
        item("raw_brane", "Raw Brane");
        item("raw_holographite_vein", "Raw Holographite");
        item("raw_vacuum_shard", "Raw Vacuum Shards");
        item("raw_computronium", "Raw Computronium");
        item("raw_ylem_vein", "Raw Ylem");
        item("raw_singularite", "Raw Singularite");
        item("raw_primordial", "Raw Primordial Crystal");
        item("raw_pasta_vein", "Raw Nuclear Pasta");
        item("raw_chronite", "Raw Chronite");
        item("raw_planckium", "Raw Planckium");

        machine("primitive_assembler", "Primitive Assembler", "side");
        machine("primitive_generator", "Primitive Generator", "side");
        machine("primitive_chemical_reactor", "Primitive Chemical Reactor", "top");
        machine("primitive_wiremill", "Primitive Wiremill", "side");
        machine("primitive_vacuum_pump", "Primitive Vacuum Pump", "side");
        block("soldering_station", "Soldering Station", PlannedContent::solderingModel);

        // the heating coils of the mod are the ones from LV to UV. These don't work in a multiblock yet
        coil("wrought_iron", "Wrought Iron");
        coil("flerovium_298", "Flerovium-298");
        coil("magnetar_iron", "Magnetar Iron");
        coil("monopolium", "Monopolium");
        coil("cosmic_string", "Cosmic String");
        coil("holographite", "Holographite");
        coil("ylem", "Ylem");
        coil("nuclear_pasta", "Nuclear Pasta");

        // real ores from ULV to UV in the rock where they are found, then those from UHV to PlV
        ore("kaolinite_ore", "Kaolinite Ore");
        ore("siderite_ore", "Siderite Ore");
        ore("cuprite_ore", "Cuprite Ore");
        ore("sylvite_ore", "Sylvite Ore");
        ore("rhodochrosite_ore", "Rhodochrosite Ore");
        ore("azurite_ore", "Azurite Ore");
        ore("fluorite_ore", "Fluorite Ore");
        ore("carnallite_ore", "Carnallite Ore");
        ore("colemanite_ore", "Colemanite Ore");
        ore("zircon_ore", "Zircon Ore");
        ore("cryolite_ore", "Cryolite Ore");
        ore("calaverite_ore", "Calaverite Ore");
        ore("carnotite_ore", "Carnotite Ore");
        ore("thorite_ore", "Thorite Ore");
        ore("wolframite_ore", "Wolframite Ore");
        ore("xenotime_ore", "Xenotime Ore");
        ore("columbite_ore", "Columbite Ore");
        ore("argyrodite_ore", "Argyrodite Ore");
        ore("laurite_ore", "Laurite Ore");
        ore("bertrandite_ore", "Bertrandite Ore");
        ore("rheniite_ore", "Rheniite Ore");
        ore("ringwoodite_ore", "Ringwoodite Ore");
        ore("bridgmanite_ore", "Bridgmanite Ore");
        ore("davemaoite_ore", "Davemaoite Ore");
        ore("kamacite_ore", "Kamacite Ore");
        ore("tetrataenite_ore", "Tetrataenite Ore");
        ore("schreibersite_ore", "Schreibersite Ore");
        ore("hafnon_ore", "Hafnon Ore");
        ore("flerovite_ore", "Flerovite Ore");
        ore("oganessite_ore", "Oganessite Ore");
        ore("star_magnetite_ore", "Star Magnetite Ore");
        ore("strangelet_ore", "Strangelet Ore");
        ore("coulomb_vein_ore", "Coulomb Vein");
        ore("dwarf_kimberlite_ore", "Dwarf Kimberlite");
        ore("monopole_ore", "Monopole Ore");
        ore("hypernuclear_ore", "Hypernuclear Ore");
        ore("axionite_ore", "Axionite Ore");
        ore("string_vein_ore", "String Vein");
        ore("brane_ore", "Brane Ore");
        ore("holographite_vein_ore", "Holographite Vein");
        ore("vacuum_shard_ore", "Vacuum Shard Ore");
        ore("computronium_ore", "Computronium Ore");
        ore("ylem_vein_ore", "Ylem Vein");
        ore("singularite_ore", "Singularite Ore");
        ore("primordial_ore", "Primordial Ore");
        ore("pasta_vein_ore", "Nuclear Pasta Vein");
        ore("chronite_ore", "Chronite Ore");
        ore("planckium_ore", "Planckium Ore");

        casing("plv_machine_casing", "PlV Machine Casing", GTModels.createMachineCasingModel("plv"));
        ResourceLocation ringworld = GTCEu.id("block/casings/solid/machine_casing_ringworld");
        casing("ringworld_casing", "Ringworld Casing",
                (ctx, prov) -> prov.simpleBlock(ctx.getEntry(), prov.models().cubeAll(ctx.getName(), ringworld)));
        block("ringworld_controller", "Ringworld Control", (prov, name) -> prov.models()
                .withExistingParent(name, GTCEu.id("block/machine/template/cube_all/sided"))
                .texture("all", ringworld)
                .texture("overlay_front", GTCEu.id("block/multiblock/ringworld/overlay_front" + getSuffix(name)))
                .texture("overlay_front_emissive", name.endsWith("_active") ?
                        GTCEu.id("block/multiblock/ringworld/overlay_front_active_emissive") : GTModels.BLANK_TEXTURE));
    }

    private static void ore(String id, String name) {
        ResourceLocation texture = GTCEu.id("block/ores/" + id);
        casing(id, name,
                (ctx, prov) -> prov.simpleBlock(ctx.getEntry(), prov.models().cubeAll(ctx.getName(), texture)));
    }

    private static void item(String id, String name) {
        ITEMS.add(REGISTRATE.item(id, PlannedItem::new).lang(name).register());
    }

    /** A machine of the ULV tier: the hull with an overlay on the front and on one more side. */
    private static void machine(String id, String name, String secondSide) {
        String folder = "block/machines/" + id + "/overlay_";
        block(id, name, (prov, model) -> {
            boolean active = model.endsWith("_active");
            boolean generator = id.equals("primitive_generator");
            var builder = prov.models().withExistingParent(model, GTCEu.id(generator ?
                    "block/machine/template/generator_machine" : "block/machine/template/sided/sided"));
            for (String side : List.of("top", "bottom", "side")) {
                builder.texture(side, GTCEu.id("block/casings/voltage/ulv/" + side));
            }
            builder.texture("overlay_front", GTCEu.id(folder + "front" + getSuffix(model)));
            builder.texture("overlay_" + secondSide, GTCEu.id(folder + secondSide + getSuffix(model)));
            // the wiremill is the only one without a light
            if (active && !id.equals("primitive_wiremill")) {
                builder.texture("overlay_front_emissive", GTCEu.id(folder + "front_active_emissive"));
            }
            if (active && secondSide.equals("top")) {
                builder.texture("overlay_top_emissive", GTCEu.id(folder + "top_active_emissive"));
            }
            if (generator) {
                builder.texture("overlay_energy_io", GTCEu.id("block/overlay/machine/overlay_energy_1a_out"));
                builder.texture("overlay_energy_tint", GTModels.BLANK_TEXTURE);
            }
            return builder;
        });
    }

    private static ModelFile solderingModel(RegistrateBlockstateProvider prov, String name) {
        String folder = "block/soldering_station/";
        return prov.models().cube(name, GTCEu.id(folder + "side"), GTCEu.id(folder + "top" + getSuffix(name)),
                GTCEu.id(folder + "front"), GTCEu.id(folder + "side"), GTCEu.id(folder + "side"),
                GTCEu.id(folder + "side")).texture("particle", GTCEu.id(folder + "side"));
    }

    private static void coil(String material, String name) {
        ResourceLocation texture = GTCEu.id("block/casings/coils/machine_coil_" + material);
        block(material + "_coil_block", name + " Coil Block", (prov, model) -> model.endsWith("_active") ?
                prov.models().withExistingParent(model, GTCEu.id("block/cube_2_layer/all"))
                        .texture("bot_all", texture).texture("top_all", texture.withSuffix("_bloom")) :
                prov.models().cubeAll(model, texture));
    }

    private static String getSuffix(String model) {
        return model.endsWith("_active") ? "_active" : "";
    }

    private static void block(String id, String name, BiFunction<RegistrateBlockstateProvider, String, ModelFile> model) {
        BLOCKS.add(REGISTRATE.block(id, PlannedBlock::new)
                .lang(name)
                .initialProperties(() -> Blocks.IRON_BLOCK)
                .addLayer(() -> RenderType::cutoutMipped)
                .blockstate((ctx, prov) -> {
                    ModelFile idle = model.apply(prov, id);
                    ModelFile active = model.apply(prov, id + "_active");
                    prov.getVariantBuilder(ctx.getEntry()).forAllStates(state -> ConfiguredModel.builder()
                            .modelFile(state.getValue(GTBlockStateProperties.ACTIVE) ? active : idle)
                            .rotationY((int) state.getValue(PlannedBlock.FACING).toYRot() + 180)
                            .build());
                })
                .tag(CustomTags.MINEABLE_WITH_CONFIG_VALID_PICKAXE_WRENCH)
                .item(BlockItem::new)
                .build()
                .register());
    }

    private static void casing(String id, String name,
                               NonNullBiConsumer<DataGenContext<Block, Block>, RegistrateBlockstateProvider> model) {
        BLOCKS.add(REGISTRATE.block(id, Block::new)
                .lang(name)
                .initialProperties(() -> Blocks.IRON_BLOCK)
                .addLayer(() -> RenderType::cutoutMipped)
                .blockstate(model)
                .tag(CustomTags.MINEABLE_WITH_CONFIG_VALID_PICKAXE_WRENCH)
                .item(BlockItem::new)
                .build()
                .register());
    }

    public static void fillCreativeTab(CreativeModeTab.Output output) {
        BLOCKS.forEach(output::accept);
        ITEMS.forEach(output::accept);
        GTHighCircuits.ALL.forEach(output::accept);
        for (TagPrefix prefix : PlannedMaterials.PREFIXES) {
            for (Material material : GTRegistries.MATERIALS) {
                if (prefix.doGenerateItem(material)) accept(output, prefix, material);
            }
        }
        for (Material material : PlannedMaterials.SOLIDS) {
            for (TagPrefix prefix : List.of(TagPrefix.block, TagPrefix.ingot, TagPrefix.gem, TagPrefix.dust,
                    TagPrefix.plate, TagPrefix.rod, TagPrefix.gear, TagPrefix.rotor, TagPrefix.lens)) {
                accept(output, prefix, material);
            }
        }
        for (Material material : PlannedMaterials.FLUIDS) {
            Fluid fluid = material.getFluid();
            output.accept(fluid.getBucket());
        }
        PlannedMaterials.SUBSTANCES.forEach((material, prefix) -> {
            if (prefix == null) output.accept(material.getFluid().getBucket());
            else accept(output, prefix, material);
        });
    }

    private static void accept(CreativeModeTab.Output output, TagPrefix prefix, Material material) {
        ItemStack stack = ChemicalHelper.get(prefix, material);
        if (!stack.isEmpty()) output.accept(stack);
    }

    private static class PlannedItem extends Item {

        private PlannedItem(Properties properties) {
            super(properties);
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
            tooltip.add(Component.translatable("gtceu.planned.tooltip"));
        }
    }
}

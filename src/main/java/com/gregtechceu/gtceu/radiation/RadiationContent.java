package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.GTValues;
import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.data.tag.TagPrefix;
import com.gregtechceu.gtceu.api.item.ComponentItem;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.data.GTCreativeModeTabs;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.common.data.GTMaterials;
import com.gregtechceu.gtceu.common.data.machines.GTMultiMachines;
import com.gregtechceu.gtceu.common.data.models.GTModels;
import com.gregtechceu.gtceu.radiation.reactor.CoriumBlock;
import com.gregtechceu.gtceu.radiation.reactor.CoriumBlockEntity;
import com.gregtechceu.gtceu.radiation.reactor.ReactorAssemblyItem;

import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.storage.loot.LootTable;

import com.tterrag.registrate.util.entry.BlockEntityEntry;
import com.tterrag.registrate.util.entry.BlockEntry;
import com.tterrag.registrate.util.entry.ItemEntry;

import java.util.List;
import java.util.Locale;

import static com.gregtechceu.gtceu.common.data.GTItems.attach;
import static com.gregtechceu.gtceu.common.registry.GTRegistration.REGISTRATE;

public final class RadiationContent {

    static {
        REGISTRATE.creativeModeTab(() -> GTCreativeModeTabs.RADIATION);
    }

    public static final ItemEntry<ComponentItem> GEIGER_COUNTER = REGISTRATE
            .item("geiger_counter", ComponentItem::create)
            .lang("Geiger Counter")
            .properties(p -> p.stacksTo(1))
            .onRegister(attach(new GeigerCounterBehavior()))
            .register();

    public static final BlockEntry<RadiationSourceBlock> RADIATION_SOURCE = REGISTRATE
            .block("radiation_source", RadiationSourceBlock::new)
            .lang("Radiation Source")
            .properties(p -> p.strength(1.5f).sound(SoundType.METAL))
            .exBlockstate(GTModels.cubeAllModel(GTCEu.id("block/casings/signs/machine_casing_radioactivehazard")))
            .simpleItem()
            .register();

    public static final BlockEntityEntry<RadiationSourceBlockEntity> RADIATION_SOURCE_ENTITY = REGISTRATE
            .blockEntity("radiation_source", RadiationSourceBlockEntity::new)
            .validBlock(RADIATION_SOURCE)
            .register();

    /** By tier from LV to IV. */
    public static final List<ItemEntry<ShieldedContainerItem>> SHIELDED_CONTAINERS = List.of(
            shieldedContainer(GTValues.LV, 1), shieldedContainer(GTValues.MV, 2), shieldedContainer(GTValues.HV, 4),
            shieldedContainer(GTValues.EV, 6), shieldedContainer(GTValues.IV, 8));

    /** What is left of the other capsules, and can be filled again. */
    public static final ItemEntry<Item> EMPTY_CAPSULE = REGISTRATE
            .item("empty_rtg_capsule", Item::new)
            .lang("Empty RTG Capsule")
            .register();

    // their power and radiation is in data/gtceu/radiation/rtg_fuel
    public static final ItemEntry<Item> PLUTONIUM_241_CAPSULE = capsule("plutonium_241", "Plutonium 241");
    public static final ItemEntry<Item> AMERICIUM_CAPSULE = capsule("americium", "Americium");
    public static final ItemEntry<Item> PLUTONIUM_CAPSULE = capsule("plutonium", "Plutonium 239");

    public static final ItemEntry<Item> STRONTIUM_CAPSULE = capsule("strontium", "Strontium");

    // what they do is in data/gtceu/radiation/reactor
    public static final ItemEntry<Item> EMPTY_ASSEMBLY = REGISTRATE.item("empty_assembly", Item::new)
            .lang("Empty Assembly")
            .register();
    public static final ItemEntry<ReactorAssemblyItem> URANIUM_235_ASSEMBLY = assembly("uranium_235_assembly",
            "Uranium 235 Assembly");
    public static final ItemEntry<ReactorAssemblyItem> PLUTONIUM_ASSEMBLY = assembly("plutonium_assembly",
            "Plutonium Assembly");
    public static final ItemEntry<ReactorAssemblyItem> URANIUM_238_ASSEMBLY = assembly("uranium_238_assembly",
            "Uranium 238 Blanket Assembly");
    public static final ItemEntry<ReactorAssemblyItem> SODIUM_CHANNEL = assembly("sodium_channel", "Sodium Channel");
    public static final ItemEntry<ReactorAssemblyItem> REFLECTOR_ASSEMBLY = assembly("reflector_assembly",
            "Reflector Assembly");
    public static final ItemEntry<ReactorAssemblyItem> ABSORBER_ASSEMBLY = assembly("absorber_assembly",
            "Absorber Assembly");
    public static final ItemEntry<ReactorAssemblyItem> SPENT_ASSEMBLY = assembly("spent_assembly", "Spent Assembly");
    public static final ItemEntry<ReactorAssemblyItem> BRED_ASSEMBLY = assembly("bred_assembly", "Bred Assembly");

    public static final ItemEntry<ReactorAssemblyItem> ENRICHED_URANIUM_ASSEMBLY = assembly(
            "enriched_uranium_assembly", "Enriched Uranium Assembly");
    public static final ItemEntry<ReactorAssemblyItem> WATER_CHANNEL = assembly("water_channel", "Water Channel");
    public static final ItemEntry<ReactorAssemblyItem> GRAPHITE_ASSEMBLY = assembly("graphite_assembly",
            "Graphite Assembly");
    public static final ItemEntry<ReactorAssemblyItem> SPENT_URANIUM_ASSEMBLY = assembly("spent_uranium_assembly",
            "Spent Uranium Assembly");

    public static final BlockEntry<CoriumBlock> CORIUM = REGISTRATE
            .block("corium", CoriumBlock::new)
            .properties(p -> p.strength(50, 1_200).lightLevel(state -> 10).randomTicks().sound(SoundType.BASALT))
            .exBlockstate(GTModels.cubeAllModel(GTCEu.id("block/corium")))
            .loot((table, block) -> table.add(block, LootTable.lootTable()))
            .simpleItem()
            .register();

    public static final BlockEntityEntry<CoriumBlockEntity> CORIUM_ENTITY = REGISTRATE
            .blockEntity("corium", CoriumBlockEntity::new)
            .validBlock(CORIUM)
            .register();

    private RadiationContent() {}

    private static ItemEntry<ReactorAssemblyItem> assembly(String id, String name) {
        return REGISTRATE.item(id, ReactorAssemblyItem::new)
                .lang(name)
                .properties(p -> p.stacksTo(1))
                .register();
    }

    private static ItemEntry<ShieldedContainerItem> shieldedContainer(int tier, int slots) {
        return REGISTRATE.item(GTValues.VN[tier].toLowerCase(Locale.ROOT) + "_shielded_container",
                properties -> new ShieldedContainerItem(properties, slots))
                .lang(GTValues.VN[tier] + " Shielded Container")
                .register();
    }

    private static ItemEntry<Item> capsule(String isotope, String name) {
        return REGISTRATE.item(isotope + "_capsule", Item::new)
                .lang(name + " Capsule")
                .properties(p -> p.stacksTo(1))
                .register();
    }

    /** Everything that has to do with radiation, also if it's in another tab, too. */
    public static void fillCreativeTab(CreativeModeTab.Output output) {
        output.accept(GEIGER_COUNTER);
        output.accept(GTItems.RAD_AWAY_PILL);
        output.accept(GTItems.HAZMAT_HELMET);
        output.accept(GTItems.HAZMAT_CHESTPLATE);
        output.accept(GTItems.HAZMAT_LEGGINGS);
        output.accept(GTItems.HAZMAT_BOOTS);
        SHIELDED_CONTAINERS.forEach(output::accept);
        output.accept(GTMachines.LEAD_CRATE.asStack());
        output.accept(ChemicalHelper.get(TagPrefix.block, GTMaterials.Lead));
        output.accept(RADIATION_SOURCE);

        output.accept(GTMachines.RTG.asStack());
        output.accept(EMPTY_CAPSULE);
        output.accept(PLUTONIUM_241_CAPSULE);
        output.accept(AMERICIUM_CAPSULE);
        output.accept(STRONTIUM_CAPSULE);
        output.accept(PLUTONIUM_CAPSULE);

        output.accept(GTMultiMachines.WATER_REACTOR.asStack());
        output.accept(GTMultiMachines.FAST_REACTOR.asStack());
        output.accept(GTMultiMachines.HEAT_EXCHANGER.asStack());
        output.accept(GTBlocks.CASING_WATER_REACTOR);
        output.accept(GTBlocks.WATER_REACTOR_CORE);
        output.accept(GTBlocks.CONTROL_ROD_DRIVE);
        output.accept(GTBlocks.CASING_REACTOR);
        output.accept(GTBlocks.REACTOR_PLUG);
        output.accept(EMPTY_ASSEMBLY);
        output.accept(URANIUM_235_ASSEMBLY);
        output.accept(PLUTONIUM_ASSEMBLY);
        output.accept(URANIUM_238_ASSEMBLY);
        output.accept(SODIUM_CHANNEL);
        output.accept(REFLECTOR_ASSEMBLY);
        output.accept(ABSORBER_ASSEMBLY);
        output.accept(ENRICHED_URANIUM_ASSEMBLY);
        output.accept(WATER_CHANNEL);
        output.accept(GRAPHITE_ASSEMBLY);
        output.accept(SPENT_URANIUM_ASSEMBLY);
        output.accept(SPENT_ASSEMBLY);
        output.accept(BRED_ASSEMBLY);
        output.accept(CORIUM);

        for (Material material : new Material[] { GTMaterials.Thorium, GTMaterials.Uranium238, GTMaterials.Uranium235,
                GTMaterials.Plutonium239, GTMaterials.Plutonium241, GTMaterials.Americium }) {
            output.accept(ChemicalHelper.get(TagPrefix.ingot, material));
            output.accept(ChemicalHelper.get(TagPrefix.dust, material));
        }
    }

    public static void init() {}
}

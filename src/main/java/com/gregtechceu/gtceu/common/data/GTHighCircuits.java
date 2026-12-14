package com.gregtechceu.gtceu.common.data;

import com.gregtechceu.gtceu.api.item.ComponentItem;
import com.gregtechceu.gtceu.data.recipe.CustomTags;

import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

import com.tterrag.registrate.util.entry.ItemEntry;

import java.util.ArrayList;
import java.util.List;

import static com.gregtechceu.gtceu.common.data.GTItems.nameAndTooltip;
import static com.gregtechceu.gtceu.common.registry.GTRegistration.REGISTRATE;

/**
 * The circuits above the wetware line, up to the MAX tier. They have no recipes yet.
 * <p>
 * Their textures are drawn by {@code tools/textures/high_circuits.py}.
 */
public final class GTHighCircuits {

    public static final List<ItemEntry<ComponentItem>> ALL = new ArrayList<>();

    static {
        REGISTRATE.creativeModeTab(() -> GTCreativeModeTabs.ITEM);
    }

    // DNA stores the data, neurons work with it
    public static final ItemEntry<ComponentItem> BIOWARE_PROCESSOR_ZPM = circuit("bioware_processor",
            "Bioware Processor", "Grown, not made", "§2ZPM-Tier Circuit", CustomTags.ZPM_CIRCUITS);
    public static final ItemEntry<ComponentItem> BIOWARE_ASSEMBLY_UV = circuit("bioware_processor_assembly",
            "Bioware Processor Assembly", "Please do not shake", "§2UV-Tier Circuit", CustomTags.UV_CIRCUITS);
    public static final ItemEntry<ComponentItem> BIOWARE_COMPUTER_UHV = circuit("bioware_processor_computer",
            "Bioware Processor Supercomputer", "It dreams of you", "§2UHV-Tier Circuit", CustomTags.UHV_CIRCUITS);
    public static final ItemEntry<ComponentItem> BIOWARE_MAINFRAME_UEV = circuit("bioware_processor_mainframe",
            "Bioware Processor Mainframe", "Life itself, for rent", "§2UEV-Tier Circuit", CustomTags.UEV_CIRCUITS);

    // light instead of current
    public static final ItemEntry<ComponentItem> OPTICAL_PROCESSOR_UV = circuit("optical_processor",
            "Optical Processor", "Computing at the speed of light", "§6UV-Tier Circuit", CustomTags.UV_CIRCUITS);
    public static final ItemEntry<ComponentItem> OPTICAL_ASSEMBLY_UHV = circuit("optical_processor_assembly",
            "Optical Processor Assembly", "All colors of logic", "§6UHV-Tier Circuit", CustomTags.UHV_CIRCUITS);
    public static final ItemEntry<ComponentItem> OPTICAL_COMPUTER_UEV = circuit("optical_processor_computer",
            "Optical Processor Supercomputer", "Every thought is a reflection", "§6UEV-Tier Circuit", CustomTags.UEV_CIRCUITS);
    public static final ItemEntry<ComponentItem> OPTICAL_MAINFRAME_UIV = circuit("optical_processor_mainframe",
            "Optical Processor Mainframe", "Do not look into the beam", "§6UIV-Tier Circuit", CustomTags.UIV_CIRCUITS);

    // counts with the states of nuclei, like a nuclear clock
    public static final ItemEntry<ComponentItem> NUCLEONIC_PROCESSOR_UHV = circuit("nucleonic_processor",
            "Nucleonic Processor", "Protons and neutrons, counted", "§3UHV-Tier Circuit", CustomTags.UHV_CIRCUITS);
    public static final ItemEntry<ComponentItem> NUCLEONIC_ASSEMBLY_UEV = circuit("nucleonic_processor_assembly",
            "Nucleonic Processor Assembly", "Holds a single nucleus, and it is enough", "§3UEV-Tier Circuit", CustomTags.UEV_CIRCUITS);
    public static final ItemEntry<ComponentItem> NUCLEONIC_COMPUTER_UIV = circuit("nucleonic_processor_computer",
            "Nucleonic Processor Supercomputer", "Goes around a million times per second", "§3UIV-Tier Circuit", CustomTags.UIV_CIRCUITS);
    public static final ItemEntry<ComponentItem> NUCLEONIC_MAINFRAME_UXV = circuit("nucleonic_processor_mainframe",
            "Nucleonic Processor Mainframe", "The blue light means that it thinks", "§3UXV-Tier Circuit", CustomTags.UXV_CIRCUITS);

    // a neutron star keeps the time
    public static final ItemEntry<ComponentItem> PULSAR_PROCESSOR_UEV = circuit("pulsar_processor",
            "Pulsar Processor", "A teaspoon of it weighs as much as a mountain", "§dUEV-Tier Circuit", CustomTags.UEV_CIRCUITS);
    public static final ItemEntry<ComponentItem> PULSAR_ASSEMBLY_UIV = circuit("pulsar_processor_assembly",
            "Pulsar Processor Assembly", "Two stars, one rhythm", "§dUIV-Tier Circuit", CustomTags.UIV_CIRCUITS);
    public static final ItemEntry<ComponentItem> PULSAR_COMPUTER_UXV = circuit("pulsar_processor_computer",
            "Pulsar Processor Supercomputer", "Always knows which way is up", "§dUXV-Tier Circuit", CustomTags.UXV_CIRCUITS);
    public static final ItemEntry<ComponentItem> PULSAR_MAINFRAME_OpV = circuit("pulsar_processor_mainframe",
            "Pulsar Processor Mainframe", "The most exact lighthouse of the Universe", "§dOpV-Tier Circuit", CustomTags.OpV_CIRCUITS);

    // nothing can hold more data than a black hole
    public static final ItemEntry<ComponentItem> HORIZON_PROCESSOR_UIV = circuit("horizon_processor",
            "Horizon Processor", "What falls in, stays in", "§fUIV-Tier Circuit", CustomTags.UIV_CIRCUITS);
    public static final ItemEntry<ComponentItem> HORIZON_ASSEMBLY_UXV = circuit("horizon_processor_assembly",
            "Horizon Processor Assembly", "An hour here, a year outside", "§fUXV-Tier Circuit", CustomTags.UXV_CIRCUITS);
    public static final ItemEntry<ComponentItem> HORIZON_COMPUTER_OpV = circuit("horizon_processor_computer",
            "Horizon Processor Supercomputer", "Bigger on the inside", "§fOpV-Tier Circuit", CustomTags.OpV_CIRCUITS);
    public static final ItemEntry<ComponentItem> HORIZON_MAINFRAME_MAX = circuit("horizon_processor_mainframe",
            "Horizon Processor Mainframe", "The last thing that can be computed", "§fMAX-Tier Circuit", CustomTags.MAX_CIRCUITS);

    // for a tier above MAX that doesn't exist yet, so it has no tag
    public static final ItemEntry<ComponentItem> PLANCK_CIRCUIT = REGISTRATE
            .item("planck_circuit", ComponentItem::new)
            .transform(nameAndTooltip("Planck Circuit", "There is nothing smaller", "§f§lPlV-Tier Circuit"))
            .register();

    static {
        ALL.add(PLANCK_CIRCUIT);
    }

    private GTHighCircuits() {}

    private static ItemEntry<ComponentItem> circuit(String id, String name, String tooltip, String tierTooltip,
                                                    TagKey<Item> tag) {
        ItemEntry<ComponentItem> circuit = REGISTRATE.item(id, ComponentItem::new)
                .transform(nameAndTooltip(name, tooltip, tierTooltip))
                .tag(tag)
                .register();
        ALL.add(circuit);
        return circuit;
    }

    public static void init() {}
}

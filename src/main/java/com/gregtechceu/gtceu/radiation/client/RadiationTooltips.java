package com.gregtechceu.gtceu.radiation.client;

import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.radiation.ItemConversions;
import com.gregtechceu.gtceu.radiation.ItemRadiation;
import com.gregtechceu.gtceu.radiation.RadiationArmor;
import com.gregtechceu.gtceu.radiation.RadiationContent;
import com.gregtechceu.gtceu.radiation.RadiationField;
import com.gregtechceu.gtceu.radiation.RadiationModule;
import com.gregtechceu.gtceu.radiation.RtgFuel;
import com.gregtechceu.gtceu.radiation.RtgMachine;
import com.gregtechceu.gtceu.radiation.reactor.ReactorAssembly;
import com.gregtechceu.gtceu.utils.lang.FormattingUtil;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

/** The radiation, the dose and the protection of items. */
public final class RadiationTooltips {

    private RadiationTooltips() {}

    /// What the items of this module do, right below their name.
    private static void appendDescription(ItemStack stack, List<Component> tooltips) {
        String key = stack.getDescriptionId() + ".tooltip";
        if (RadiationContent.GEIGER_COUNTER.isIn(stack)) {
            tooltips.add(1, Component.translatable(key + ".0"));
            tooltips.add(2, Component.translatable(key + ".1"));
        } else if (RadiationContent.RADIATION_SOURCE.isIn(stack) ||
                stack.is(GTMachines.LEAD_CRATE.asStack().getItem())) {
                    tooltips.add(1, Component.translatable(key));
                }
    }

    public static void append(ItemStack stack, List<Component> tooltips) {
        appendDescription(stack, tooltips);

        var level = Minecraft.getInstance().level;
        long time = level == null ? 0 : level.getGameTime();

        double protection = RadiationArmor.getProtection(stack);
        if (protection > 0) add(tooltips, "gtceu.radiation.protection", RadiationModule.formatPercent(protection));

        double radiation = ItemRadiation.getStrength(stack, time);
        if (radiation > 0) add(tooltips, "gtceu.radiation.tooltip", RadiationModule.formatRadiation(radiation));

        appendCapsule(stack, tooltips);
        appendAssembly(stack, tooltips);

        ItemConversions.Conversion conversion = ItemConversions.IRRADIATION.find(stack);
        if (conversion != null) {
            add(tooltips, "gtceu.radiation.irradiation", RadiationModule.formatDose(conversion.amount()),
                    conversion.result().getHoverName().copy().withStyle(ChatFormatting.WHITE));
            if (stack.getCount() > 1) {
                add(tooltips, "gtceu.radiation.stack_speed",
                        RadiationModule.formatPercent(ItemRadiation.getShare(stack.getCount())));
            }
        }
        if (!ItemRadiation.hasDose(stack)) return;

        double dose = ItemRadiation.getDose(stack, time), maximum = ItemRadiation.getMaxDose(stack);
        if (maximum > 0) {
            add(tooltips, "gtceu.radiation.item_dose", RadiationModule.formatDose(dose),
                    RadiationModule.formatDose(maximum), RadiationModule.formatPercent(dose / maximum));
        }
        long cooldown = ItemRadiation.getCooldown(stack, time);
        if (cooldown > 0) add(tooltips, "gtceu.radiation.cooldown", FormattingUtil.formatTime(cooldown).trim());
    }

    private static void appendAssembly(ItemStack stack, List<Component> tooltips) {
        ReactorAssembly assembly = ReactorAssembly.get(stack);
        if (assembly == null) return;
        boolean onlyWater = assembly.reactors().equals(Set.of(ReactorAssembly.ReactorType.WATER)) &&
                (assembly.kind() == ReactorAssembly.Kind.FUEL || assembly.kind() == ReactorAssembly.Kind.COOLANT);
        add(tooltips, "gtceu.reactor.kind." + assembly.kind().getSerializedName() + (onlyWater ? ".water" : ""));
        for (ReactorAssembly.ReactorType reactor : assembly.reactors()) {
            add(tooltips, "gtceu.reactor.for." + reactor.getSerializedName());
        }
        String progress = RadiationModule.formatPercent(ReactorAssembly.getProgress(stack));
        if (assembly.kind() == ReactorAssembly.Kind.FUEL) {
            add(tooltips, "gtceu.reactor.fuel.heat", RtgMachine.formatPower(assembly.heat()));
            if (assembly.flux() > 0) {
                add(tooltips, "gtceu.reactor.fuel.flux", RadiationModule.formatRadiation(assembly.flux()));
            }
            add(tooltips, "gtceu.reactor.fuel.used", progress, FormattingUtil.formatTime(
                    Math.round(assembly.life() * RadiationField.SECONDS_PER_HOUR * 20)).trim());
        } else if (assembly.kind() == ReactorAssembly.Kind.BLANKET) {
            add(tooltips, "gtceu.reactor.blanket.progress", RadiationModule.formatDose(assembly.life()), progress);
        }
    }

    private static void appendCapsule(ItemStack stack, List<Component> tooltips) {
        RtgFuel.Fuel fuel = RtgFuel.get(stack);
        if (fuel == null) return;
        add(tooltips, "gtceu.radiation.capsule.power", RtgMachine.formatPower(RtgFuel.getPower(stack)),
                RtgMachine.formatPower(fuel.power()));
        if (fuel.halfLife() > 0) {
            add(tooltips, "gtceu.radiation.capsule.half_life", FormattingUtil.formatTime(fuel.halfLife()).trim());
        } else {
            add(tooltips, "gtceu.radiation.capsule.forever");
        }
    }

    private static void add(List<Component> tooltips, String key, Object... arguments) {
        tooltips.add(Component.translatable(key, arguments).withStyle(ChatFormatting.GRAY));
    }
}

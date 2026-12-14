package com.gregtechceu.gtceu.data.lang;

import com.gregtechceu.gtceu.api.registry.registrate.provider.GTLangProvider;

public class RadiationLang {

    public static void init(GTLangProvider provider) {
        provider.addMultiLang("item.gtceu.geiger_counter.tooltip",
                "§7Hold it to see the radiation and your dose",
                "§7Carry it to mark dangerous zones on JourneyMap");
        provider.add("block.gtceu.radiation_source.tooltip",
                "§7For testing. R-Click to change its shape and strength, and to show its radiation");
        provider.add("block.gtceu.lead_crate.tooltip", "§7The radiation of the items inside doesn't get out");
        provider.add("gtceu.radiation.protection", "Radiation protection: %s");
        provider.add("gtceu.radiation.medicine", "§7Removes %s of your radiation dose");
        provider.add("gtceu.radiation.level", "%s mSv/h");
        provider.add("gtceu.radiation.dose", "%s mSv");
        provider.add("gtceu.radiation.tooltip", "Radiation: %s");
        provider.add("gtceu.radiation.irradiation", "Irradiation: %s → %s");
        provider.add("gtceu.radiation.stack_speed", "Irradiation speed of this stack: %s");
        provider.add("gtceu.radiation.item_dose", "Received: %s of %s (%s)");
        provider.add("gtceu.radiation.cooldown", "Cools down in %s without radiation");
        provider.add("gtceu.radiation.container.tooltip", "For radioactive items. Slots: %s, stops %s of the radiation");
        provider.add("gtceu.radiation.container.content", "%sx %s");
        provider.add("gtceu.radiation.container.outside", "Outside: %s");
        provider.add("gtceu.radiation.capsule.power", "Power: %s of %s EU/t");
        provider.add("gtceu.radiation.capsule.half_life", "Halves every %s");
        provider.add("gtceu.radiation.capsule.forever", "Never loses its power");
        provider.add("gtceu.machine.rtg.power", "Power: %s EU/t");
        provider.add("gtceu.machine.rtg.tooltip.0", "§7Turns the heat of decaying capsules into energy");
        provider.add("gtceu.machine.rtg.tooltip.1", "§cCan't be switched off and emits radiation");
        provider.add("gtceu.reactor.kind.fuel", "Reactor fuel. Neighboring fuel and reflectors make it stronger");
        provider.add("gtceu.reactor.kind.fuel.water", "Reactor fuel. Neighboring water and graphite make it stronger");
        provider.add("gtceu.reactor.kind.coolant.water", "Takes the heat of its neighbors. Makes fuel stronger while there is water");
        provider.add("gtceu.reactor.kind.blanket", "Becomes plutonium next to fuel");
        provider.add("gtceu.reactor.kind.coolant", "Takes the heat of its neighbors");
        provider.add("gtceu.reactor.kind.reflector", "Makes neighboring fuel stronger");
        provider.add("gtceu.reactor.kind.moderator", "Makes neighboring fuel stronger, also without water");
        provider.add("gtceu.reactor.for.fast", "For the fast neutron reactor");
        provider.add("gtceu.reactor.for.water", "For the water cooled reactor");
        provider.add("gtceu.reactor.kind.absorber", "Makes neighboring fuel weaker, can be controlled");
        provider.add("gtceu.reactor.kind.waste", "Reprocess it in a centrifuge");
        provider.add("gtceu.reactor.fuel.heat", "Heat: %s EU/t");
        provider.add("gtceu.reactor.fuel.flux", "Irradiates its neighbors with %s");
        provider.add("gtceu.reactor.fuel.used", "Used up: %s of %s");
        provider.add("gtceu.reactor.blanket.progress", "Needs %s, received %s");
        provider.add("gtceu.reactor.temperature", "Temperature:");
        provider.add("gtceu.reactor.heat", "Heat:");
        provider.add("gtceu.reactor.heat.value", "%s EU/t");
        provider.add("gtceu.reactor.sodium", "Sodium:");
        provider.add("gtceu.reactor.coolant.value", "%s mB/t");
        provider.add("gtceu.reactor.steam", "Steam:");
        provider.add("gtceu.reactor.absorbers", "Absorbers:");
        provider.add("gtceu.reactor.absorbers.tooltip", "Right: inserted, the fuel next to them is weak. Redstone inserts them, too");
        provider.add("gtceu.reactor.cell", "Cell: %s");
        provider.add("gtceu.machine.water_reactor.tooltip.0", "§7Fuel only works next to water channels or graphite");
        provider.add("gtceu.machine.water_reactor.tooltip.1", "§7Boils water, also the distilled water of large turbines");
        provider.add("gtceu.machine.water_reactor.tooltip.2", "§aWith water only, it stops on its own if the water is gone");
        provider.add("gtceu.machine.water_reactor.tooltip.3",
                "§cGraphite gives more power, but it keeps going without water and melts at 1200 °C");
        provider.add("gtceu.machine.heat_exchanger.tooltip.0", "§7Boils water with hot sodium or lava, without any energy");
        provider.add("gtceu.machine.heat_exchanger.tooltip.1",
                "§6Up to 3200 mB/t of steam. Stops if there is no water or no room for the steam");
        provider.add("gtceu.machine.fast_reactor.tooltip.0", "§7Arrange the core yourself: energy, plutonium or safety");
        provider.add("gtceu.machine.fast_reactor.tooltip.1", "§7Needs liquid sodium, which comes out hot and radioactive");
        provider.add("gtceu.machine.fast_reactor.tooltip.2", "§6Fuel burns faster above 550 °C, sodium boils at 883 °C");
        provider.add("gtceu.machine.fast_reactor.tooltip.3", "§cMelts at 1200 °C. Comparators measure the temperature");
        provider.add("gtceu.cable.radiation", "The insulation doesn't work above %s");
        provider.add("gtceu.radiation.decay", "Decays in %s → %s");
        provider.add("gtceu.radiation.geiger_counter", "Radiation: %s | Dose: %s");
        provider.add("gtceu.radiation.zone", "Radiation above %s");
        provider.add("gtceu.radiation.source.shape", "Shape");
        provider.add("gtceu.radiation.source.strength", "mSv/h");
        provider.add("gtceu.radiation.source.strength_steps", "Strength");
        provider.add("gtceu.radiation.source.size", "Size: %s");
        provider.add("gtceu.radiation.source.angle", "Angle: %s°");
        provider.add("gtceu.radiation.source.direction", "Direction");
        provider.add("gtceu.radiation.source.debug", "Show");
        provider.add("gtceu.radiation.form.point", "Point");
        provider.add("gtceu.radiation.form.sphere", "Sphere");
        provider.add("gtceu.radiation.form.box", "Box");
        provider.add("gtceu.radiation.form.line", "Line");
        provider.add("gtceu.radiation.form.cone", "Cone");
        provider.add("gtceu.radiation.form.corner", "Corner");
        provider.add("gtceu.radiation.direction.up", "Up");
        provider.add("gtceu.radiation.direction.down", "Down");
        provider.add("gtceu.radiation.direction.north", "North");
        provider.add("gtceu.radiation.direction.south", "South");
        provider.add("gtceu.radiation.direction.west", "West");
        provider.add("gtceu.radiation.direction.east", "East");
        provider.add("gtceu.radiation.debugview.off", "Nothing");
        provider.add("gtceu.radiation.debugview.shape", "Shape");
        provider.add("gtceu.radiation.debugview.field", "Shape and field");

        provider.add("gtceu.radiation.page.irradiation", "Irradiation");
        provider.add("gtceu.radiation.page.decay", "Radioactive Decay");
        provider.add("gtceu.radiation.page.dose", "Dose: %s");
        provider.add("gtceu.radiation.page.time", "Time: %s");
        provider.add("gtceu.radiation.page.example", "At %s/h: %s");
        provider.add("gtceu.radiation.page.example.tooltip", "The more items are together, the slower it is. 64 items at %s/h: %s");
        provider.add("gtceu.top.cable_irradiated", "§6Insulation doesn't work: radiation");
        provider.add("map.gtceu.button.radiation", "Show Radiation Zones");
    }
}

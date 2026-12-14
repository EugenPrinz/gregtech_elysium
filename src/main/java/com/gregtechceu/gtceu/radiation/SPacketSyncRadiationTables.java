package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.common.network.GTNetwork;
import com.gregtechceu.gtceu.radiation.reactor.ReactorAssembly;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import java.util.Map;

/**
 * Tells the client how radioactive materials are, how well armor protects and what items become (for tooltips), and how
 * blocks shield (for the debug view and the map).
 */
public class SPacketSyncRadiationTables implements GTNetwork.INetPacket {

    private final Map<ResourceLocation, Double> materials;
    private final Map<String, Double> shielding;
    private final Map<ResourceLocation, Double> armor;
    private final ItemConversions.Table irradiation;
    private final ItemConversions.Table decay;
    private final Map<ResourceLocation, RtgFuel.Fuel> rtgFuels;
    private final Map<ResourceLocation, ReactorAssembly> assemblies;
    private final Map<ResourceLocation, Double> fluids;
    private final Map<ResourceLocation, Double> containers;

    SPacketSyncRadiationTables(Map<ResourceLocation, Double> materials, Map<String, Double> shielding,
                               Map<ResourceLocation, Double> armor, ItemConversions.Table irradiation,
                               ItemConversions.Table decay, Map<ResourceLocation, RtgFuel.Fuel> rtgFuels,
                               Map<ResourceLocation, ReactorAssembly> assemblies,
                               Map<ResourceLocation, Double> fluids,
                               Map<ResourceLocation, Double> containers) {
        this.materials = materials;
        this.shielding = shielding;
        this.armor = armor;
        this.irradiation = irradiation;
        this.decay = decay;
        this.rtgFuels = rtgFuels;
        this.assemblies = assemblies;
        this.fluids = fluids;
        this.containers = containers;
    }

    public SPacketSyncRadiationTables(FriendlyByteBuf buf) {
        this.materials = buf.readMap(FriendlyByteBuf::readResourceLocation, FriendlyByteBuf::readDouble);
        this.shielding = buf.readMap(FriendlyByteBuf::readUtf, FriendlyByteBuf::readDouble);
        this.armor = buf.readMap(FriendlyByteBuf::readResourceLocation, FriendlyByteBuf::readDouble);
        this.irradiation = ItemConversions.Table.read(buf);
        this.decay = ItemConversions.Table.read(buf);
        this.rtgFuels = buf.readMap(FriendlyByteBuf::readResourceLocation, RtgFuel.Fuel::read);
        this.assemblies = buf.readMap(FriendlyByteBuf::readResourceLocation, ReactorAssembly::read);
        this.fluids = buf.readMap(FriendlyByteBuf::readResourceLocation, FriendlyByteBuf::readDouble);
        this.containers = buf.readMap(FriendlyByteBuf::readResourceLocation, FriendlyByteBuf::readDouble);
    }

    @Override
    public void encode(FriendlyByteBuf buf) {
        buf.writeMap(materials, FriendlyByteBuf::writeResourceLocation, FriendlyByteBuf::writeDouble);
        buf.writeMap(shielding, FriendlyByteBuf::writeUtf, FriendlyByteBuf::writeDouble);
        buf.writeMap(armor, FriendlyByteBuf::writeResourceLocation, FriendlyByteBuf::writeDouble);
        irradiation.write(buf);
        decay.write(buf);
        buf.writeMap(rtgFuels, FriendlyByteBuf::writeResourceLocation, RtgFuel.Fuel::write);
        buf.writeMap(assemblies, FriendlyByteBuf::writeResourceLocation, ReactorAssembly::write);
        buf.writeMap(fluids, FriendlyByteBuf::writeResourceLocation, FriendlyByteBuf::writeDouble);
        buf.writeMap(containers, FriendlyByteBuf::writeResourceLocation, FriendlyByteBuf::writeDouble);
    }

    @Override
    public void execute(NetworkEvent.Context context) {
        if (context.getDirection() == NetworkDirection.PLAY_TO_CLIENT) {
            RadioactiveMaterials.setStrengths(materials);
            RadiationShielding.setValues(shielding);
            RadiationArmor.setProtections(armor);
            ItemConversions.IRRADIATION.setTable(irradiation);
            ItemConversions.DECAY.setTable(decay);
            RtgFuel.setFuels(rtgFuels);
            ReactorAssembly.setAll(assemblies);
            RadioactiveFluids.setStrengths(fluids);
            RadiationContainers.setTransmissions(containers);
        }
    }
}

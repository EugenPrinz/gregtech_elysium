package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.common.network.GTNetwork;
import com.gregtechceu.gtceu.radiation.client.RadiationScreenEffect;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

/** Tells a player how much radiation affects them, in mSv/h. */
public class SPacketPlayerRadiation implements GTNetwork.INetPacket {

    private final float radiation;

    public SPacketPlayerRadiation(double radiation) {
        this.radiation = (float) radiation;
    }

    public SPacketPlayerRadiation(FriendlyByteBuf buf) {
        this.radiation = buf.readFloat();
    }

    @Override
    public void encode(FriendlyByteBuf buf) {
        buf.writeFloat(radiation);
    }

    @Override
    public void execute(NetworkEvent.Context context) {
        if (context.getDirection() == NetworkDirection.PLAY_TO_CLIENT) {
            RadiationScreenEffect.setRadiation(radiation);
        }
    }
}

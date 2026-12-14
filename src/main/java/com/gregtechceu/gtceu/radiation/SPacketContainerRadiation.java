package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.common.network.GTNetwork;
import com.gregtechceu.gtceu.radiation.RadiationField.ContainerStrength;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import java.util.Map;

/** Tells the client about all containers of a chunk that emit radiation, for the map and the debug view. */
public class SPacketContainerRadiation implements GTNetwork.INetPacket {

    private final ChunkPos chunk;
    private final Map<BlockPos, ContainerStrength> strengths;

    SPacketContainerRadiation(ChunkPos chunk, Map<BlockPos, ContainerStrength> strengths) {
        this.chunk = chunk;
        this.strengths = strengths;
    }

    public SPacketContainerRadiation(FriendlyByteBuf buf) {
        this.chunk = buf.readChunkPos();
        this.strengths = buf.readMap(FriendlyByteBuf::readBlockPos, b -> {
            double strength = b.readDouble();
            // the client doesn't need to know which part is primary
            return new ContainerStrength(strength, strength);
        });
    }

    static void sendToTracking(LevelChunk chunk, Map<BlockPos, ContainerStrength> strengths) {
        GTNetwork.sendToAllPlayersTrackingChunk(chunk, new SPacketContainerRadiation(chunk.getPos(), strengths));
    }

    @Override
    public void encode(FriendlyByteBuf buf) {
        buf.writeChunkPos(chunk);
        buf.writeMap(strengths, FriendlyByteBuf::writeBlockPos, (b, strength) -> b.writeDouble(strength.total()));
    }

    @Override
    public void execute(NetworkEvent.Context context) {
        if (context.getDirection() == NetworkDirection.PLAY_TO_CLIENT) executeClient();
    }

    @OnlyIn(Dist.CLIENT)
    private void executeClient() {
        Level level = Minecraft.getInstance().level;
        if (level != null) RadiationField.get(level).setContainers(chunk, strengths);
    }
}

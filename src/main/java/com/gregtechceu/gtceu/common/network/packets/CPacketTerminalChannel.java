package com.gregtechceu.gtceu.common.network.packets;

import com.gregtechceu.gtceu.api.multiblock.blueprint.ChannelSettings;
import com.gregtechceu.gtceu.api.multiblock.blueprint.StructureChannel;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.item.behavior.TerminalBehavior;
import com.gregtechceu.gtceu.common.network.GTNetwork;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import org.jetbrains.annotations.Nullable;

/**
 * Changes one channel of the terminal the player is holding, or resets all of them.
 */
public class CPacketTerminalChannel implements GTNetwork.INetPacket {

    private final InteractionHand hand;
    /// {@code null} resets all channels
    private final @Nullable String channel;
    /// {@code null} lets the terminal decide
    private final @Nullable String option;

    public CPacketTerminalChannel(InteractionHand hand, @Nullable StructureChannel channel, @Nullable String option) {
        this.hand = hand;
        this.channel = channel == null ? null : channel.getId();
        this.option = option;
    }

    public CPacketTerminalChannel(FriendlyByteBuf buf) {
        this.hand = buf.readEnum(InteractionHand.class);
        this.channel = buf.readNullable(FriendlyByteBuf::readUtf);
        this.option = buf.readNullable(FriendlyByteBuf::readUtf);
    }

    @Override
    public void encode(FriendlyByteBuf buf) {
        buf.writeEnum(hand);
        buf.writeNullable(channel, FriendlyByteBuf::writeUtf);
        buf.writeNullable(option, FriendlyByteBuf::writeUtf);
    }

    @Override
    public void execute(NetworkEvent.Context context) {
        ServerPlayer sender = context.getSender();
        if (sender == null) return;
        ItemStack held = sender.getItemInHand(hand);
        if (!GTItems.TERMINAL.isIn(held)) return;

        if (channel == null) {
            TerminalBehavior.saveChannels(held, ChannelSettings.EMPTY);
            return;
        }
        StructureChannel target = StructureChannel.get(channel);
        if (target == null || (option != null && target.getOption(option) == null)) return;
        TerminalBehavior.saveChannels(held, TerminalBehavior.loadChannels(held).with(target, option));
    }
}

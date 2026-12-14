package com.gregtechceu.gtceu.client.mui;

import com.gregtechceu.gtceu.api.multiblock.blueprint.ChannelSettings;
import com.gregtechceu.gtceu.api.multiblock.blueprint.StructureChannel;
import com.gregtechceu.gtceu.common.mui.GTGuiTextures;
import com.gregtechceu.gtceu.common.network.GTNetwork;
import com.gregtechceu.gtceu.common.network.packets.CPacketTerminalChannel;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import brachy.modularui.api.drawable.IDrawable;
import brachy.modularui.api.drawable.Text;
import brachy.modularui.api.widget.IWidget;
import brachy.modularui.drawable.DynamicDrawable;
import brachy.modularui.drawable.ItemDrawable;
import brachy.modularui.utils.Alignment;
import brachy.modularui.widgets.ButtonWidget;
import brachy.modularui.widgets.ListWidget;
import brachy.modularui.widgets.TextWidget;
import brachy.modularui.widgets.layout.Flow;
import brachy.modularui.widgets.menu.ContextMenuButton;
import brachy.modularui.widgets.menu.Menu;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * The part of the terminal's window where the player makes choices for all multiblocks.
 */
@OnlyIn(Dist.CLIENT)
public final class StructureChannelPanel {

    private static final int BUTTON_SIZE = 20;
    private static final int LABEL_WIDTH = 98;
    private static final int GAP = 4;
    private static final int MENU_WIDTH = 140;
    private static final int MENU_HEIGHT = 116;

    private static final int VALUE_COLOR = 0xFF707070;
    private static final int OPTION_COLOR = 0xFFFFFFFF;
    private static final int CHOSEN_COLOR = 0xFF70FF70;

    private final InteractionHand hand;
    private final Consumer<ChannelSettings> onChange;
    private ChannelSettings settings;

    private StructureChannelPanel(InteractionHand hand, ChannelSettings settings, Consumer<ChannelSettings> onChange) {
        this.hand = hand;
        this.settings = settings;
        this.onChange = onChange;
    }

    /**
     * @param hand     the hand with the terminal
     * @param onChange called after every change. The terminal itself is updated without it
     */
    public static Flow create(InteractionHand hand, ChannelSettings settings, Consumer<ChannelSettings> onChange) {
        return new StructureChannelPanel(hand, settings, onChange).build();
    }

    private Flow build() {
        Flow column = Flow.col()
                .name("structure_channels")
                .coverChildren()
                .padding(7)
                .childPadding(4)
                .crossAxisAlignment(Alignment.CrossAxis.START)
                .child(new TextWidget<>(Component.translatable("gtceu.channel.title")));
        for (StructureChannel channel : StructureChannel.getAll()) {
            if (!channel.getOptions().isEmpty()) column.child(createRow(channel));
        }
        return column.child(new ButtonWidget<>()
                .size(BUTTON_SIZE + GAP + LABEL_WIDTH, 16)
                .overlay(Text.of(Component.translatable("gtceu.channel.reset")))
                .onMousePressed((context, button) -> {
                    GTNetwork.sendToServer(new CPacketTerminalChannel(hand, null, null));
                    update(ChannelSettings.EMPTY);
                    return true;
                }));
    }

    /// A button with the icon of the current option, the channel's name and the name of the option below it.
    private Flow createRow(StructureChannel channel) {
        return Flow.row()
                .coverChildren()
                .childPadding(GAP)
                .crossAxisAlignment(Alignment.CrossAxis.CENTER)
                .child(createMenuButton(channel))
                .child(Flow.col()
                        .size(LABEL_WIDTH, BUTTON_SIZE)
                        .childPadding(2)
                        .mainAxisAlignment(Alignment.MainAxis.CENTER)
                        .crossAxisAlignment(Alignment.CrossAxis.START)
                        .child(new TextWidget<>(channel.getName()).widthRel(1f).height(9))
                        .child(new TextWidget<>(() -> getName(channel, settings.get(channel)))
                                .widthRel(1f).height(8)
                                .scale(0.75f)
                                .color(VALUE_COLOR)));
    }

    private ContextMenuButton<?> createMenuButton(StructureChannel channel) {
        List<@Nullable String> options = new ArrayList<>();
        options.add(null);
        channel.getOptions().forEach(option -> options.add(option.key()));

        ContextMenuButton<?> button = new ContextMenuButton<>("channel_" + channel.getId());
        ListWidget<IWidget, ?> list = new ListWidget<>().widthRel(1f).maxSize(MENU_HEIGHT);
        for (String option : options) {
            list.child(createOption(channel, option, button));
        }
        return button.size(BUTTON_SIZE)
                .overlay(new DynamicDrawable(() -> getIcon(channel, settings.get(channel))))
                .tooltip(text -> text.addLine(Component.translatable("gtceu.channel.hint")))
                .requiresClick()
                .openRightDown()
                .menu(new Menu<>().width(MENU_WIDTH).coverChildrenHeight().padding(3).child(list));
    }

    private IWidget createOption(StructureChannel channel, @Nullable String option, ContextMenuButton<?> menu) {
        return new ButtonWidget<>()
                .widthRel(1f)
                .height(18)
                .onMousePressed((context, button) -> {
                    choose(channel, option);
                    menu.closeMenu(false);
                    return true;
                })
                .child(Flow.row()
                        .full()
                        .childPadding(GAP)
                        .crossAxisAlignment(Alignment.CrossAxis.CENTER)
                        .child(getIcon(channel, option).asWidget().size(16).marginLeft(1))
                        .child(new TextWidget<>(getName(channel, option))
                                .width(MENU_WIDTH - 36).height(8)
                                .scale(0.75f)
                                .color(() -> Objects.equals(option, settings.get(channel)) ? CHOSEN_COLOR :
                                        OPTION_COLOR)));
    }

    private void choose(StructureChannel channel, @Nullable String option) {
        GTNetwork.sendToServer(new CPacketTerminalChannel(hand, channel, option));
        update(settings.with(channel, option));
    }

    private void update(ChannelSettings changed) {
        this.settings = changed;
        onChange.accept(changed);
    }

    private static Component getName(StructureChannel channel, @Nullable String key) {
        var option = channel.getOption(key);
        return option == null ? Component.translatable("gtceu.channel.auto") : option.name();
    }

    private static IDrawable getIcon(StructureChannel channel, @Nullable String key) {
        var option = channel.getOption(key);
        return option == null ? GTGuiTextures.AUTO_OVERLAY.asIcon().size(18) :
                new ItemDrawable(option.icon()).asIcon().size(16);
    }
}

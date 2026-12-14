package com.gregtechceu.gtceu.common.item.behavior;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.item.component.IAddInformation;
import com.gregtechceu.gtceu.api.item.component.IInteractionItem;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.MultiblockMachineDefinition;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.mui.IItemUIHolder;
import com.gregtechceu.gtceu.api.mui.MultiblockSchemaInfo;
import com.gregtechceu.gtceu.api.multiblock.blueprint.ChannelSettings;
import com.gregtechceu.gtceu.api.multiblock.blueprint.StructureBlueprint;
import com.gregtechceu.gtceu.api.multiblock.blueprint.StructureBuilder;
import com.gregtechceu.gtceu.api.multiblock.blueprint.StructureChannel;
import com.gregtechceu.gtceu.client.mui.StructureChannelPanel;
import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.network.GTNetwork;
import com.gregtechceu.gtceu.common.network.packets.CPacketTerminalSettings;
import com.gregtechceu.gtceu.common.network.packets.SPacketAutobuildHighlight;
import com.gregtechceu.gtceu.config.ConfigHolder;
import com.gregtechceu.gtceu.integration.recipeviewer.widgets.MultiblockPreviewWidget;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import brachy.modularui.factory.ClientGUI;
import brachy.modularui.factory.PlayerInventoryGuiData;
import brachy.modularui.factory.inventory.InventoryTypes;
import brachy.modularui.screen.ModularPanel;
import brachy.modularui.screen.UISettings;
import brachy.modularui.utils.Alignment;
import brachy.modularui.value.sync.PanelSyncManager;
import brachy.modularui.widgets.layout.Flow;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class TerminalBehavior implements IInteractionItem, IItemUIHolder, IAddInformation {

    public static final String ACCESS_POINT_TAG = "access_pos";
    private static final String CONTROLLER_INFO_TAG = "controller";
    private static final String SCHEMA_INFO_TAG = "schema";
    private static final String CHANNELS_TAG = "channels";

    // todo somewhere client panel warning if the structure to be built is invalid
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        ItemStack stack = context.getItemInHand();

        if (player == null || !player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }

        if (!(MetaMachine.getMachine(level, pos) instanceof MultiblockControllerMachine controller)) {
            return InteractionResult.PASS;
        }

        if (controller.getDefaultPatternState().isFormed()) {
            return InteractionResult.PASS;
        }

        if (player instanceof ServerPlayer serverPlayer) {
            var info = loadControllerInfo(stack);
            // settings made for another multiblock are of no use here, build the smallest structure instead
            MultiblockSchemaInfo schemaInfo = info != null && info.definition() == controller.getDefinition() ?
                    loadSchemaInfo(stack, info) : defaultSettings(controller, stack);
            boolean flipped = schemaInfo.isFlipped();

            StructureBlueprint blueprint = StructureBlueprint.of(controller, schemaInfo, flipped,
                    StructureBuilder.getAvailable(player));
            if (blueprint != null) {
                int budget = ConfigHolder.INSTANCE.tools.terminalBlocksPerUse;
                var result = StructureBuilder.build(serverPlayer, stack, blueprint, budget);
                reportResult(serverPlayer, result, budget);
                int cooldown = ConfigHolder.INSTANCE.tools.terminalCooldown;
                if (!player.isCreative() && cooldown > 0) {
                    player.getCooldowns().addCooldown(stack.getItem(), cooldown);
                }
            }

            // needed to force the multiblock to do a clean check, kinda sus
            controller.getDefaultPatternState().getCache().clear();
            controller.checkAndFormStructure();
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /// @return settings for the smallest structure with the channels of the terminal
    private static MultiblockSchemaInfo defaultSettings(MultiblockControllerMachine controller, ItemStack terminal) {
        MultiblockSchemaInfo settings = StructureBlueprint.defaultSettings(controller);
        settings.setChannels(loadChannels(terminal));
        settings.setFlipped(controller.isFlipped());
        return settings;
    }

    public static ChannelSettings loadChannels(ItemStack terminal) {
        CompoundTag tag = terminal.getTag();
        if (tag == null || !tag.contains(CHANNELS_TAG)) return ChannelSettings.EMPTY;
        return ChannelSettings.CODEC.parse(NbtOps.INSTANCE, tag.getCompound(CHANNELS_TAG))
                .resultOrPartial(GTCEu.LOGGER::error).orElse(ChannelSettings.EMPTY);
    }

    public static void saveChannels(ItemStack terminal, ChannelSettings channels) {
        if (channels.isEmpty()) {
            terminal.removeTagKey(CHANNELS_TAG);
            return;
        }
        ChannelSettings.CODEC.encodeStart(NbtOps.INSTANCE, channels).resultOrPartial(GTCEu.LOGGER::error)
                .ifPresent(tag -> terminal.getOrCreateTag().put(CHANNELS_TAG, tag));
    }

    /// @return channels of the first terminal in the player's inventory
    public static ChannelSettings findChannels(Player player) {
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (GTItems.TERMINAL.isIn(stack)) return loadChannels(stack);
        }
        return ChannelSettings.EMPTY;
    }

    private static void reportResult(ServerPlayer player, StructureBuilder.Result result, int budget) {
        if (result.placed() > 0) {
            player.displayClientMessage(Component.translatable("gtceu.autobuild.placed", result.placed()), true);
        }
        // while there is still something to place, the player just keeps clicking: do not flood the chat
        if (!player.isCreative() && result.placed() >= budget) return;

        if (!result.missing().isEmpty()) {
            player.displayClientMessage(
                    Component.translatable("gui.gtceu.autobuild.missing_blocks").withStyle(ChatFormatting.RED), false);
            for (var entry : result.missing().reference2IntEntrySet()) {
                player.displayClientMessage(Component.literal(entry.getIntValue() + "x ")
                        .append(entry.getKey().getName()), false);
            }
        }
        if (!result.blocked().isEmpty()) {
            player.displayClientMessage(
                    Component.translatable("gui.gtceu.autobuild.unplaced_blocks").withStyle(ChatFormatting.RED), false);
            GTNetwork.sendToPlayer(player, new SPacketAutobuildHighlight(
                    result.blocked().stream().mapToLong(BlockPos::asLong).toArray()));
        }
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack itemStack, UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        BlockPos blockPos = context.getClickedPos();

        if (!(MetaMachine.getMachine(level, blockPos) instanceof MultiblockControllerMachine controller)) {
            return InteractionResult.PASS;
        }

        if (player == null || player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }

        if (level.isClientSide) {
            player.displayClientMessage(Component.translatable("gtceu.terminal.controller_loaded"), false);
        } else {
            itemStack.removeTagKey(CONTROLLER_INFO_TAG);
            itemStack.removeTagKey(SCHEMA_INFO_TAG);
            itemStack.getOrCreateTag().put(CONTROLLER_INFO_TAG,
                    ControllerInfo.CODEC.encodeStart(NbtOps.INSTANCE, new ControllerInfo(controller)).getOrThrow(false,
                            GTCEu.LOGGER::error));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Item item, Level level, Player player, InteractionHand usedHand) {
        if (level.isClientSide) {
            PlayerInventoryGuiData<?> guiData = PlayerInventoryGuiData.of(player, InventoryTypes.PLAYER, null,
                    usedHand == InteractionHand.OFF_HAND ? Inventory.SLOT_OFFHAND : player.getInventory().selected);
            ClientGUI.open(createScreen(guiData, clientPanel(player.getItemInHand(usedHand), usedHand)));
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(usedHand), level.isClientSide);
    }

    private ModularPanel<?> clientPanel(ItemStack item, InteractionHand hand) {
        ChannelSettings channels = loadChannels(item);
        var controllerInfo = loadControllerInfo(item);
        // the channels are for all multiblocks, so they can be set without choosing one
        if (controllerInfo == null) {
            return ModularPanel.defaultPanel("terminal")
                    .coverChildren()
                    .child(StructureChannelPanel.create(hand, channels, changed -> {}));
        }

        MultiblockSchemaInfo schemaInfo = loadSchemaInfo(item, controllerInfo);

        MultiblockPreviewWidget previewWidget = new MultiblockPreviewWidget(controllerInfo.definition(), schemaInfo,
                180, 176, true)
                .setControllerPos(controllerInfo.pos())
                .setFrontFacing(controllerInfo.facing()).setUpFacing(controllerInfo.upFace())
                .setFlipped(schemaInfo.isFlipped());
        previewWidget.refreshSchema();

        return ModularPanel.defaultPanel("terminal")
                .coverChildren()
                .child(Flow.row()
                        .coverChildren()
                        .crossAxisAlignment(Alignment.CrossAxis.START)
                        .child(StructureChannelPanel.create(hand, channels, previewWidget::setChannels))
                        .child(previewWidget))
                .onCloseAction(w -> writeMultiblockInfo(controllerInfo.definition(), hand, previewWidget));
    }

    private void writeMultiblockInfo(MultiblockMachineDefinition definition, InteractionHand hand,
                                     MultiblockPreviewWidget previewWidget) {
        MultiblockSchemaInfo schemaInfo = previewWidget.getMultiblockSchemaInfo();

        GTNetwork.sendToServer(new CPacketTerminalSettings(hand, definition, schemaInfo.getUserSliceRepeats(),
                schemaInfo.getUserDimensions(), schemaInfo.getUserGlobalBlockPreferences(),
                schemaInfo.getBlockPreferences(), previewWidget.isFlipped(), previewWidget.isClearMulti(),
                previewWidget.isClearPreferences(), schemaInfo.isIgnorePreviewCount()));
    }

    public static void applyUserPreferences(ItemStack item, MultiblockSchemaInfo schemaInfo,
                                            boolean isClearMulti,
                                            boolean isClearPreferences) {
        CompoundTag tag = item.getOrCreateTag();
        if (isClearMulti) {
            tag.remove(CONTROLLER_INFO_TAG);
        } else if (isClearPreferences) {
            var controllerInfo = ControllerInfo.CODEC
                    .parse(NbtOps.INSTANCE, tag.getCompound(CONTROLLER_INFO_TAG))
                    .getOrThrow(false, GTCEu.LOGGER::error);
            tag.put(SCHEMA_INFO_TAG,
                    MultiblockSchemaInfo.CODEC
                            .encodeStart(NbtOps.INSTANCE, defaultSchemaInfo(controllerInfo))
                            .getOrThrow(false, GTCEu.LOGGER::error));
        } else {
            tag.put(SCHEMA_INFO_TAG, MultiblockSchemaInfo.CODEC.encodeStart(NbtOps.INSTANCE, schemaInfo)
                    .getOrThrow(false, GTCEu.LOGGER::error));
        }
    }

    private static MultiblockSchemaInfo defaultSchemaInfo(ControllerInfo controllerInfo) {
        MultiblockSchemaInfo schemaInfo = new MultiblockSchemaInfo(controllerInfo.definition());
        schemaInfo.setFlipped(controllerInfo.flipped());
        return schemaInfo;
    }

    public MultiblockSchemaInfo loadSchemaInfo(ItemStack stack, ControllerInfo controllerInfo) {
        CompoundTag tag = stack.getOrCreateTag();
        MultiblockSchemaInfo result = null;
        if (tag.contains(SCHEMA_INFO_TAG)) {
            result = MultiblockSchemaInfo.CODEC.parse(NbtOps.INSTANCE, tag.getCompound(SCHEMA_INFO_TAG))
                    .resultOrPartial(GTCEu.LOGGER::error).orElse(null);
        }
        if (result == null) result = defaultSchemaInfo(controllerInfo);
        result.setChannels(loadChannels(stack));
        return result;
    }

    public @Nullable ControllerInfo loadControllerInfo(ItemStack stack) {
        CompoundTag tag = stack.getOrCreateTag();
        if (!tag.contains(CONTROLLER_INFO_TAG)) return null;
        return ControllerInfo.CODEC
                .parse(NbtOps.INSTANCE, tag.getCompound(CONTROLLER_INFO_TAG))
                .getOrThrow(false, GTCEu.LOGGER::error);
    }

    @Override
    public ModularPanel<?> buildUI(PlayerInventoryGuiData<?> data, PanelSyncManager syncManager, UISettings settings) {
        return null;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltipComponents,
                                TooltipFlag isAdvanced) {
        var info = loadControllerInfo(stack);
        if (info != null) {
            tooltipComponents.add(Component.translatable("gui.gtceu.terminal.bound_to_controller",
                    info.pos().getX(), info.pos().getY(), info.pos().getZ())
                    .withStyle(ChatFormatting.GOLD));
            tooltipComponents.add(info.definition().getBlock().getName());
        }

        ChannelSettings channels = loadChannels(stack);
        for (StructureChannel channel : StructureChannel.getAll()) {
            var option = channel.getOption(channels.get(channel));
            if (option != null) {
                tooltipComponents.add(Component.translatable("gtceu.channel.chosen", channel.getName(), option.name())
                        .withStyle(ChatFormatting.AQUA));
            }
        }

        GlobalPos aeBinding = getLinkedPos(stack);
        if (aeBinding != null) {
            tooltipComponents.add(Component
                    .translatable("gui.gtceu.terminal.bound_to_me_network", aeBinding.dimension(),
                            aeBinding.pos().getX(), aeBinding.pos().getY(), aeBinding.pos().getZ())
                    .withStyle(ChatFormatting.GOLD));
        }
    }

    @Nullable
    public static GlobalPos getLinkedPos(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains(ACCESS_POINT_TAG)) {
            try {
                return GlobalPos.CODEC
                        .parse(NbtOps.INSTANCE, tag.get(ACCESS_POINT_TAG))
                        .getOrThrow(false, GTCEu.LOGGER::error);
            } catch (Exception e) {
                return null;
            }
        }
        return null;
    }

    public record ControllerInfo(MultiblockMachineDefinition definition, BlockPos pos, Direction facing,
                                 Direction upFace, boolean flipped) {

        // spotless:off
        public static final Codec<ControllerInfo> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                MultiblockMachineDefinition.CODEC.fieldOf("definition").forGetter(ControllerInfo::definition),
                BlockPos.CODEC.fieldOf("pos").forGetter(ControllerInfo::pos),
                Direction.CODEC.fieldOf("facing").forGetter(ControllerInfo::facing),
                Direction.CODEC.fieldOf("up").forGetter(ControllerInfo::upFace),
                Codec.BOOL.fieldOf("flipped").forGetter(ControllerInfo::flipped)
        ).apply(instance, ControllerInfo::new));
        //spotless:on

        public ControllerInfo(MultiblockControllerMachine machine) {
            this(machine.getDefinition(), machine.getBlockPos(), machine.getFrontFacing(), machine.getUpwardsFacing(),
                    machine.isFlipped());
        }
    }
}

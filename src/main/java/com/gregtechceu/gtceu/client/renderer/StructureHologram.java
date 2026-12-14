package com.gregtechceu.gtceu.client.renderer;

import com.gregtechceu.gtceu.api.block.MetaMachineBlock;
import com.gregtechceu.gtceu.api.machine.MetaMachine;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.mui.MultiblockSchemaInfo;
import com.gregtechceu.gtceu.api.multiblock.blueprint.StructureBlueprint;
import com.gregtechceu.gtceu.api.multiblock.blueprint.StructureBlueprint.Cell;
import com.gregtechceu.gtceu.api.multiblock.blueprint.StructureBlueprint.CellState;
import com.gregtechceu.gtceu.api.multiblock.blueprint.StructureBuilder;
import com.gregtechceu.gtceu.client.mui.schema.MutableSchema;
import com.gregtechceu.gtceu.client.util.RenderBufferHelper;
import com.gregtechceu.gtceu.common.item.behavior.TerminalBehavior;
import com.gregtechceu.gtceu.config.ConfigHolder;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import brachy.modularui.drawable.schema.RenderFilter;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.longs.Long2ReferenceMap;
import it.unimi.dsi.fastutil.longs.Long2ReferenceOpenHashMap;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Shows what is left to build around a controller: missing blocks as ghosts, blocks that are in the way in red.
 * Follows the changes in the world, so blocks disappear from the hologram as they are placed.
 */
@OnlyIn(Dist.CLIENT)
public final class StructureHologram {

    public static final StructureHologram INSTANCE = new StructureHologram();

    private static final int ALL_LAYERS = Integer.MAX_VALUE;
    /// how often the world is compared with the blueprint, in ticks
    private static final int REFRESH_INTERVAL = 5;

    private static final int WRONG_OUTLINE_COLOR = 0xFFFF2020;
    private static final int PART_OUTLINE_COLOR = 0xFF40C0FF;

    private @Nullable Shown shown;
    private int tickCounter;

    private StructureHologram() {}

    private static final class Shown {

        private final MultiblockControllerMachine controller;
        private final MultiblockSchemaInfo settings;
        private final boolean flipped;
        private final RenderFilter filter;
        private final int layer;

        private StructureBlueprint blueprint;
        private StructureBlueprint.Comparison comparison;
        private MutableSchema schema;
        private Long2ReferenceMap<BlockState> schemaBlocks;
        /// block states at the time of the last comparison, in the order of the blueprint's cells
        private BlockState[] seen;
        private List<BlockPos> wrong = List.of();
        private List<BlockPos> parts = List.of();

        private Shown(MultiblockControllerMachine controller, MultiblockSchemaInfo settings,
                      boolean flipped, RenderFilter filter, int layer) {
            this.controller = controller;
            this.settings = settings;
            this.flipped = flipped;
            this.filter = filter;
            this.layer = layer;
        }
    }

    /// Shows the smallest structure of the controller. Repeated calls go through its layers one by one.
    public void showNextLayer(MultiblockControllerMachine controller) {
        int layer = ALL_LAYERS;
        if (isActive() && shown.controller == controller) {
            var cells = shown.blueprint.getCells();
            int originY = shown.blueprint.getOrigin().getY();
            int bottom = cells.get(0).pos().getY() - originY;
            int top = cells.get(cells.size() - 1).pos().getY() - originY;
            layer = shown.layer == ALL_LAYERS ? bottom : shown.layer + 1;
            if (layer > top) layer = ALL_LAYERS;
        }
        final int currentLayer = layer;
        RenderFilter filter = layer == ALL_LAYERS ? RenderFilter.ALL : (pos, state) -> pos.getY() == currentLayer;
        MultiblockSchemaInfo settings = StructureBlueprint.defaultSettings(controller);
        // show the same blocks that the terminal would place
        var player = Minecraft.getInstance().player;
        if (player != null) settings.setChannels(TerminalBehavior.findChannels(player));
        show(new Shown(controller, settings, controller.isFlipped(), filter, layer));
    }

    /**
     * Shows the structure that was set up in the terminal.
     *
     * @param filter which positions to show, relative to the blueprint's origin
     * @return {@code false} if there is no matching controller in the world
     */
    public boolean show(BlockPos controllerPos, MultiblockSchemaInfo settings, boolean flipped, RenderFilter filter) {
        Level level = Minecraft.getInstance().level;
        if (level == null || !(MetaMachine.getMachine(level, controllerPos) instanceof MultiblockControllerMachine it) ||
                it.getDefinition() != settings.getDefinition()) {
            return false;
        }
        // the settings belong to an open screen and may still change
        var copy = new MultiblockSchemaInfo(settings.getDefinition(), settings.getUserSliceRepeats(),
                settings.getUserDimensions(), settings.getUserGlobalBlockPreferences(), settings.getBlockPreferences(),
                flipped, settings.isIgnorePreviewCount());
        copy.setChannels(settings.getChannels());
        return show(new Shown(it, copy, flipped, filter, ALL_LAYERS));
    }

    private boolean show(Shown next) {
        this.shown = next;
        if (!refresh(next)) {
            this.shown = null;
            return false;
        }
        display(next, getDuration());
        return true;
    }

    private static int getDuration() {
        return ConfigHolder.INSTANCE.client.inWorldPreviewDuration * 20;
    }

    /// @return whether the preview renderer still shows this hologram and not something else
    private boolean isActive() {
        return shown != null && shown.schema != null && PatternPreviewRenderer.INSTANCE.isShowing(shown.schema);
    }

    public void clear() {
        if (isActive()) PatternPreviewRenderer.INSTANCE.dispose();
        this.shown = null;
    }

    public void clientTick() {
        Shown current = this.shown;
        if (current == null) return;
        if (!isActive() || current.controller.isRemoved() ||
                current.controller.getLevel() != Minecraft.getInstance().level || current.controller.isFormed()) {
            clear();
            return;
        }
        if (++tickCounter % REFRESH_INTERVAL != 0 || !hasWorldChanged(current)) return;

        int before = current.comparison.count(CellState.CORRECT);
        if (!refresh(current)) {
            clear();
            return;
        }
        // do not let the hologram fade while the player is building
        boolean progress = current.comparison.count(CellState.CORRECT) > before;
        display(current, progress ? getDuration() : PatternPreviewRenderer.INSTANCE.getRemainingTicks());
    }

    private static boolean hasWorldChanged(Shown current) {
        Level level = current.controller.getLevel();
        List<Cell> cells = current.blueprint.getCells();
        for (int i = 0; i < cells.size(); i++) {
            if (level.getBlockState(cells.get(i).pos()) != current.seen[i]) return true;
        }
        return false;
    }

    private static boolean refresh(Shown current) {
        Level level = current.controller.getLevel();
        var player = Minecraft.getInstance().player;
        if (level == null || player == null) return false;
        StructureBlueprint blueprint = StructureBlueprint.of(current.controller, current.settings, current.flipped,
                StructureBuilder.getAvailable(player));
        if (blueprint == null || blueprint.getCells().isEmpty()) return false;
        current.blueprint = blueprint;
        current.comparison = blueprint.compare(level);

        List<Cell> cells = blueprint.getCells();
        BlockPos origin = blueprint.getOrigin();
        current.seen = new BlockState[cells.size()];
        Long2ReferenceMap<BlockState> blocks = new Long2ReferenceOpenHashMap<>();
        for (int i = 0; i < cells.size(); i++) {
            Cell cell = cells.get(i);
            current.seen[i] = level.getBlockState(cell.pos());
            blocks.put(cell.pos().subtract(origin).asLong(), cell.expected());
        }
        if (current.schema == null || !blocks.equals(current.schemaBlocks)) {
            current.schema = new MutableSchema(blocks);
            current.schemaBlocks = blocks;
        }
        // errors are worth showing even if their layer is hidden
        current.wrong = current.comparison.getCells(CellState.WRONG).stream().map(Cell::pos).toList();
        current.parts = current.comparison.getCells(CellState.MISSING).stream()
                .filter(cell -> cell.expected().getBlock() instanceof MetaMachineBlock)
                .filter(cell -> current.filter.shouldRender(cell.pos().subtract(origin), cell.expected()))
                .map(Cell::pos).toList();
        return true;
    }

    private static void display(Shown current, int duration) {
        BlockPos origin = current.blueprint.getOrigin();
        var comparison = current.comparison;
        RenderFilter filter = (pos, state) -> comparison.getState(pos.offset(origin)) == CellState.MISSING &&
                current.filter.shouldRender(pos, state);
        PatternPreviewRenderer.INSTANCE.showPreview(origin, current.schema, filter, duration);

        var player = Minecraft.getInstance().player;
        if (player == null) return;
        int missing = comparison.count(CellState.MISSING);
        int wrong = comparison.count(CellState.WRONG);
        MutableComponent message;
        if (wrong > 0) {
            message = Component.translatable("gtceu.hologram.progress.wrong", missing, wrong)
                    .withStyle(ChatFormatting.RED);
        } else if (missing > 0) {
            message = Component.translatable("gtceu.hologram.progress", missing);
        } else {
            message = Component.translatable("gtceu.hologram.complete");
        }
        player.displayClientMessage(message, true);
    }

    /// Marks blocks that are in the way and places for machine parts, both visible through walls.
    public void renderMarks(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, Camera camera) {
        if (!isActive() || (shown.wrong.isEmpty() && shown.parts.isEmpty())) return;
        Vec3 cameraPos = camera.getPosition();
        poseStack.pushPose();
        poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);
        VertexConsumer buffer = bufferSource.getBuffer(GTRenderTypes.blockHighlightQuads());
        for (BlockPos pos : shown.parts) {
            RenderBufferHelper.renderAABBOutline(buffer, poseStack, new AABB(pos).deflate(0.08), 0.01,
                    PART_OUTLINE_COLOR);
        }
        for (BlockPos pos : shown.wrong) {
            AABB box = new AABB(pos).inflate(0.005);
            RenderBufferHelper.renderColorCube(poseStack, buffer, box, 1.0f, 0.1f, 0.1f, 0.3f, false);
            RenderBufferHelper.renderAABBOutline(buffer, poseStack, box, 0.02, WRONG_OUTLINE_COLOR);
        }
        poseStack.popPose();
        bufferSource.endBatch(GTRenderTypes.blockHighlightQuads());
    }
}

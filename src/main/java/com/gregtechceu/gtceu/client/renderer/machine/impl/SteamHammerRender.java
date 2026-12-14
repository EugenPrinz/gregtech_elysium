package com.gregtechceu.gtceu.client.renderer.machine.impl;

import com.gregtechceu.gtceu.client.renderer.machine.DynamicRender;
import com.gregtechceu.gtceu.client.renderer.machine.DynamicRenderType;
import com.gregtechceu.gtceu.common.data.GTBlocks;
import com.gregtechceu.gtceu.common.machine.multiblock.steam.SteamHammerMachine;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.Codec;

/**
 * Draws the moving head of the steam hammer. Its blocks are invisible as long as the hammer is formed.
 */
public class SteamHammerRender extends DynamicRender<SteamHammerMachine, SteamHammerRender> {

    public static final Codec<SteamHammerRender> CODEC = Codec.unit(SteamHammerRender::new);
    public static final DynamicRenderType<SteamHammerMachine, SteamHammerRender> TYPE = new DynamicRenderType<>(
            SteamHammerRender.CODEC);

    private static final float ROD_WIDTH = 0.5f;

    public SteamHammerRender() {}

    @Override
    public DynamicRenderType<SteamHammerMachine, SteamHammerRender> getType() {
        return TYPE;
    }

    @Override
    public boolean shouldRender(SteamHammerMachine machine, Vec3 cameraPos) {
        return machine.isFormed() && super.shouldRender(machine, cameraPos);
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void render(SteamHammerMachine machine, float partialTick, PoseStack poseStack, MultiBufferSource buffer,
                       int packedLight, int packedOverlay) {
        Level level = machine.getLevel();
        if (level == null) return;
        BlockPos head = machine.getHeadPos();
        BlockPos relative = head.subtract(machine.getBlockPos());
        float offset = machine.getHeadOffset((double) level.getGameTime() + partialTick);
        // the controller stands in the foundation, the light is taken from the open side of the hammer
        int light = LevelRenderer.getLightColor(level, head.below());
        var renderer = Minecraft.getInstance().getBlockRenderer();
        BlockState headState = GTBlocks.STEAM_HAMMER_HEAD.getDefaultState();

        poseStack.pushPose();
        poseStack.translate(relative.getX(), relative.getY() - offset, relative.getZ());
        for (int x = -1; x <= 1; x++) {
            for (int y = 0; y <= 1; y++) {
                for (int z = -1; z <= 1; z++) {
                    poseStack.pushPose();
                    poseStack.translate(x, y, z);
                    renderer.renderSingleBlock(headState, poseStack, buffer, light, packedOverlay);
                    poseStack.popPose();
                }
            }
        }
        if (offset > 0) {
            // the part of the rod which came out of the cylinder
            float margin = (1 - ROD_WIDTH) / 2;
            poseStack.translate(margin, 2, margin);
            poseStack.scale(ROD_WIDTH, offset, ROD_WIDTH);
            renderer.renderSingleBlock(Blocks.IRON_BLOCK.defaultBlockState(), poseStack, buffer, light, packedOverlay);
        }
        poseStack.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(SteamHammerMachine machine) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(SteamHammerMachine machine) {
        return new AABB(machine.getHeadPos()).inflate(2, 3, 2);
    }
}

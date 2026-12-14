package com.gregtechceu.gtceu.radiation.client;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.radiation.GroundFinder;
import com.gregtechceu.gtceu.radiation.RadiationField;
import com.gregtechceu.gtceu.radiation.RadiationLevel;
import com.gregtechceu.gtceu.radiation.RadiationShape;
import com.gregtechceu.gtceu.radiation.RadiationSourceBlockEntity;
import com.gregtechceu.gtceu.radiation.RadiationSourceBlockEntity.DebugView;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;

/**
 * Shows the shape of radiation sources and the radiation around the player, if a source block is set to it.
 * <p>
 * The radiation is shown as a colored square per block on the ground, but measured at the height of the eyes of someone
 * who stands there. It is calculated on the client from the loaded sources, so radiation of carried items isn't included.
 */
@Mod.EventBusSubscriber(modid = GTCEu.MOD_ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RadiationDebugRenderer {

    private static final int RADIUS = 16, DIAMETER = 2 * RADIUS + 1;
    private static final int UPDATE_INTERVAL = 10;
    private static final double STANDING_EYE_HEIGHT = 1.62;
    private static final int CIRCLE_SEGMENTS = 48;

    /**
     * Not the shared buffers of the game: Oculus delays drawing with them until the depth of the level is already gone,
     * so the field flickered.
     */
    private static final MultiBufferSource.BufferSource BUFFERS = MultiBufferSource
            .immediate(new BufferBuilder(RenderType.SMALL_BUFFER_SIZE));

    private static final double[] RADIATION = new double[DIAMETER * DIAMETER];
    /** The height of the ground, or NaN if there is none. */
    private static final double[] GROUND = new double[DIAMETER * DIAMETER];
    /** The corner of the shown area with the lowest coordinates, or null if it isn't shown. */
    private static BlockPos origin;

    private RadiationDebugRenderer() {}

    private static List<RadiationSourceBlockEntity> getShownSources(DebugView minimum) {
        var level = Minecraft.getInstance().level;
        if (level == null) return List.of();
        return RadiationField.get(level).getSources().stream()
                .filter(RadiationSourceBlockEntity.class::isInstance)
                .map(RadiationSourceBlockEntity.class::cast)
                .filter(source -> source.getDebugView().compareTo(minimum) >= 0)
                .toList();
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (event.phase != TickEvent.Phase.END || player == null || player.tickCount % UPDATE_INTERVAL != 0) return;
        if (getShownSources(DebugView.FIELD).isEmpty()) {
            origin = null;
            return;
        }

        origin = player.blockPosition().offset(-RADIUS, 0, -RADIUS);
        RadiationField field = RadiationField.get(player.level());
        for (int x = 0; x < DIAMETER; x++) {
            for (int z = 0; z < DIAMETER; z++) {
                int cell = x * DIAMETER + z;
                int blockX = origin.getX() + x, blockZ = origin.getZ() + z;
                GROUND[cell] = GroundFinder.findGround(player.level(), blockX, player.getEyeY(), blockZ);
                if (Double.isNaN(GROUND[cell])) continue;
                RADIATION[cell] = field.getRadiation(
                        new Vec3(blockX + 0.5, GROUND[cell] + STANDING_EYE_HEIGHT, blockZ + 0.5));
            }
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        List<RadiationSourceBlockEntity> sources = getShownSources(DebugView.SHAPE);
        if (sources.isEmpty()) return;

        PoseStack.Pose pose = event.getPoseStack().last();
        // all positions are relative to the camera, floats aren't precise enough far away from the center of the level
        Vec3 camera = event.getCamera().getPosition();

        if (origin != null) {
            drawField(pose.pose(), BUFFERS.getBuffer(RadiationRenderTypes.FIELD), camera);
            BUFFERS.endBatch(RadiationRenderTypes.FIELD);
        }
        LineDrawer lines = new LineDrawer(pose, BUFFERS.getBuffer(RadiationRenderTypes.SHAPE), camera);
        for (RadiationSourceBlockEntity source : sources) {
            lines.color = RadiationColors.getColor(source.getRadiationStrength());
            // the length of a cone is endless, show the part that isn't safe
            double reach = Mth.clamp(Math.sqrt(source.getRadiationStrength() / RadiationLevel.SAFE.limit), 2, 32);
            lines.drawShape(source.getRadiationShape(), reach);
        }
        BUFFERS.endBatch(RadiationRenderTypes.SHAPE);
    }

    private static void drawField(Matrix4f pose, VertexConsumer buffer, Vec3 camera) {
        for (int cellX = 0; cellX < DIAMETER; cellX++) {
            for (int cellZ = 0; cellZ < DIAMETER; cellZ++) {
                int cell = cellX * DIAMETER + cellZ;
                if (Double.isNaN(GROUND[cell])) continue;
                float y = (float) (GROUND[cell] + 0.03 - camera.y);
                double radiation = RADIATION[cell];
                int color = RadiationColors.getColor(radiation);
                int alpha = radiation <= RadiationLevel.SAFE.limit ? 70 : 160;
                int red = FastColor.ARGB32.red(color), green = FastColor.ARGB32.green(color),
                        blue = FastColor.ARGB32.blue(color);
                float x = (float) (origin.getX() + cellX - camera.x), z = (float) (origin.getZ() + cellZ - camera.z);
                buffer.vertex(pose, x, y, z).color(red, green, blue, alpha).endVertex();
                buffer.vertex(pose, x, y, z + 1).color(red, green, blue, alpha).endVertex();
                buffer.vertex(pose, x + 1, y, z + 1).color(red, green, blue, alpha).endVertex();
                buffer.vertex(pose, x + 1, y, z).color(red, green, blue, alpha).endVertex();
            }
        }
    }

    private static class LineDrawer {

        private final PoseStack.Pose pose;
        private final VertexConsumer buffer;
        private final Vec3 camera;
        private int color;

        private LineDrawer(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera) {
            this.pose = pose;
            this.buffer = buffer;
            this.camera = camera;
        }

        private void drawShape(RadiationShape shape, double reach) {
            if (shape instanceof RadiationShape.Point point) {
                drawBox(AABB.ofSize(point.position(), 0.5, 0.5, 0.5));
            } else if (shape instanceof RadiationShape.Sphere sphere) {
                drawCircle(sphere.center(), new Vec3(sphere.radius(), 0, 0), new Vec3(0, sphere.radius(), 0));
                drawCircle(sphere.center(), new Vec3(sphere.radius(), 0, 0), new Vec3(0, 0, sphere.radius()));
                drawCircle(sphere.center(), new Vec3(0, sphere.radius(), 0), new Vec3(0, 0, sphere.radius()));
            } else if (shape instanceof RadiationShape.Box box) {
                drawBox(box.bounds());
            } else if (shape instanceof RadiationShape.Segment segment) {
                drawLine(segment.start(), segment.end());
            } else if (shape instanceof RadiationShape.Cone cone) {
                drawCone(cone, reach);
            } else if (shape instanceof RadiationShape.Compound compound) {
                compound.parts().forEach(part -> drawShape(part, reach));
            }
        }

        private void drawCone(RadiationShape.Cone cone, double reach) {
            Vec3 axis = cone.direction();
            Vec3 side = axis.cross(Math.abs(axis.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0)).normalize();
            Vec3 otherSide = axis.cross(side);
            double angle = Math.toRadians(cone.halfAngle());
            Vec3 center = cone.apex().add(axis.scale(Math.cos(angle) * reach));
            double radius = Math.sin(angle) * reach;

            drawCircle(center, side.scale(radius), otherSide.scale(radius));
            for (int i = 0; i < 8; i++) {
                double turn = i * Math.PI / 4;
                drawLine(cone.apex(), center.add(side.scale(Math.cos(turn) * radius))
                        .add(otherSide.scale(Math.sin(turn) * radius)));
            }
        }

        private void drawCircle(Vec3 center, Vec3 side, Vec3 otherSide) {
            Vec3 last = center.add(side);
            for (int i = 1; i <= CIRCLE_SEGMENTS; i++) {
                double turn = i * 2 * Math.PI / CIRCLE_SEGMENTS;
                Vec3 next = center.add(side.scale(Math.cos(turn))).add(otherSide.scale(Math.sin(turn)));
                drawLine(last, next);
                last = next;
            }
        }

        private void drawBox(AABB box) {
            double[] x = { box.minX, box.maxX }, y = { box.minY, box.maxY }, z = { box.minZ, box.maxZ };
            for (int i = 0; i < 2; i++) {
                for (int j = 0; j < 2; j++) {
                    drawLine(new Vec3(x[0], y[i], z[j]), new Vec3(x[1], y[i], z[j]));
                    drawLine(new Vec3(x[i], y[0], z[j]), new Vec3(x[i], y[1], z[j]));
                    drawLine(new Vec3(x[i], y[j], z[0]), new Vec3(x[i], y[j], z[1]));
                }
            }
        }

        private void drawLine(Vec3 from, Vec3 to) {
            Vector3f normal = to.subtract(from).normalize().toVector3f();
            for (Vec3 end : new Vec3[] { from, to }) {
                Vec3 position = end.subtract(camera);
                buffer.vertex(pose.pose(), (float) position.x, (float) position.y, (float) position.z)
                        .color(color)
                        .normal(pose.normal(), normal.x, normal.y, normal.z)
                        .endVertex();
            }
        }
    }
}

package com.gregtechceu.gtceu.radiation;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The body of a radiation source, in world coordinates.
 * <p>
 * A shape only answers one question: which of its points is the closest to the observer. The distance to that point
 * decides how strong the radiation is, and the line to it decides which blocks shield the observer.
 */
@FunctionalInterface
public interface RadiationShape {

    /**
     * @return the point of this shape closest to {@code observer} ({@code observer} itself if it is inside), or
     *         {@code null} if this shape doesn't irradiate the observer at all
     */
    @Nullable
    Vec3 closestPoint(Vec3 observer);

    static RadiationShape point(BlockPos pos) {
        return new Point(Vec3.atCenterOf(pos));
    }

    /** A box that consists of whole blocks, both corners are included. */
    static RadiationShape box(BlockPos first, BlockPos second) {
        return new Box(new AABB(first, second).expandTowards(1, 1, 1));
    }

    record Point(Vec3 position) implements RadiationShape {

        @Override
        public Vec3 closestPoint(Vec3 observer) {
            return position;
        }
    }

    record Sphere(Vec3 center, double radius) implements RadiationShape {

        @Override
        public Vec3 closestPoint(Vec3 observer) {
            Vec3 offset = observer.subtract(center);
            double distance = offset.length();
            return distance <= radius ? observer : center.add(offset.scale(radius / distance));
        }
    }

    record Box(AABB bounds) implements RadiationShape {

        /** Keeps the closest point inside the blocks of the box, and not on the border with the blocks next to it. */
        private static final double INSET = 1.0E-4;

        @Override
        public Vec3 closestPoint(Vec3 observer) {
            return new Vec3(
                    Mth.clamp(observer.x, bounds.minX + INSET, bounds.maxX - INSET),
                    Mth.clamp(observer.y, bounds.minY + INSET, bounds.maxY - INSET),
                    Mth.clamp(observer.z, bounds.minZ + INSET, bounds.maxZ - INSET));
        }
    }

    record Segment(Vec3 start, Vec3 end) implements RadiationShape {

        @Override
        public Vec3 closestPoint(Vec3 observer) {
            Vec3 direction = end.subtract(start);
            double lengthSqr = direction.lengthSqr();
            if (lengthSqr == 0) return start;
            double progress = Mth.clamp(observer.subtract(start).dot(direction) / lengthSqr, 0, 1);
            return start.add(direction.scale(progress));
        }
    }

    /**
     * A beam that leaves {@code apex} in the given direction. There is no radiation outside it.
     *
     * @param halfAngle the angle between the axis and the side of the cone, in degrees
     */
    record Cone(Vec3 apex, Vec3 direction, double halfAngle) implements RadiationShape {

        public Cone {
            direction = direction.normalize();
        }

        @Override
        public @Nullable Vec3 closestPoint(Vec3 observer) {
            Vec3 offset = observer.subtract(apex);
            double distance = offset.length();
            if (distance == 0) return apex;
            return offset.dot(direction) / distance >= Math.cos(Math.toRadians(halfAngle)) ? apex : null;
        }
    }

    /** Several shapes that together form one source. Only the closest one counts. */
    record Compound(List<RadiationShape> parts) implements RadiationShape {

        public Compound {
            parts = List.copyOf(parts);
        }

        @Override
        public @Nullable Vec3 closestPoint(Vec3 observer) {
            Vec3 closest = null;
            for (RadiationShape part : parts) {
                Vec3 candidate = part.closestPoint(observer);
                if (candidate != null &&
                        (closest == null || candidate.distanceToSqr(observer) < closest.distanceToSqr(observer))) {
                    closest = candidate;
                }
            }
            return closest;
        }
    }
}

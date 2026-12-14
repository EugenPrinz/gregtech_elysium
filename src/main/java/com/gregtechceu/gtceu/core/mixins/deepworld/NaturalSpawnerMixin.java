package com.gregtechceu.gtceu.core.mixins.deepworld;

import com.gregtechceu.gtceu.common.data.worldgen.GTDeepWorld;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.LevelChunk;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(NaturalSpawner.class)
public class NaturalSpawnerMixin {

    /** Monsters further from a player than this do not spawn. */
    @Unique
    private static final int gtceu$SPAWN_DISTANCE = MobCategory.MONSTER.getDespawnDistance();

    /**
     * Vanilla tries one random height between the bottom of the world and the surface. In the deep world type
     * almost all of them are too far from any player, so mobs would appear about eight times slower.
     * There the height is picked around a player near the chunk instead.
     */
    @WrapOperation(method = "getRandomPosWithin",
                   at = @At(value = "INVOKE",
                            target = "Lnet/minecraft/util/Mth;randomBetweenInclusive(Lnet/minecraft/util/RandomSource;II)I"))
    private static int gtceu$spawnNearPlayerHeight(RandomSource random, int minY, int maxY, Operation<Integer> original,
                                                   @Local(argsOnly = true) Level level,
                                                   @Local(argsOnly = true) LevelChunk chunk) {
        if (GTDeepWorld.isDeep(level)) {
            Player player = gtceu$randomPlayerNear(level, chunk.getPos().getMiddleBlockPosition(0), random);
            if (player != null) {
                int lowest = Math.max(minY, player.getBlockY() - gtceu$SPAWN_DISTANCE);
                int highest = Math.min(maxY, player.getBlockY() + gtceu$SPAWN_DISTANCE);
                if (lowest <= highest) return original.call(random, lowest, highest);
            }
        }
        return original.call(random, minY, maxY);
    }

    /** Players above each other have to share, so each of them gets a part of the attempts. */
    @Unique
    private static Player gtceu$randomPlayerNear(Level level, BlockPos center, RandomSource random) {
        Player result = null;
        int count = 0;
        for (Player player : level.players()) {
            if (player.isSpectator()) continue;
            double x = player.getX() - center.getX();
            double z = player.getZ() - center.getZ();
            if (x * x + z * z > gtceu$SPAWN_DISTANCE * gtceu$SPAWN_DISTANCE) continue;
            if (random.nextInt(++count) == 0) result = player;
        }
        return result;
    }
}

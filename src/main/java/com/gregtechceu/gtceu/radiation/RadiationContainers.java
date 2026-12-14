package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.common.machine.storage.CrateMachine;
import com.gregtechceu.gtceu.core.mixins.RandomizableContainerBlockEntityAccessor;
import com.gregtechceu.gtceu.radiation.RadiationField.ContainerStrength;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;

import com.google.gson.JsonElement;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.function.ObjIntConsumer;

/**
 * Makes chests, tanks, pipes and machines emit the radiation of the items and fluids inside. Chests and crates
 * also give a dose to these items, see {@link ItemRadiation}.
 * <p>
 * How much of it gets out is loaded from {@code data/<namespace>/radiation/containers/*.json}, from 0 (nothing) to 1
 * (everything, also for all blocks that aren't listed): {@code { "values": { "gtceu:lead_crate": 0 } }}.
 */
public class RadiationContainers extends RadiationValuesLoader {

    /** How often the same container is checked, in ticks. */
    static final int CHECK_INTERVAL = 40;
    /** The distance in chunks at which a source can still affect a player. */
    private static final int CHUNK_RADIUS = (int) Math.ceil(RadiationField.MAX_DISTANCE / 16);
    /** Containers with less radiation than this don't matter. */
    private static final double NEGLIGIBLE = 0.05;

    // also read by the render thread of the client, so it's always replaced as a whole
    private static volatile Map<ResourceLocation, Double> transmissions = Map.of();

    public RadiationContainers() {
        super("radiation/containers");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resourceManager,
                         ProfilerFiller profiler) {
        transmissions = readIds(files, 0, 1,
                id -> BuiltInRegistries.BLOCK.containsKey(id) || BuiltInRegistries.ITEM.containsKey(id));
    }

    /** Checks a part of the chunks around the players every tick. */
    static void tick(ServerLevel level) {
        int tick = (int) Math.floorMod(level.getGameTime(), (long) CHECK_INTERVAL);
        LongSet checked = new LongOpenHashSet();
        for (ServerPlayer player : level.players()) {
            ChunkPos center = player.chunkPosition();
            for (int x = center.x - CHUNK_RADIUS; x <= center.x + CHUNK_RADIUS; x++) {
                for (int z = center.z - CHUNK_RADIUS; z <= center.z + CHUNK_RADIUS; z++) {
                    if (Math.floorMod(x * 31 + z * 17, CHECK_INTERVAL) != tick) continue;
                    if (!checked.add(ChunkPos.asLong(x, z))) continue;
                    LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                    if (chunk != null) checkChunk(level, chunk);
                }
            }
        }
    }

    static void checkChunk(ServerLevel level, LevelChunk chunk) {
        Map<BlockPos, ContainerStrength> strengths = new HashMap<>();
        // getting the items can create other block entities
        for (BlockEntity blockEntity : List.copyOf(chunk.getBlockEntities().values())) {
            Items items = Items.of(blockEntity);
            if (items != null && items.setter != null) {
                exposeItems(level, blockEntity, items, getTransmission(blockEntity));
            }
            ContainerStrength strength = getStrength(blockEntity, items, level.getGameTime());
            if (strength.total() >= NEGLIGIBLE) strengths.put(blockEntity.getBlockPos().immutable(), strength);
        }
        if (RadiationField.get(level).setContainers(chunk.getPos(), strengths)) {
            SPacketContainerRadiation.sendToTracking(chunk, strengths);
        }
    }

    /** Gives the items inside a dose, both from other items in the container and from the outside. */
    private static void exposeItems(ServerLevel level, BlockEntity blockEntity, Items items, double transmission) {
        double inside = 0;
        boolean sensitive = false;
        int sharing = 0;
        for (int slot = 0; slot < items.size; slot++) {
            ItemStack stack = items.getter.apply(slot);
            inside += RadioactiveMaterials.getStrength(stack);
            sharing += ItemRadiation.getSharingCount(stack);
            sensitive |= ItemRadiation.hasDose(stack) || ItemRadiation.getMaxDose(stack) > 0;
        }
        if (!sensitive) return;

        BlockPos pos = blockEntity.getBlockPos();
        double radiation = inside + (transmission == 0 ? 0 :
                transmission * RadiationField.get(level).getPrimaryRadiation(Vec3.atCenterOf(pos), pos));
        for (int slot = 0; slot < items.size; slot++) {
            ItemStack stack = items.getter.apply(slot);
            boolean hadDose = ItemRadiation.hasDose(stack);
            ItemStack result = ItemRadiation.expose(stack, radiation, sharing, level.getGameTime(),
                    CHECK_INTERVAL);
            if (result != null) {
                items.setter.accept(result, slot);
            } else if (hadDose || ItemRadiation.hasDose(stack)) {
                blockEntity.setChanged();
            }
        }
    }

    /**
     * @return the radiation that gets out of the block, caused by the items and fluids inside
     */
    static double getStrength(BlockEntity blockEntity) {
        if (blockEntity.getLevel() == null) return 0;
        return getStrength(blockEntity, Items.of(blockEntity), blockEntity.getLevel().getGameTime()).total();
    }

    private static ContainerStrength getStrength(BlockEntity blockEntity, @Nullable Items items, long time) {
        // machines that are a source themselves already include everything
        double total = blockEntity.isRemoved() || blockEntity instanceof IRadiationSource ? 0 :
                RadioactiveFluids.getStrength(blockEntity);
        double primary = total, transmission = getTransmission(blockEntity);
        for (int slot = 0; items != null && slot < items.size; slot++) {
            ItemStack stack = items.getter.apply(slot);
            total += ItemRadiation.getStrength(stack, time);
            primary += RadioactiveMaterials.getStrength(stack);
        }
        return new ContainerStrength(Math.min(total * transmission, RadiationField.MAX_RADIATION),
                Math.min(primary * transmission, RadiationField.MAX_RADIATION));
    }

    /** For containers in item form, see {@link ShieldedContainerItem}. */
    static double getTransmission(ItemStack stack) {
        return transmissions.getOrDefault(BuiltInRegistries.ITEM.getKey(stack.getItem()), 1.0);
    }

    static Map<ResourceLocation, Double> getTransmissions() {
        return transmissions;
    }

    static void setTransmissions(Map<ResourceLocation, Double> newTransmissions) {
        transmissions = Map.copyOf(newTransmissions);
    }

    private static double getTransmission(BlockEntity blockEntity) {
        return transmissions.getOrDefault(BuiltInRegistries.BLOCK.getKey(blockEntity.getBlockState().getBlock()), 1.0);
    }

    /**
     * @param setter {@code null} if the items can't be changed safely. Items in machines don't receive a dose.
     */
    private record Items(int size, IntFunction<ItemStack> getter, @Nullable ObjIntConsumer<ItemStack> setter) {

        private static @Nullable Items of(BlockEntity blockEntity) {
            // machines that are a source themselves already include their items
            if (blockEntity.isRemoved() || blockEntity instanceof IRadiationSource) return null;
            // both halves of a large chest have the items of both as their capability, but only their own as a container
            if (blockEntity instanceof Container container) {
                // looking into an unopened loot chest would generate its loot
                if (blockEntity instanceof RandomizableContainerBlockEntityAccessor lootContainer &&
                        lootContainer.getLootTable() != null) {
                    return null;
                }
                return new Items(container.getContainerSize(), container::getItem,
                        (stack, slot) -> container.setItem(slot, stack));
            }
            if (blockEntity instanceof CrateMachine crate) {
                var storage = crate.inventory.storage;
                return new Items(storage.getSlots(), storage::getStackInSlot,
                        (stack, slot) -> storage.setStackInSlot(slot, stack));
            }
            IItemHandler handler = blockEntity.getCapability(ForgeCapabilities.ITEM_HANDLER).orElse(null);
            return handler == null ? null : new Items(handler.getSlots(), handler::getStackInSlot, null);
        }
    }
}

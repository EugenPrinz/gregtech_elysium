package com.gregtechceu.gtceu.radiation;

import com.gregtechceu.gtceu.GTCEu;
import com.gregtechceu.gtceu.api.item.spoilage.ISpoilableItem;
import com.gregtechceu.gtceu.api.item.spoilage.SpoilContext;
import com.gregtechceu.gtceu.api.item.spoilage.SpoilableItemStack;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Capsules with a radioactive isotope, the fuel of the radioisotope thermoelectric generator.
 * <p>
 * Loaded from {@code data/<namespace>/radiation/rtg_fuel/*.json}:
 * {@code { "values": { "gtceu:plutonium_241_capsule": { "power": 64, "radiation": 500, "half_life": 144 } } }}.
 * The power is in EU/t, the radiation in mSv/h, and the half-life in in-game hours. Without one, it lasts forever.
 */
public class RtgFuel extends SimpleJsonResourceReloadListener {

    /** Capsules are empty after this many half-lives, less than 2% of their power is left then. */
    public static final int HALF_LIVES = 6;

    // also read by the render thread of the client, so it's always replaced as a whole
    private static volatile Map<ResourceLocation, Fuel> fuels = Map.of();

    RtgFuel() {
        super(new Gson(), "radiation/rtg_fuel");
    }

    /**
     * @param power     in EU/t, when the capsule is new
     * @param radiation in mSv/h, when the capsule is new
     * @param halfLife  in ticks, 0 if it never loses its power
     */
    public record Fuel(double power, double radiation, long halfLife) {

        static Fuel read(FriendlyByteBuf buf) {
            return new Fuel(buf.readDouble(), buf.readDouble(), buf.readVarLong());
        }

        static void write(FriendlyByteBuf buf, Fuel fuel) {
            buf.writeDouble(fuel.power);
            buf.writeDouble(fuel.radiation);
            buf.writeVarLong(fuel.halfLife);
        }
    }

    public static @Nullable Fuel get(ItemStack stack) {
        Map<ResourceLocation, Fuel> fuels = RtgFuel.fuels;
        return stack.isEmpty() || fuels.isEmpty() ? null : fuels.get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    /**
     * @return the part of its power that a capsule still has, from 0 to 1
     */
    public static double getRemainingPart(ItemStack stack) {
        Fuel fuel = get(stack);
        if (fuel == null) return 0;
        if (fuel.halfLife == 0 || !Capsule.hasStarted(stack)) return 1;
        Level level = SpoilContext.getDefaultLevel();
        if (level == null) return 1;
        long age = level.getGameTime() - stack.getOrCreateTag().getLong(SpoilableItemStack.CREATION_TICK_KEY);
        return Math.pow(0.5, (double) Math.max(0, age) / fuel.halfLife);
    }

    /**
     * @return the current power of one capsule, in EU/t
     */
    public static double getPower(ItemStack stack) {
        Fuel fuel = get(stack);
        return fuel == null ? 0 : fuel.power * getRemainingPart(stack);
    }

    /**
     * @return the current radiation of the whole stack, in mSv/h
     */
    public static double getStrength(ItemStack stack) {
        Fuel fuel = get(stack);
        return fuel == null ? 0 : fuel.radiation * getRemainingPart(stack) * stack.getCount();
    }

    static Map<ResourceLocation, Fuel> getFuels() {
        return fuels;
    }

    static void setFuels(Map<ResourceLocation, Fuel> newFuels) {
        fuels = Map.copyOf(newFuels);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resourceManager,
                         ProfilerFiller profiler) {
        Map<ResourceLocation, Fuel> newFuels = new HashMap<>();
        new TreeMap<>(files).forEach((file, json) -> {
            try {
                JsonObject values = GsonHelper.getAsJsonObject(json.getAsJsonObject(), "values");
                for (var entry : values.entrySet()) {
                    JsonObject value = GsonHelper.convertToJsonObject(entry.getValue(), entry.getKey());
                    ResourceLocation item = ResourceLocation.tryParse(entry.getKey());
                    double power = GsonHelper.getAsDouble(value, "power");
                    double radiation = GsonHelper.getAsDouble(value, "radiation", 0);
                    double halfLife = GsonHelper.getAsDouble(value, "half_life", 0);
                    if (item == null || !BuiltInRegistries.ITEM.containsKey(item) || !(power > 0) ||
                            !(radiation >= 0) || !(halfLife >= 0)) {
                        GTCEu.LOGGER.error("Ignoring invalid RTG fuel {}: {}", entry.getKey(), value);
                        continue;
                    }
                    newFuels.put(item, new Fuel(power, radiation,
                            Math.round(halfLife * RadiationField.SECONDS_PER_HOUR * 20)));
                }
            } catch (JsonParseException | IllegalStateException e) {
                GTCEu.LOGGER.error("Couldn't read radiation/rtg_fuel/{}", file, e);
            }
        });
        setFuels(newFuels);
    }

    /**
     * Counts the age of a capsule. The timer starts as soon as the capsule exists in the world, and runs everywhere.
     */
    static class Capsule extends SpoilableItemStack {

        Capsule(ItemStack stack) {
            super(stack);
        }

        private static boolean hasStarted(ItemStack stack) {
            return stack.hasTag() && stack.getOrCreateTag().contains(CREATION_TICK_KEY);
        }

        @Override
        public boolean shouldSpoil() {
            Fuel fuel = get(getStack());
            return RadiationModule.isEnabled() && fuel != null && fuel.halfLife > 0;
        }

        @Override
        public void updateFreshness(SpoilContext spoilContext, boolean createTag) {
            // otherwise, capsules that last forever would show a timer
            if (shouldSpoil()) super.updateFreshness(spoilContext, createTag);
        }

        @Override
        public long getSpoilTicks() {
            Fuel fuel = get(getStack());
            return fuel == null || fuel.halfLife == 0 ? Long.MAX_VALUE / 4 : fuel.halfLife * HALF_LIVES;
        }

        @Override
        public ItemStack getSpoilResult(SpoilContext spoilContext, long ticksOverdue, boolean simulate) {
            return RadiationContent.EMPTY_CAPSULE.asStack(getStack().getCount());
        }

        @Override
        public void prepareForComparisonWith(ISpoilableItem that) {
            // capsules aren't stackable, so comparing two of them must not make them equally old
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level,
                                    List<Component> tooltipComponents,
                                    TooltipFlag isAdvanced) {
            // see RadiationTooltips
        }
    }
}
